//! Rewrites uBlock Origin rule options that adblock-rust does not know into options it has; the
//! crate drops a whole rule for one unknown option. Works on the list text in native memory, so
//! bundled and downloaded lists get it alike and the Java heap holds no second copy.
//!
//! | option | becomes | exact? |
//! | --- | --- | --- |
//! | `denyallow=a\|b` | `to=~a\|~b`, merged into an existing `to=` | yes |
//! | `strict1p`, `strict3p` | `1p,to=same-host.invalid`, `to=~same-host.invalid` | yes |
//! | `to=com`, `to=cloudfront.net` | `to=com.broad.invalid`, … | yes; the crate skips a rule with only public suffixes there |
//! | only excluded hosts in `to=` | `any.invalid` added | yes; the crate skips such a rule when nothing else indexes it |
//! | `ghide` next to a type | two rules, one with `ghide` and one with the types | yes; the crate keeps only `ghide` |
//! | `important` next to `redirect-rule` | the highest priority instead | yes; the crate would block, in uBlock such a rule only picks the replacement |
//! | `~document` | the other types by name, when no other type is named | yes |
//! | `popup` next to another type | removed | yes, popups have an engine of their own (`PopupRules` in Kotlin) |
//! | a regex with a lookahead or backreference | see [`crate::lookaround`] | yes |
//! | a regex that starts with a host pattern | a made-up host in `to=`, see [`crate::gates`] | yes |
//! | `reason=…`, `_`, `__`, … | removed | yes, both are notes |
//! | `@@*$ghide,domain=site.*` | `\|\|generichide.invalid^$document,important,domain=site.*` | yes, see `core::cosmetic_json` |
//!
//! Any other unknown option (`header=`, `ipaddress=`, …) stays, so the crate drops the rule: a rule
//! never loses an option that limits it. For the same reason a rule with `to=` or a rewritten option
//! is dropped when it excludes a host the crate cannot match (a wildcard other than `site.*`, a
//! regex, an IDN): the crate would skip that exclusion.

use crate::engine::Notes;
use crate::gates::{self, Gate};
use crate::hosts;
use crate::lookaround::{self, Skeleton};
use adblock::utils::fast_hash;
use std::borrow::Cow;

/// What to do with one line of a list.
#[derive(Debug, PartialEq)]
pub enum Verdict {
    Keep,
    Drop,
    Replace(Rewritten),
}

/// A rule as the crate gets it, and what has to be known about it when a request is checked.
#[derive(Debug, PartialEq)]
pub struct Rewritten {
    pub text: String,
    /// The public suffixes it names in `to=`.
    pub broad: Vec<String>,
    pub gate: Option<Gate>,
    /// The skeleton of its regex, and the host that takes the rule out of a check.
    pub lookaround: Option<(Skeleton, String)>,
}

/// The types a rule can name.
const TYPES: [&str; 18] = [
    "all", "beacon", "css", "doc", "document", "font", "frame", "image", "media", "object", "other", "ping", "script",
    "stylesheet", "subdocument", "websocket", "xhr", "xmlhttprequest",
];

/// What a rule without a type is for. Said in full it keeps `||host^` off the page of that host itself.
const TYPES_BUT_DOCUMENT: &str = "css,font,frame,image,media,object,other,ping,script,websocket,xhr";

/// Added to the priority of a `redirect-rule` with `important`; the lists use one or two digits.
const FIRST_CHOICE: i32 = 1_000_000;

