//! adblock-rust's engine together with what our rewritten rules need next to it.

use adblock::blocker::BlockerResult;
use adblock::cosmetic_filter_cache::UrlSpecificResources;
use adblock::lists::{FilterSet, ParseOptions};
use adblock::resources::{PermissionMask, Resource};
use serde::{Deserialize, Serialize};

use crate::hosts::Hosts;
use crate::rewrite;

/// The permission of trusted lists; `trusted-*` stubs carry it in `resources.json`, so the crate
/// ignores such a scriptlet in any other list.
const TRUSTED: u8 = 1;

pub struct Engine {
    inner: adblock::Engine,
    notes: Notes,
    hosts: Hosts,
}

/// What the lists say that the crate's blob does not keep. Stored behind that blob as JSON.
#[derive(Default, Serialize, Deserialize)]
struct Notes {
    /// The entities (`site.*`) in `domain=` and `to=`, sorted.
    entities: Vec<String>,
}

impl Engine {
    /// `trusted` says for each list whether it may use `trusted-*` scriptlets. When the lengths
    /// differ, no list is trusted.
    pub fn from_lists(lists: Vec<String>, trusted: &[bool]) -> Self {
        let trusted = if trusted.len() == lists.len() { trusted } else { &[] };
        let mut set = FilterSet::new(false);
        let mut notes = Notes::default();
        for (i, list) in lists.into_iter().enumerate() {
            let bits = if trusted.get(i) == Some(&true) { TRUSTED } else { 0 };
            let options = ParseOptions { permissions: PermissionMask::from_bits(bits), ..ParseOptions::default() };
            rewrite::entities(&list, &mut notes.entities);
            set.add_filter_list(rewrite::list(list), options);
        }
        notes.entities.sort_unstable();
        notes.entities.dedup();
        Self::new(adblock::Engine::new_with_filter_set(set), notes)
    }

    /// adblock-rust compiles a regex filter on first use and, by default, drops it after 3 minutes
    /// unused, so a page visited again later pays the compile again (milliseconds per pattern on a
    /// phone). Keeping them for 30 minutes trades a little memory for a flatter latency tail.
    fn new(inner: adblock::Engine, notes: Notes) -> Self {
        inner.set_regex_discard_policy(adblock::regex_manager::RegexManagerDiscardPolicy {
            cleanup_interval: std::time::Duration::from_secs(300),
            discard_unused_time: std::time::Duration::from_secs(1800),
        });
        let hosts = Hosts::new(&notes.entities);
        Self { inner, notes, hosts }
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
    pub fn check(&self, url: &str, source: &str, request_type: &str, force_exceptions: bool) -> Option<BlockerResult> {
        let request = self.hosts.request(url, source, request_type)?;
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
