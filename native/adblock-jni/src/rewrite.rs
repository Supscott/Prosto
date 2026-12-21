//! Rewrites uBlock Origin rule options that adblock-rust does not know into options it has; the
//! crate drops a whole rule for one unknown option. Works on the list text in native memory, so
//! bundled and downloaded lists get it alike and the Java heap holds no second copy.
//!
//! | option | becomes | exact? |
//! | --- | --- | --- |
//! | `denyallow=a\|b` | `to=~a\|~b`, merged into an existing `to=` | yes |
//! | `strict1p` | `1p` | wider: also requests between subdomains of one site |
//! | `strict3p` | `3p` | narrower: misses requests between subdomains of one site |
//! | `strict3p` with `1p`, `strict1p` with `3p` | rule dropped | no equal |
//! | `reason=…`, `_`, `__`, … | removed | yes, both are notes |
//! | `@@*$ghide,domain=site.*` | `\|\|generichide.invalid^$document,important,domain=site.*` | yes, see `core::cosmetic_json` |
//!
//! Any other unknown option (`header=`, `ipaddress=`, …) stays, so the crate drops the rule: a rule
//! never loses an option that limits it. For the same reason a rule with `to=` or a rewritten option
//! is dropped when it excludes a host the crate cannot match (a wildcard other than `site.*`, a
//! regex, an IDN): the crate would skip that exclusion.

use crate::hosts;

/// What to do with one line of a list.
#[derive(Debug, PartialEq)]
pub enum Verdict {
    Keep,
    Drop,
    Replace(String),
}

/// Applies [`rule`] to every line it can change. Few lines are, so the rest is passed over quickly:
/// calling it for each line costs a tenth of the whole engine build. Returns `text` itself, not a
/// copy, when no line changes.
pub fn list(text: String) -> String {
    let mut out: Option<String> = None;
    let mut copied = 0;
    let mut next = 0;
    while let Some(found) = text[next..].find('$') {
        let dollar = next + found;
        let end = text[dollar..].find('\n').map_or(text.len(), |i| dollar + i + 1);
        if !may_change(&text.as_bytes()[dollar + 1..end]) {
            next = end;
            continue;
        }
        let start = text[next..dollar].rfind('\n').map_or(next, |i| next + i + 1);
        let verdict = rule(text[start..end].trim());
        if verdict != Verdict::Keep {
            let out = out.get_or_insert_with(|| String::with_capacity(text.len() + text.len() / 32));
            out.push_str(&text[copied..start]);
            if let Verdict::Replace(rule) = verdict {
                out.push_str(&rule);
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

/// Appends the entities (`site.*`) that rules name in a host option, in lower case. Finds some that
/// are none (`=a.*,` in a selector), which does no harm.
pub fn entities(text: &str, found: &mut Vec<String>) {
    let bytes = text.as_bytes();
    for (dot, _) in text.match_indices(".*") {
        if !matches!(bytes.get(dot + 2), None | Some(b'|' | b',' | b'\n' | b'\r')) {
            continue;
        }
        let start = bytes[..dot].iter().rposition(|b| !is_host_byte(*b)).map_or(0, |i| i + 1);
        if start > 0 && start < dot && matches!(bytes[start - 1], b'=' | b'|' | b'~') {
            found.push(text[start..dot + 2].to_ascii_lowercase());
        }
    }
}

/// False when no option in `options`, what follows the first `$` of a line, is one [`rule`] rewrites.
fn may_change(options: &[u8]) -> bool {
    const NAMES: [&[u8]; 8] =
        [b"to", b"denyallow", b"strict1p", b"strict3p", b"reason", b"_", b"ghide", b"generichide"];
    let mut option_start = true;
    for (i, byte) in options.iter().enumerate() {
        if option_start {
            if matches!(byte, b't' | b'd' | b's' | b'r' | b'_' | b'g') && NAMES.iter().any(|n| options[i..].starts_with(n)) {
                return true;
            }
            if *byte == b'~' {
                continue;
            }
        }
        option_start = matches!(byte, b',' | b'$');
    }
    false
}

/// Rewrites one trimmed line. The options start after the last `$`, as in the crate.
pub fn rule(line: &str) -> Verdict {
    let Some(dollar) = line.rfind('$') else { return Verdict::Keep };
    let options = &line[dollar + 1..];
    if let Some(options) = matches!(&line[..dollar], "@@" | "@@*").then(|| generichide_options(options)).flatten() {
        return Verdict::Replace(format!("||{}^${options}", hosts::GENERICHIDE));
    }
    if !options.split(',').any(|o| is_rewritten(split_option(o))) || line.starts_with('!') || is_cosmetic(line) {
        return Verdict::Keep;
    }
    match rewrite_options(options) {
        Some(options) if options.is_empty() => Verdict::Replace(line[..dollar].to_string()),
        Some(options) => Verdict::Replace(format!("{}${options}", &line[..dollar])),
        None => Verdict::Drop,
    }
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

fn is_note((negated, name, value): (bool, &str, Option<&str>)) -> bool {
    !negated && (name == "reason" || (value.is_none() && !name.is_empty() && name.bytes().all(|b| b == b'_')))
}

fn is_rewritten(option: (bool, &str, Option<&str>)) -> bool {
    matches!(option.1, "to" | "denyallow" | "strict1p" | "strict3p") || is_note(option)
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

/// The new option list, or `None` when the rule has to go.
fn rewrite_options(options: &str) -> Option<String> {
    let mut kept: Vec<&str> = Vec::new();
    let mut to: Vec<String> = Vec::new();
    let mut has_to = false;
    let (mut first, mut third, mut strict_first, mut strict_third) = (false, false, false, false);
    for raw in options.split(',') {
        let option = split_option(raw);
        let (negated, name, value) = option;
        match name {
            "denyallow" => {
                for host in value.filter(|_| !negated)?.split('|') {
                    if !is_plain_host(host) {
                        return None;
                    }
                    to.push(format!("~{}", host.to_ascii_lowercase()));
                }
            }
            // Two `to=` would be an intersection; the crate keeps only the last one.
            "to" => {
                let hosts = value.filter(|_| !negated && !has_to)?;
                if !excludes_only_plain_hosts(hosts) {
                    return None;
                }
                has_to = true;
                to.extend(hosts.split('|').map(str::to_ascii_lowercase));
            }
            "strict1p" | "strict3p" if value.is_none() => {
                if (name == "strict1p") != negated {
                    strict_first = true;
                } else {
                    strict_third = true;
                }
            }
            _ if is_note(option) => {}
            _ => {
                match name {
                    "1p" | "first-party" => *(if negated { &mut third } else { &mut first }) = true,
                    "3p" | "third-party" => *(if negated { &mut first } else { &mut third }) = true,
                    "domain" | "from" if !excludes_only_plain_hosts(value.unwrap_or_default()) => return None,
                    _ => {}
                }
                kept.push(raw);
            }
        }
    }
    if strict_first {
        if third || strict_third {
            return None;
        }
        if !first {
            kept.push("1p");
        }
    } else if strict_third {
        if first {
            return None;
        }
        if !third {
            kept.push("3p");
        }
    }
    let mut result = kept.join(",");
    if !to.is_empty() {
        if !result.is_empty() {
            result.push(',');
        }
        result.push_str("to=");
        result.push_str(&to.join("|"));
    }
    Some(result)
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