/// Applies [`rule`] to every line it can change and notes what the engine has to know about it. Few
/// lines are, so the rest is passed over quickly: calling it for each line costs a tenth of the whole
/// engine build. Returns `text` itself, not a copy, when no line changes.
pub fn list(text: String, notes: &mut Notes) -> String {
    let mut out: Option<String> = None;
    let mut copied = 0;
    let mut next = 0;
    while let Some(found) = text[next..].find('$') {
        let dollar = next + found;
        let end = text[dollar..].find('\n').map_or(text.len(), |i| dollar + i + 1);
        let start = text[next..dollar].rfind('\n').map_or(next, |i| next + i + 1);
        let (may_change, entity) = scan(&text.as_bytes()[dollar + 1..end]);
        if entity {
            entities(&text[dollar + 1..end], &mut notes.entities);
        }
        if !may_change && !is_special_regex(&text[start..end]) {
            next = end;
            continue;
        }
        let lines = split(text[start..end].trim());
        let verdicts: Vec<Verdict> = lines.iter().map(|line| rule(line)).collect();
        if verdicts != [Verdict::Keep] {
            let out = out.get_or_insert_with(|| String::with_capacity(text.len() + text.len() / 32));
            out.push_str(&text[copied..start]);
            for (line, verdict) in lines.iter().zip(verdicts) {
                match verdict {
                    Verdict::Keep => out.push_str(line),
                    Verdict::Drop => continue,
                    Verdict::Replace(rule) => {
                        out.push_str(&rule.text);
                        notes.add(line, rule);
                    }
                }
                out.push('\n');
            }
            copied = end;
        }
        next = end;
    }
    match out {
        Some(mut out) => {
            out.push_str(&text[copied..]);
            out
        }
        None => text,
    }
}

/// The rules a line stands for: one, or two for an exception with both `ghide` and a type.
pub fn split(line: &str) -> Vec<Cow<'_, str>> {
    let is_ghide = |option: &str| matches!(option, "ghide" | "generichide");
    let is_type = |option: &str| TYPES.contains(&option);
    let halves = line.rsplit_once('$').filter(|(pattern, options)| {
        pattern.starts_with("@@") && options.split(',').any(is_ghide) && options.split(',').any(is_type)
    });
    let Some((pattern, options)) = halves else { return vec![line.into()] };
    let without = |left_out: &dyn Fn(&str) -> bool| {
        let kept: Vec<&str> = options.split(',').filter(|option| !left_out(option)).collect();
        format!("{pattern}${}", kept.join(",")).into()
    };
    vec![without(&is_type), without(&is_ghide)]
}

/// Appends the entities (`site.*`) that the options of a rule name, in lower case. Finds some that
/// are none (`=a.*,` in a selector), which does no harm.
fn entities(options: &str, found: &mut Vec<String>) {
    let bytes = options.as_bytes();
    for (dot, _) in options.match_indices(".*") {
        if !matches!(bytes.get(dot + 2), None | Some(b'|' | b',' | b'\n' | b'\r')) {
            continue;
        }
        let start = bytes[..dot].iter().rposition(|b| !is_host_byte(*b)).map_or(0, |i| i + 1);
        if start > 0 && start < dot && matches!(bytes[start - 1], b'=' | b'|' | b'~') {
            found.push(options[start..dot + 2].to_ascii_lowercase());
        }
    }
}

/// Looks at what follows the first `$` of a line: whether it may have an option that [`rule`]
/// rewrites, and whether it may name an entity.
fn scan(options: &[u8]) -> (bool, bool) {
    const NAMES: [&[u8]; 10] = [
        b"to", b"denyallow", b"strict1p", b"strict3p", b"reason", b"_", b"ghide", b"generichide", b"popup", b"redirect-rule",
    ];
    let (mut may_change, mut entity, mut option_start) = (false, false, true);
    for (i, byte) in options.iter().enumerate() {
        entity |= *byte == b'*' && i > 0 && options[i - 1] == b'.';
        if option_start {
            may_change |= matches!(byte, b't' | b'd' | b's' | b'r' | b'_' | b'g' | b'p')
                && NAMES.iter().any(|n| options[i..].starts_with(n));
            may_change |= *byte == b'd' && options[..i].ends_with(b"~") && options[i..].starts_with(b"doc");
            if *byte == b'~' {
                continue;
            }
        }
        option_start = matches!(byte, b',' | b'$');
    }
    (may_change, entity)
}

/// Whether the line is a regex rule that [`gates`] or [`lookaround`] may have to do with.
fn is_special_regex(line: &str) -> bool {
    let line = line.trim_start();
    let line = line.strip_prefix("@@").unwrap_or(line);
    line.starts_with("/^http") || (line.starts_with('/') && may_look_around(line))
}

