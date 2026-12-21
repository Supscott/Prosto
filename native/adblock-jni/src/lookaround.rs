//! Regex rules with a lookahead or a backreference. adblock-rust compiles rules with Rust's `regex`,
//! which has neither, and such a rule then never matches.
//!
//! The rule stays in the crate's engine as its *skeleton*, the regex with an empty group where the
//! lookahead stood and a copy of the group in place of a backreference:
//!
//! `/^https:\/\/a\.(?=.*\d)([a-z]+)\.com\/\1$/` becomes `/^https:\/\/a\.()([a-z]+)\.com\/([a-z]+)$/`
//!
//! The skeleton matches at least what the rule does, and the engine applies the options, exceptions
//! and redirect to it as to any rule. [`Lookaround::verdict`] then checks what was left out, at the
//! places the groups captured. A match it confirms is always a match of the original regex. One can
//! be missed when a regex splits an address in several ways and only another split fits the lookahead;
//! no rule of the bundled lists can (a lookahead there follows a `/`, `?`, `=` or a fixed text).

use adblock::filters::network::{NetworkFilter, NetworkFilterMask, NetworkFilterMaskHelper};
use adblock::request::Request;
use adblock::utils::Hash;
use regex::bytes::{Captures, Regex, RegexBuilder};
use std::sync::OnceLock;

use crate::gates;

/// A regex without lookarounds and backreferences, and what has to hold besides.
#[derive(Debug, PartialEq)]
pub struct Skeleton {
    pub regex: String,
    pub checks: Vec<Check>,
}

/// Groups are numbered as in [`Skeleton::regex`].
#[derive(Debug, PartialEq)]
pub enum Check {
    /// `(?=body)`, or `(?!body)` when negative, at the place of an empty group.
    Ahead { group: usize, negative: bool, body: String },
    /// Two groups hold the same text.
    Same { group: usize, original: usize },
}

/// `None` for a regex that needs no help, and for one we cannot help: a lookbehind, a lookahead or
/// backreference inside a repeated group, one inside another, or an anchor inside a lookahead.
pub fn skeleton(source: &str) -> Option<Skeleton> {
    let bytes = source.as_bytes();
    let mut regex = String::with_capacity(source.len());
    let mut checks = Vec::new();
    let mut groups = 0;
    // The capturing groups in the order of the original: number in the skeleton, start and end.
    let mut original: Vec<Option<(usize, usize, usize)>> = Vec::new();
    // The open groups: index in `original`, and how many checks there were before.
    let mut open: Vec<(Option<usize>, usize)> = Vec::new();
    let mut i = 0;
    while i < bytes.len() {
        let end = token_end(bytes, i)?;
        match bytes[i] {
            b'(' if source[i..].starts_with("(?:") => {
                open.push((None, checks.len()));
                regex.push_str("(?:");
                i += 3;
                continue;
            }
            b'(' if source[i..].starts_with("(?=") || source[i..].starts_with("(?!") => {
                let close = group_end(bytes, i)?;
                let body = &source[i + 3..close];
                if !is_plain(body) || is_repeated(bytes, close + 1) {
                    return None;
                }
                original.extend((0..captures_in(body)?).map(|_| None));
                groups += 1;
                regex.push_str("()");
                checks.push(Check::Ahead { group: groups, negative: bytes[i + 2] == b'!', body: body.to_string() });
                i = close + 1;
                continue;
            }
            b'(' if bytes.get(i + 1) == Some(&b'?') => return None,
            b'(' => {
                groups += 1;
                open.push((Some(original.len()), checks.len()));
                original.push(Some((groups, i + 1, 0)));
            }
            b')' => {
                let (group, checks_before) = open.pop()?;
                if checks.len() > checks_before && is_repeated(bytes, end) {
                    return None;
                }
                if let Some(Some(group)) = group.map(|g| &mut original[g]) {
                    group.2 = i;
                }
            }
            b'\\' if matches!(bytes[i + 1], b'1'..=b'9') => {
                let (group, from, to) = (*original.get(usize::from(bytes[i + 1] - b'1'))?)?;
                let text = source.get(from..to)?;
                if !is_plain(text) || captures_in(text)? > 0 || bytes.get(end).is_some_and(u8::is_ascii_digit) || is_repeated(bytes, end) {
                    return None;
                }
                groups += 1;
                regex.push_str(&format!("({text})"));
                checks.push(Check::Same { group: groups, original: group });
                i = end;
                continue;
            }
            _ => {}
        }
        regex.push_str(&source[i..end]);
        i = end;
    }
    (!checks.is_empty() && open.is_empty()).then_some(Skeleton { regex, checks })
}

/// The end of the character, escape or class that starts at `i`. `None` when there is none, or when
/// Rust reads the class in another way than JavaScript.
pub fn token_end(bytes: &[u8], i: usize) -> Option<usize> {
    match bytes[i] {
        b'\\' => (i + 1 < bytes.len()).then_some(i + 2),
        b'[' => {
            let mut end = i + 1;
            while *bytes.get(end)? != b']' {
                end += if bytes[end] == b'\\' { 2 } else { 1 };
            }
            let class = &bytes[i + 1..end];
            let differs = matches!(class, b"" | b"^") || class.iter().enumerate().any(|(j, b)| *b == b'[' && (j == 0 || class[j - 1] != b'\\'));
            let operator = class.windows(2).any(|w| matches!(w, b"&&" | b"--" | b"~~"));
            (!differs && !operator).then_some(end + 1)
        }
        _ => Some((i + 1..bytes.len()).find(|j| bytes[*j] & 0xC0 != 0x80).unwrap_or(bytes.len())),
    }
}

