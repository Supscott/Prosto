//! Regex rules by the host they can match. adblock-rust has no index for a regex: every request runs
//! every regex rule its type and party fit, and that was a third of a check before the rules of
//! [`crate::lookaround`] came on top.
//!
//! Most of these rules start with `^https?:\/\/<host pattern>\/`. Whether one can match depends on the
//! host alone, and the hosts of a page repeat. So the rule gets a made-up host of its own in `to=`,
//! which the crate indexes, and a request carries that host only when its real one fits the pattern.

use adblock::filters::network::{NetworkFilterMask, NetworkFilterMaskHelper};
use adblock::request::Request;
use adblock::utils::{fast_hash, Hash};
use regex::bytes::{Regex, RegexBuilder};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::sync::{Arc, Mutex, OnceLock};

use crate::lookaround::token_end;

/// A host pattern and the hosts in `to=` of the rules that share both.
#[derive(Serialize, Deserialize, Clone, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Gate {
    /// The made-up host.
    pub mark: String,
    /// The regex of the text between `://` and the next slash.
    pub host: String,
    /// Empty when the rules name no host in `to=`.
    pub to: Vec<String>,
    /// The types and parties of the rules, as `NetworkFilterMask` bits.
    pub mask: u32,
}

/// The host pattern of a regex: what stands between `^https?:\/\/` and the first slash. `None` when
/// a host pattern could match a slash itself, so that it is not the whole host, or when the regex has
/// an alternative without it.
pub fn host_part(regex: &str) -> Option<&str> {
    let rest = regex.strip_prefix("^http")?;
    let rest = rest.strip_prefix("s?").or_else(|| rest.strip_prefix('s')).unwrap_or(rest).strip_prefix(':')?;
    let rest = rest.strip_prefix(r"\/\/").or_else(|| rest.strip_prefix("//"))?;
    let bytes = rest.as_bytes();
    let (mut depth, mut i, mut host) = (0, 0, None);
    while i < bytes.len() {
        let end = token_end(bytes, i)?;
        match &bytes[i..end] {
            b"(" => depth += 1,
            b")" => depth -= 1,
            b"|" if depth == 0 => return None,
            b"/" | br"\/" if host.is_none() => {
                if depth > 0 || matches!(bytes.get(end), Some(b'?' | b'*' | b'{')) {
                    return None;
                }
                host = Some(&rest[..i]);
            }
            token if host.is_none() && may_match_slash(token) => return None,
            _ => {}
        }
        i = end;
    }
    host.filter(|h| !h.is_empty())
}

/// Whether a token that is no literal slash may match one, or is an anchor. Errs on the side of yes.
fn may_match_slash(token: &[u8]) -> bool {
    match token {
        b"." | b"^" | b"$" => true,
        [b'\\', escaped] => escaped.is_ascii_alphanumeric() && !matches!(escaped, b'd' | b'w'),
        [b'[', b'^', class @ .., b']'] => !class.contains(&b'/') || has_class_escape(class),
        [b'[', class @ .., b']'] => {
            let range = |w: &[u8]| w[1] == b'-' && (w[0]..=w[2]).contains(&b'/');
            class.contains(&b'/') || has_class_escape(class) || class.windows(3).any(range)
        }
        _ => false,
    }
}

/// An escape such as `\W`, which stands for more than itself.
fn has_class_escape(class: &[u8]) -> bool {
    class.windows(2).any(|w| w[0] == b'\\' && matches!(w[1], b'D' | b'W' | b'S' | b's'))
}

/// What the last label of a host has to be, when the pattern says so: `top` for `[a-z]+\.top`, `com` and
/// `net` for `x\.(?:com|net)`.
fn last_labels(host: &str) -> Option<Vec<&str>> {
    let bytes = host.as_bytes();
    let (mut depth, mut i, mut last) = (0, 0, None);
    while i < bytes.len() {
        let end = token_end(bytes, i)?;
        match &bytes[i..end] {
            b"(" => depth += 1,
            b")" => depth -= 1,
            br"\." if depth == 0 => last = Some(end),
            _ => {}
        }
        i = end;
    }
    let tail = &host[last?..];
    let group = tail.strip_prefix("(?:").or_else(|| tail.strip_prefix('(')).and_then(|t| t.strip_suffix(')'));
    let labels: Vec<&str> = group.unwrap_or(tail).split('|').collect();
    let is_plain = |label: &&str| !label.is_empty() && label.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-');
    (labels.iter().all(is_plain) && (group.is_some() || labels.len() == 1)).then_some(labels)
}

#[derive(Clone, Copy)]
struct Passed {
    mark: Hash,
    mask: NetworkFilterMask,
}