/// Whether there is a group such as `(?=` or something like a backreference.
fn may_look_around(line: &str) -> bool {
    let group = line.match_indices("(?").any(|(i, _)| line.as_bytes().get(i + 2) != Some(&b':'));
    group || line.match_indices('\\').any(|(i, _)| matches!(line.as_bytes().get(i + 1), Some(b'1'..=b'9')))
}

/// Rewrites one trimmed line. The options start after the last `$`, as in the crate.
pub fn rule(line: &str) -> Verdict {
    let Some(dollar) = line.rfind('$') else { return Verdict::Keep };
    let (pattern, options) = (&line[..dollar], &line[dollar + 1..]);
    if let Some(options) = matches!(pattern, "@@" | "@@*").then(|| generichide_options(options)).flatten() {
        let text = format!("||{}^${options}", hosts::GENERICHIDE);
        return Verdict::Replace(Rewritten { text, broad: Vec::new(), gate: None, lookaround: None });
    }
    let (at, body) = pattern.strip_prefix("@@").map_or(("", pattern), |body| ("@@", body));
    let regex = body.strip_prefix('/').and_then(|r| r.strip_suffix('/'));
    // The host depends only on the regex, so a `badfilter` copy of the rule gets the same one.
    let lookaround = regex
        .filter(|r| may_look_around(r))
        .and_then(|r| Some((lookaround::skeleton(r)?, format!("{:x}{}", fast_hash(r), hosts::REGEX_OFF))));
    let popup = is_popup_and_more(options);
    let changes = lookaround.is_some()
        || popup
        || is_important_redirect_rule(options)
        || options.split(',').any(|o| is_rewritten(split_option(o)));
    let host = regex.and_then(|r| gates::host_part(lookaround.as_ref().map_or(r, |(skeleton, _)| &skeleton.regex)));
    if (!changes && host.is_none()) || line.starts_with('!') || is_cosmetic(line) {
        return Verdict::Keep;
    }
    let Some(options) = Options::parse(options, popup) else {
        return if changes { Verdict::Drop } else { Verdict::Keep };
    };
    // The crate has an index key for the rule without `to=`.
    let keyed = (1..=MAX_KEYS).contains(&options.pages) || (regex.is_none() && has_token(body));
    let gate = host.filter(|_| !keyed).map(|host| {
        let mark = format!("{:x}{}", fast_hash(&format!("{host} {}", options.included.join("|"))), hosts::GATE);
        Gate { mark, host: host.to_string(), to: options.included.clone(), mask: 0 }
    });
    let mut to = options.excluded;
    to.extend(lookaround.iter().map(|(_, off)| off.clone()));
    let alone = gate.is_none() && options.included.is_empty();
    let mut included = Vec::new();
    match options.strict {
        // Said the other way round where it can serve as the key.
        Some(Strict::First) if alone => included.push(hosts::SAME_HOST.to_string()),
        Some(Strict::Third) if alone && options.first_party => included.push(hosts::OTHER_HOST.to_string()),
        Some(Strict::First) => to.push(hosts::OTHER_HOST.to_string()),
        Some(Strict::Third) => to.push(hosts::SAME_HOST.to_string()),
        None => {}
    }
    to.iter_mut().for_each(|host| host.insert(0, '~'));
    let mut broad = Vec::new();
    if let Some(gate) = &gate {
        included.push(gate.mark.clone());
    } else {
        let needs_mark = !keyed || !options.included.iter().all(|host| hosts::is_broad(host));
        for mut host in options.included {
            if needs_mark && hosts::is_broad(&host) {
                broad.push(host.clone());
                host.push_str(hosts::BROAD);
            }
            included.push(host);
        }
    }
    if included.is_empty() && !to.is_empty() && !keyed {
        included.push(hosts::ANY.to_string());
    }
    to.extend(included);
    let mut kept = options.kept.join(",");
    if !to.is_empty() {
        kept.push_str(if kept.is_empty() { "to=" } else { ",to=" });
        kept.push_str(&to.join("|"));
    }
    let pattern = match &lookaround {
        Some((skeleton, _)) => {
            let flag = if options.kept.iter().any(|o| o == "match-case") { "" } else { "(?i)" };
            format!("{at}/{flag}{}/", skeleton.regex)
        }
        None => pattern.to_string(),
    };
    let text = if kept.is_empty() { pattern } else { format!("{pattern}${kept}") };
    Verdict::Replace(Rewritten { text, broad, gate, lookaround })
}

