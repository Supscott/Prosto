//! Builds the request that adblock-rust checks, with more host hashes than the crate gives it.
//!
//! The crate compares the hosts of `domain=` and `to=` by the hash of their text, and a request
//! carries the hashes of its own hosts: `www.site.com`, `site.com`, `com`. An entry the crate has no
//! notion of therefore works as soon as the request carries the hash of the same text. That is how an
//! entity (`site.*`, the site under any public suffix) gets matched, as in uBlock Origin.

use adblock::request::Request;
use adblock::url_parser::{parse_url, RequestUrl};
use adblock::utils::{fast_hash, Hash};
use std::collections::HashSet;

/// The host that stands for the question "is generic hiding off on this page?"; see
/// [`crate::rewrite`]. No real host ends in `.invalid` (RFC 2606).
pub const GENERICHIDE: &str = "generichide.invalid";

/// The entries of the lists that need an extra hash. A request gets only hashes from here: the crate
/// looks each one up in every table, and four more for every request cost an eighth of a check.
#[derive(Default)]
pub struct Hosts {
    entities: HashSet<Hash>,
}

impl Hosts {
    pub fn new(entities: &[String]) -> Self {
        Self { entities: entities.iter().map(|e| fast_hash(e)).collect() }
    }

    /// `None` when `url` has no host. An empty or unreadable `source` makes a third-party request
    /// without a page.
    pub fn request(&self, url: &str, source: &str, request_type: &str) -> Option<Request> {
        let target = parse_url(url)?;
        let page = parse_url(source);
        let third_party = page.as_ref().is_none_or(|p| p.domain() != target.domain());
        let page_host = page.as_ref().map_or("", RequestUrl::hostname);
        let mut request =
            Request::preparsed(&target.url, target.hostname(), page_host, request_type, third_party, "GET");
        if let Some(hashes) = &mut request.hostname_hashes {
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
        let mut entity = String::with_capacity(name.len() + 2);
        entity.push_str(name);
        entity.push_str(".*");
        let labels = std::iter::once(0).chain(name.match_indices('.').map(|(i, _)| i + 1));
        hashes.extend(labels.map(|start| fast_hash(&entity[start..])).filter(|hash| self.entities.contains(hash)));
    }
}
