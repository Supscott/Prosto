//! Builds the request that adblock-rust checks, with more host hashes than the crate gives it.
//!
//! The crate compares the hosts of `domain=` and `to=` by the hash of their text, and a request
//! carries the hashes of its own hosts: `www.site.com`, `site.com`, `com`. An entry the crate has no
//! notion of therefore works as soon as the request carries the hash of the same text. That is how an
//! entity (`site.*`, the site under any public suffix) gets matched, as in uBlock Origin.

use adblock::request::Request;
use adblock::url_parser::{parse_url, RequestUrl};
use adblock::utils::{fast_hash, Hash};
use std::collections::{HashMap, HashSet};
use std::hash::{BuildHasherDefault, Hasher};

/// The host that stands for the question "is generic hiding off on this page?"; see
/// [`crate::rewrite`]. No real host ends in `.invalid` (RFC 2606).
pub const GENERICHIDE: &str = "generichide.invalid";

/// Stands in `to=` for every host. The crate skips a rule that only excludes hosts there when neither
/// its pattern nor `domain=` gives an index key.
pub const ANY: &str = "any.invalid";

/// Stand in `to=` for "the page's own host" and "another host of the page's site".
pub const SAME_HOST: &str = "same-host.invalid";
pub const OTHER_HOST: &str = "other-host.invalid";

/// Follows a public suffix in `to=` (`com.broad.invalid`): the crate skips a rule with nothing but
/// those when it has no other index key, and ignores them next to another host.
pub const BROAD: &str = ".broad.invalid";

/// Follows the number of a regex rule that [`crate::lookaround`] checks; excluded in its `to=`.
pub const REGEX_OFF: &str = ".regex.invalid";

/// Follows the number of a [`crate::gates::Gate`] in `to=`.
pub const GATE: &str = ".gate.invalid";

/// Whether the crate takes `host` for a public suffix, as in its `is_broad_to_domain`.
pub fn is_broad(host: &str) -> bool {
    !host.contains('*')
        && parse_url(&format!("https://x.{host}/")).is_some_and(|url| url.domain() == url.hostname())
}

/// The keys are hashes already.
#[derive(Default)]
struct AsIs(u64);

impl Hasher for AsIs {
    fn finish(&self) -> u64 {
        self.0
    }
    fn write_u64(&mut self, hash: u64) {
        self.0 = hash;
    }
    fn write(&mut self, _: &[u8]) {
        unreachable!("only u64 keys")
    }
}

type Build = BuildHasherDefault<AsIs>;

/// The entries of the lists that need an extra hash. A request gets only hashes from here: the crate
/// looks each one up in every table, and four more for every request cost an eighth of a check.
pub struct Hosts {
    entities: HashSet<Hash, Build>,
    /// The hash of a public suffix to the hash that stands for it in `to=`.
    broad: HashMap<Hash, Hash, Build>,
    any: Option<Hash>,
    /// The hashes of [`SAME_HOST`] and [`OTHER_HOST`].
    strict: Option<(Hash, Hash)>,
}

impl Hosts {
    /// `any` and `strict` say whether a rule uses [`ANY`], and [`SAME_HOST`] or [`OTHER_HOST`].
    pub fn new(entities: &[String], broad: &[String], any: bool, strict: bool) -> Self {
        Self {
            entities: entities.iter().map(|e| fast_hash(e)).collect(),
            broad: broad.iter().map(|host| (fast_hash(host), fast_hash(&format!("{host}{BROAD}")))).collect(),
            any: any.then(|| fast_hash(ANY)),
            strict: strict.then(|| (fast_hash(SAME_HOST), fast_hash(OTHER_HOST))),
        }
    }

    /// `None` when `url` has no host. An empty or unreadable `source` makes a third-party request
    /// without a page.
    pub fn request(&self, url: &str, source: &str, request_type: &str, method: &str) -> Option<Request> {
        let target = parse_url(url)?;
        let page = parse_url(source);
        let third_party = page.as_ref().is_none_or(|p| p.domain() != target.domain());
        let page_host = page.as_ref().map_or("", RequestUrl::hostname);
        let mut request =
            Request::preparsed(&target.url, target.hostname(), page_host, request_type, third_party, method);
        if let Some(hashes) = &mut request.hostname_hashes {
            for i in 0..hashes.len() {
                hashes.extend(self.broad.get(&hashes[i]).copied());
            }
            hashes.extend(self.any);
            // A third-party request is neither: `strict1p` rules have `1p`.
            if let Some((same, other)) = self.strict.filter(|_| !third_party) {
                hashes.push(if page_host == target.hostname() { same } else { other });
            }
            self.add_entities(hashes, &target);
        }
        if let (Some(hashes), Some(page)) = (&mut request.source_hostname_hashes, &page) {
            self.add_entities(hashes, page);
        }
        Some(request)
    }

    /// For `www.site.co.uk`: `www.site.*` and `site.*`.
    fn add_entities(&self, hashes: &mut Vec<Hash>, url: &RequestUrl) {
        let (host, domain) = (url.hostname(), url.domain());
        let Some(dot) = domain.find('.').filter(|_| !self.entities.is_empty()) else { return };
        let name = &host[..host.len() - domain.len() + dot];
        // On the stack: this runs twice for every request. A host name has at most 253 characters.
        let mut buffer = [0; 256];
        let Some(room) = buffer.get_mut(..name.len() + 2) else { return };
        room[..name.len()].copy_from_slice(name.as_bytes());
        room[name.len()..].copy_from_slice(b".*");
        let Ok(entity) = std::str::from_utf8(room) else { return };
        let labels = std::iter::once(0).chain(name.match_indices('.').map(|(i, _)| i + 1));
        hashes.extend(labels.map(|start| fast_hash(&entity[start..])).filter(|hash| self.entities.contains(hash)));
    }
}