/// `~name=value` as (negated, name, value).
fn split_option(option: &str) -> (bool, &str, Option<&str>) {
    let body = option.strip_prefix('~');
    let (name, value) = match body.unwrap_or(option).split_once('=') {
        Some((name, value)) => (name, Some(value)),
        None => (body.unwrap_or(option), None),
    };
    (body.is_some(), name, value)
}

fn is_popup_and_more(options: &str) -> bool {
    options.split(',').any(|o| o == "popup") && options.split(',').any(|o| TYPES.contains(&o))
}

fn is_important_redirect_rule(options: &str) -> bool {
    options.split(',').any(|o| o == "important") && options.split(',').any(|o| o.starts_with("redirect-rule="))
}

fn is_note((negated, name, value): (bool, &str, Option<&str>)) -> bool {
    !negated && (name == "reason" || (value.is_none() && !name.is_empty() && name.bytes().all(|b| b == b'_')))
}

fn is_rewritten(option: (bool, &str, Option<&str>)) -> bool {
    matches!(option.1, "to" | "denyallow" | "strict1p" | "strict3p")
        || matches!(option, (true, "document" | "doc", None))
        || is_note(option)
}

/// The options of the rule that stands for `@@*$ghide,…` when its `domain=` names an entity.
fn generichide_options(options: &str) -> Option<String> {
    let mut entity = false;
    let mut mapped = Vec::new();
    for raw in options.split(',') {
        mapped.push(match split_option(raw) {
            (false, "ghide" | "generichide", None) => "document,important",
            (false, "badfilter", None) => raw,
            (false, "domain" | "from", Some(hosts)) if excludes_only_plain_hosts(hosts) => {
                entity |= hosts.split('|').any(|h| h.ends_with(".*"));
                raw
            }
            _ => return None,
        });
    }
    entity.then(|| mapped.join(","))
}

/// The crate's own test: `##`, `#@#`, `#?#`… unless the line starts like a network rule.
fn is_cosmetic(line: &str) -> bool {
    if line.starts_with('|') || line.starts_with("@@|") {
        return false;
    }
    line.find('#').is_some_and(|i| line.as_bytes()[i + 1..].iter().take(3).any(|b| *b == b'#'))
}

/// The options of a rule, with what goes into `to=` taken out.
#[derive(Default)]
struct Options<'a> {
    kept: Vec<Cow<'a, str>>,
    /// The hosts of `to=`, and the excluded ones without their `~`.
    included: Vec<String>,
    excluded: Vec<String>,
    /// How many pages `domain=` says the rule is for.
    pages: usize,
    first_party: bool,
    strict: Option<Strict>,
}

#[derive(Clone, Copy)]
enum Strict {
    First,
    Third,
}

/// The crate indexes a rule by each of its pages up to this number.
const MAX_KEYS: usize = 256;

/// Whether the crate finds a word in the pattern to index the rule by: letters and digits between two
/// other characters, neither of them a `*`. It takes some more; those rules get a mark for nothing.
fn has_token(pattern: &str) -> bool {
    if pattern.starts_with("||") && pattern.split(['/', '^']).next().is_some_and(|host| host.contains('*')) {
        return false;
    }
    let is_word = |b: &u8| b.is_ascii_alphanumeric();
    let bytes = pattern.as_bytes();
    let words = bytes.split(|b| !is_word(b)).scan(0, |end, word| {
        let start = *end;
        *end += word.len() + 1;
        Some((start, start + word.len()))
    });
    let mut words = words.filter(|(start, end)| end - start > 1);
    words.any(|(start, end)| {
        let separates = |b: Option<&u8>| b.is_some_and(|b| b.is_ascii() && !matches!(b, b'*' | b'%'));
        start > 0 && separates(bytes.get(start - 1)) && separates(bytes.get(end))
    })
}

