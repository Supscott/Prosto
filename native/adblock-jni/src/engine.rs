//! adblock-rust's engine together with what our rewritten rules need next to it.

use adblock::blocker::BlockerResult;
use adblock::cosmetic_filter_cache::UrlSpecificResources;
use adblock::filters::network::NetworkFilter;
use adblock::lists::{parse_filter, FilterSet, ParseOptions, ParsedLine};
use adblock::resources::{PermissionMask, Resource};
use adblock::utils::fast_hash;
use serde::{Deserialize, Serialize};

use crate::gates::{Gate, Gates};
use crate::hosts::{self, Hosts};
use crate::lookaround::{Lookaround, Verdict};
use crate::rewrite::{self, Rewritten};

/// The permission of trusted lists; `trusted-*` stubs carry it in `resources.json`, so the crate
/// ignores such a scriptlet in any other list.
const TRUSTED: u8 = 1;

pub struct Engine {
    inner: adblock::Engine,
    notes: Notes,
    hosts: Hosts,
    gates: Gates,
    lookarounds: Vec<Lookaround>,
}

/// What the lists say that the crate's blob does not keep. Stored behind that blob as JSON.
#[derive(Default, Serialize, Deserialize)]
pub struct Notes {
    /// The entities (`site.*`) in `domain=` and `to=`.
    pub entities: Vec<String>,
    /// The public suffixes in `to=`.
    pub broad: Vec<String>,
    /// Whether a rule uses [`hosts::ANY`], and [`hosts::SAME_HOST`] or [`hosts::OTHER_HOST`].
    pub any: bool,
    pub strict: bool,
    /// The host patterns of regex rules.
    pub gates: Vec<Gate>,
    /// The rules, as written in the list, whose regex [`crate::lookaround`] checks.
    pub lookarounds: Vec<String>,
}

impl Notes {
    /// Notes what the engine has to know about a rule and what [`rewrite::rule`] made of it.
    pub fn add(&mut self, line: &str, rule: Rewritten) {
        // The crate drops some of these rules for another option; they need nothing.
        let Some(filter) = parse(&rule.text).filter(|_| rule.text.contains(".invalid")) else { return };
        self.any |= rule.text.contains(hosts::ANY);
        self.strict |= rule.text.contains(hosts::SAME_HOST) || rule.text.contains(hosts::OTHER_HOST);
        self.broad.extend(rule.broad);
        self.gates.extend(rule.gate.map(|gate| Gate { mask: filter.mask.bits(), ..gate }));
        self.lookarounds.extend(rule.lookaround.map(|_| line.to_string()));
    }

    fn tidy(&mut self) {
        for names in [&mut self.entities, &mut self.broad, &mut self.lookarounds] {
            names.sort_unstable();
            names.dedup();
        }
        self.gates.sort_unstable();
        self.gates.dedup_by(|next, first| {
            let same = next.mark == first.mark;
            first.mask |= if same { next.mask } else { 0 };
            same
        });
    }
}

/// `None` when the crate drops the rule.
fn parse(rule: &str) -> Option<NetworkFilter<'_>> {
    match parse_filter(rule, false, ParseOptions::default()) {
        Ok(ParsedLine::Network(filter)) => Some(filter),
        _ => None,
    }
}

fn lookaround(line: &String) -> Option<Lookaround> {
    let rewrite::Verdict::Replace(rule) = rewrite::rule(line) else { return None };
    let (skeleton, off) = rule.lookaround?;
    Some(Lookaround::new(skeleton, parse(&rule.text)?, fast_hash(&off)))
}