struct Pattern {
    host: String,
    to: Vec<Hash>,
    passed: Passed,
    /// Compiled when a host first needs it; `None` when Rust cannot read it, and then neither can the
    /// crate read the rule.
    regex: OnceLock<Option<Regex>>,
}

impl Pattern {
    fn matches(&self, host: &str) -> bool {
        let build = || RegexBuilder::new(&format!("^(?:{})$", self.host)).unicode(false).case_insensitive(true).build().ok();
        self.regex.get_or_init(build).as_ref().is_some_and(|regex| regex.is_match(host.as_bytes()))
    }
}

pub struct Gates {
    patterns: Vec<Pattern>,
    /// The patterns by the last label they want, and those that do not say.
    by_label: HashMap<String, Vec<usize>>,
    unlabelled: Vec<usize>,
    /// What each host passed, by the text the patterns look at.
    seen: Mutex<HashMap<Box<str>, Arc<[Passed]>>>,
}

/// The hosts to remember; a page has a few dozen.
const MAX_SEEN: usize = 1024;

impl Gates {
    pub fn new(gates: &[Gate]) -> Self {
        let mut by_label: HashMap<String, Vec<usize>> = HashMap::new();
        let mut unlabelled = Vec::new();
        for (i, gate) in gates.iter().enumerate() {
            match last_labels(&gate.host) {
                Some(labels) => labels.iter().for_each(|l| by_label.entry(l.to_ascii_lowercase()).or_default().push(i)),
                None => unlabelled.push(i),
            }
        }
        let patterns = gates.iter().map(|gate| Pattern {
            host: gate.host.clone(),
            to: gate.to.iter().map(|host| fast_hash(host)).collect(),
            passed: Passed { mark: fast_hash(&gate.mark), mask: NetworkFilterMask::from_bits_truncate(gate.mask) },
            regex: OnceLock::new(),
        });
        Self { patterns: patterns.collect(), by_label, unlabelled, seen: Mutex::default() }
    }

    /// Adds the made-up hosts of the rules that `request` may match.
    pub fn open(&self, request: &mut Request) {
        let Some(hashes) = &mut request.hostname_hashes else { return };
        let Some(host) = request.url.split_once("://").and_then(|(_, rest)| rest.split_once('/')).map(|(host, _)| host) else {
            return;
        };
        let mut seen = self.seen.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
        let passed = match seen.get(host) {
            Some(passed) => passed.clone(),
            None => {
                let passed = self.passed(host, hashes);
                if seen.len() >= MAX_SEEN {
                    seen.clear();
                }
                seen.insert(host.into(), passed.clone());
                passed
            }
        };
        drop(seen);
        let fits = |gate: &&Passed| fits(gate.mask, &request.request_type, request.is_third_party);
        hashes.extend(passed.iter().filter(fits).map(|gate| gate.mark));
    }

    fn passed(&self, host: &str, hashes: &[Hash]) -> Arc<[Passed]> {
        let label = host.rsplit('.').next().unwrap_or_default().to_ascii_lowercase();
        let candidates = self.by_label.get(&label).into_iter().flatten().chain(&self.unlabelled).map(|i| &self.patterns[*i]);
        let named = candidates.filter(|p| p.to.is_empty() || p.to.iter().any(|h| hashes.contains(h)));
        named.filter(|p| p.matches(host)).map(|p| p.passed).collect()
    }
}

/// Whether a rule with this mask looks at such requests at all.
pub fn fits(mask: NetworkFilterMask, request_type: &adblock::request::RequestType, third_party: bool) -> bool {
    mask.check_cpt_allowed(request_type) && if third_party { mask.third_party() } else { mask.first_party() }
}

#[cfg(test)]
mod tests {
    use super::last_labels;

    #[test]
    fn last_labels_are_read_from_the_end_of_the_pattern() {
        for (host, labels) in [
            (r"[a-z]{8,15}\.top", Some(vec!["top"])),
            (r"x\.(?:com|net)", Some(vec!["com", "net"])),
            (r"x\.(cfd|xn--p1ai)", Some(vec!["cfd", "xn--p1ai"])),
            (r"(?:a\.b|c)\.co", Some(vec!["co"])),
            (r"[a-z]+\.com?", None),
            (r"[a-z]+\.[a-z]{2,5}", None),
            (r"[a-z]+\.(?:com|co\.uk)", None),
            (r"[a-z]+\.(?:com|)", None),
            (r"[a-z]+\.(?:com)?", None),
            (r"(?:[0-9a-z]+\.){1,2}cfd", None),
            (r"[a-z.]+:8080", None),
            (r"[^\/]+", None),
        ] {
            assert_eq!(last_labels(host), labels, "{host}");
        }
    }
}