impl<'a> Options<'a> {
    /// `None` when the rule has to go.
    fn parse(options: &'a str, drop_popup: bool) -> Option<Self> {
        let mut parsed = Self::default();
        let mut has_to = false;
        let mut not_document = false;
        let first_choice = is_important_redirect_rule(options);
        let (mut strict_first, mut strict_third) = (false, false);
        for raw in options.split(',') {
            let option = split_option(raw);
            let (negated, name, value) = option;
            match name {
                "denyallow" => {
                    for host in value.filter(|_| !negated)?.split('|') {
                        if !is_plain_host(host) {
                            return None;
                        }
                        parsed.excluded.push(host.to_ascii_lowercase());
                    }
                }
                // Two `to=` would be an intersection; the crate keeps only the last one.
                "to" => {
                    let hosts = value.filter(|_| !negated && !has_to)?;
                    if !excludes_only_plain_hosts(hosts) {
                        return None;
                    }
                    has_to = true;
                    for host in hosts.split('|').filter(|h| !h.is_empty() && !h.starts_with('/')) {
                        match host.strip_prefix('~') {
                            Some(host) => parsed.excluded.push(host.to_ascii_lowercase()),
                            None => parsed.included.push(host.to_ascii_lowercase()),
                        }
                    }
                }
                "strict1p" | "strict3p" if value.is_none() => {
                    if (name == "strict1p") != negated {
                        strict_first = true;
                    } else {
                        strict_third = true;
                    }
                }
                "popup" if drop_popup => {}
                "document" | "doc" if negated && value.is_none() => not_document = true,
                "important" if first_choice => {}
                "redirect-rule" if first_choice => {
                    let value = value?;
                    let numbered = value.rsplit_once(':').and_then(|(name, n)| Some((name, n.parse::<i32>().ok()?)));
                    let (name, priority) = numbered.unwrap_or((value, 0));
                    parsed.kept.push(format!("redirect-rule={name}:{}", FIRST_CHOICE.saturating_add(priority)).into());
                }
                _ if is_note(option) => {}
                _ => {
                    if matches!(name, "domain" | "from") {
                        let hosts = value.unwrap_or_default();
                        if !excludes_only_plain_hosts(hosts) {
                            return None;
                        }
                        parsed.pages = hosts.split('|').filter(|h| !h.starts_with(['~', '/'])).count();
                    }
                    parsed.first_party |= matches!(raw, "1p" | "first-party" | "~3p" | "~third-party");
                    parsed.kept.push(raw.into());
                }
            }
        }
        if not_document {
            // `all` has the document in it.
            if parsed.kept.iter().any(|o| o == "all") {
                return None;
            }
            if !parsed.kept.iter().any(|o| TYPES.contains(&o.trim_start_matches('~'))) {
                parsed.kept.push(TYPES_BUT_DOCUMENT.into());
            }
        }
        // Both together set no limit, as in uBlock.
        if strict_first != strict_third {
            parsed.strict = Some(if strict_first { Strict::First } else { Strict::Third });
            if strict_first && !parsed.first_party {
                parsed.kept.push("1p".into());
            }
        }
        Some(parsed)
    }
}

/// A host name matched by its labels, or an entity (`site.*`), which [`hosts::Hosts`] adds.
fn is_plain_host(host: &str) -> bool {
    let host = host.strip_suffix(".*").unwrap_or(host);
    !host.is_empty() && host.bytes().all(is_host_byte)
}

fn is_host_byte(byte: u8) -> bool {
    byte.is_ascii_alphanumeric() || matches!(byte, b'.' | b'-' | b'_')
}

/// False when the crate would match more hosts than the list says: it hashes a wildcard or IDN
/// entry literally and skips a regex, so an exclusion written that way is lost, and a list whose
/// inclusions are all regexes includes everything.
fn excludes_only_plain_hosts(hosts: &str) -> bool {
    let mut included = 0;
    let mut regexes = 0;
    for host in hosts.split('|') {
        if let Some(excluded) = host.strip_prefix('~') {
            if !is_plain_host(excluded) {
                return false;
            }
        } else if host.starts_with('/') {
            regexes += 1;
        } else {
            included += 1;
        }
    }
    regexes == 0 || included > 0
}