impl Engine {
    /// `trusted` says for each list whether it may use `trusted-*` scriptlets. When the lengths
    /// differ, no list is trusted. The first list that is an error is the result.
    pub fn from_lists<E>(lists: impl ExactSizeIterator<Item = Result<String, E>>, trusted: &[bool]) -> Result<Self, E> {
        let trusted = if trusted.len() == lists.len() { trusted } else { &[] };
        let mut set = FilterSet::new(false);
        let mut notes = Notes::default();
        for (i, list) in lists.enumerate() {
            let bits = if trusted.get(i) == Some(&true) { TRUSTED } else { 0 };
            let options = ParseOptions { permissions: PermissionMask::from_bits(bits), ..ParseOptions::default() };
            set.add_filter_list(rewrite::list(list?, &mut notes), options);
        }
        notes.tidy();
        Ok(Self::new(adblock::Engine::new_with_filter_set(set), notes))
    }

    /// adblock-rust compiles a regex filter on first use and, by default, drops it after 3 minutes
    /// unused, so a page visited again later pays the compile again (milliseconds per pattern on a
    /// phone). Keeping them for 30 minutes trades a little memory for a flatter latency tail.
    fn new(inner: adblock::Engine, notes: Notes) -> Self {
        inner.set_regex_discard_policy(adblock::regex_manager::RegexManagerDiscardPolicy {
            cleanup_interval: std::time::Duration::from_secs(300),
            discard_unused_time: std::time::Duration::from_secs(1800),
        });
        let hosts = Hosts::new(&notes.entities, &notes.broad, notes.any, notes.strict);
        let gates = Gates::new(&notes.gates);
        let lookarounds = notes.lookarounds.iter().filter_map(lookaround).collect();
        Self { inner, notes, hosts, gates, lookarounds }
    }

    /// How many rules [`crate::lookaround`] checks.
    pub fn lookarounds(&self) -> usize {
        self.lookarounds.len()
    }

    /// The crate's blob, the notes and the length of the notes in 8 bytes.
    pub fn serialize(&self) -> Vec<u8> {
        let notes = serde_json::to_vec(&self.notes).expect("strings always serialize");
        let mut bytes = self.inner.serialize();
        bytes.extend_from_slice(&notes);
        bytes.extend_from_slice(&(notes.len() as u64).to_le_bytes());
        bytes
    }

    pub fn deserialize(bytes: &[u8]) -> Option<Self> {
        let (rest, length) = bytes.split_last_chunk::<8>()?;
        let notes_start = rest.len().checked_sub(u64::from_le_bytes(*length).try_into().ok()?)?;
        let (blob, notes) = rest.split_at(notes_start);
        let notes = serde_json::from_slice(notes).ok()?;
        let mut inner = adblock::Engine::default();
        inner.deserialize(blob).ok()?;
        Some(Self::new(inner, notes))
    }

    pub fn use_resources(&mut self, resources: Vec<Resource>) {
        self.inner.use_resources(resources);
    }

    /// `None` when `url` has no host. With `force_exceptions` the result names a matching exception
    /// even when no blocking rule matched.
    pub fn check(
        &self,
        url: &str,
        source: &str,
        request_type: &str,
        method: &str,
        force_exceptions: bool,
    ) -> Option<BlockerResult> {
        let mut request = self.hosts.request(url, source, request_type, method)?;
        self.gates.open(&mut request);
        let result = self.inner.check_network_request_subset(&request, false, force_exceptions);
        if result.filter.is_none() && result.exception.is_none() && result.redirect.is_none() {
            return Some(result);
        }
        // The crate does not say which rule matched, so ask those that may match without cause.
        let refuted = self.lookarounds.iter().filter(|rule| rule.verdict(&request) == Verdict::Refuted);
        let off: Vec<_> = refuted.map(|rule| rule.off).collect();
        if off.is_empty() {
            return Some(result);
        }
        request.hostname_hashes.get_or_insert_default().extend(off);
        Some(self.inner.check_network_request_subset(&request, false, force_exceptions))
    }

    pub fn url_cosmetic_resources(&self, url: &str) -> UrlSpecificResources {
        self.inner.url_cosmetic_resources(url)
    }

    pub fn hidden_class_id_selectors(
        &self,
        classes: Vec<String>,
        ids: Vec<String>,
        exceptions: &std::collections::HashSet<String>,
    ) -> Vec<String> {
        self.inner.hidden_class_id_selectors(classes, ids, exceptions)
    }
}