/// The closing bracket of the group that opens at `i`.
fn group_end(bytes: &[u8], mut i: usize) -> Option<usize> {
    let mut depth = 0;
    while i < bytes.len() {
        match bytes[i] {
            b'(' => depth += 1,
            b')' if depth == 1 => return Some(i),
            b')' => depth -= 1,
            _ => {}
        }
        i = token_end(bytes, i)?;
    }
    None
}

/// Whether the token before `i` may occur more than once.
fn is_repeated(bytes: &[u8], i: usize) -> bool {
    matches!(bytes.get(i), Some(b'*' | b'+' | b'{'))
}

/// Whether `body` means the same wherever it is matched and needs no help itself.
fn is_plain(body: &str) -> bool {
    let bytes = body.as_bytes();
    let mut i = 0;
    while i < bytes.len() {
        let special = match bytes[i] {
            b'^' => true,
            b'\\' => matches!(bytes.get(i + 1), None | Some(b'b' | b'B' | b'1'..=b'9')),
            b'(' => bytes.get(i + 1) == Some(&b'?') && bytes.get(i + 2) != Some(&b':'),
            _ => false,
        };
        match token_end(bytes, i) {
            Some(end) if !special => i = end,
            _ => return false,
        }
    }
    true
}

fn captures_in(body: &str) -> Option<usize> {
    let bytes = body.as_bytes();
    let (mut i, mut count) = (0, 0);
    while i < bytes.len() {
        count += usize::from(bytes[i] == b'(' && bytes.get(i + 1) != Some(&b'?'));
        i = token_end(bytes, i)?;
    }
    Some(count)
}

/// What a look at the original regex says about a request the rule's options fit.
#[derive(Debug, PartialEq, Clone, Copy)]
pub enum Verdict {
    /// Not even the skeleton matches.
    Unrelated,
    /// The skeleton matches and the rule does not.
    Refuted,
    Confirmed,
}

/// One such rule, ready to check requests.
pub struct Lookaround {
    skeleton: Skeleton,
    mask: NetworkFilterMask,
    domains: Option<Vec<Hash>>,
    to: Option<Vec<Hash>>,
    /// The host hash that takes the rule out of a check.
    pub off: Hash,
    compiled: OnceLock<Option<Compiled>>,
}

struct Compiled {
    regex: Regex,
    /// One for each check; `None` for [`Check::Same`].
    bodies: Vec<Option<Regex>>,
}

/// Starts of a match that are tried before giving up; a rule that can start in several places has
/// a handful of them.
const MAX_STARTS: usize = 32;

impl Lookaround {
    /// `filter` is the rewritten rule.
    pub fn new(skeleton: Skeleton, filter: NetworkFilter, off: Hash) -> Self {
        let (mask, domains, to) = (filter.mask, filter.opt_domains, filter.opt_to_domains);
        Self { skeleton, mask, domains, to, off, compiled: OnceLock::new() }
    }

    pub fn verdict(&self, request: &Request) -> Verdict {
        if !self.options_fit(request) {
            return Verdict::Unrelated;
        }
        let Some(compiled) = self.compiled.get_or_init(|| self.compile()) else { return Verdict::Unrelated };
        let url = request.url.as_bytes();
        let mut verdict = Verdict::Unrelated;
        let mut start = 0;
        for _ in 0..MAX_STARTS {
            let Some(found) = compiled.regex.captures_at(url, start) else { break };
            if self.holds(compiled, &found, url) {
                return Verdict::Confirmed;
            }
            verdict = Verdict::Refuted;
            start = found.get(0).map_or(url.len(), |m| m.start()) + 1;
            if start > url.len() {
                break;
            }
        }
        verdict
    }

    /// A quick no for most requests. The excluded hosts are left to the engine.
    fn options_fit(&self, request: &Request) -> bool {
        let names = |wanted: &Option<Vec<Hash>>, hosts: &Option<Vec<Hash>>| {
            wanted.as_ref().is_none_or(|w| hosts.iter().flatten().any(|host| w.contains(host)))
        };
        names(&self.to, &request.hostname_hashes)
            && gates::fits(self.mask, &request.request_type, request.is_third_party)
            && names(&self.domains, &request.source_hostname_hashes)
    }

    fn compile(&self) -> Option<Compiled> {
        let build = |regex: &str| {
            RegexBuilder::new(regex).unicode(false).case_insensitive(!self.mask.match_case()).build().ok()
        };
        let mut bodies = Vec::new();
        for check in &self.skeleton.checks {
            bodies.push(match check {
                Check::Ahead { body, .. } => Some(build(&format!("^(?:{body})"))?),
                Check::Same { .. } => None,
            });
        }
        Some(Compiled { regex: build(&self.skeleton.regex)?, bodies })
    }

    /// Whether the checks hold for one match of the skeleton. A group that took no part in the match
    /// is in another branch of the regex.
    fn holds(&self, compiled: &Compiled, found: &Captures, url: &[u8]) -> bool {
        self.skeleton.checks.iter().zip(&compiled.bodies).all(|(check, body)| match check {
            Check::Ahead { group, negative, .. } => found
                .get(*group)
                .is_none_or(|place| body.as_ref().is_some_and(|b| b.is_match(&url[place.start()..])) != *negative),
            Check::Same { group, original } => found.get(*group).is_none_or(|copy| {
                found.get(*original).is_some_and(|first| {
                    let (first, copy) = (first.as_bytes(), copy.as_bytes());
                    first == copy || (!self.mask.match_case() && first.eq_ignore_ascii_case(copy))
                })
            }),
        })
    }
}
