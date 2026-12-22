//! Pure logic on top of adblock-rust. No JNI types here, so `cargo test` covers it on the host.

use adblock::cosmetic_filter_cache::UrlSpecificResources;
use adblock::resources::Resource;
use serde::Serialize;
use std::collections::HashSet;
use std::panic::{catch_unwind, AssertUnwindSafe};

pub use crate::engine::Engine;
use crate::hosts;

pub const BLOCK: i32 = 1;
pub const IMPORTANT: i32 = 2;
pub const EXCEPTION: i32 = 4;
pub const REDIRECT: i32 = 8;
pub const MATCHED: i32 = 16;

/// A bit of the `type` argument of [`check`] next to the type code: report a matching exception
/// ([`EXCEPTION`]) even when no blocking rule matched.
pub const REPORT_EXCEPTIONS: i32 = 0x100;

/// Bits of the `type` argument for the method of the request, for rules with `$method`. Without one, or
/// with both, it is a GET; that is also how the caller passes a method it does not know.
pub const POST: i32 = 0x200;
pub const HEAD: i32 = 0x400;

/// The [`request_type`] code of a page.
const DOCUMENT: i32 = 1;

pub const VERSION: &str = concat!("6-adblock-", "0.13.9");

const _: fn() = || {
    fn assert_send_sync<T: Send + Sync>() {}
    assert_send_sync::<Engine>();
};

/// An engine with a spin-then-yield lock in front of it. adblock-rust holds one `std::sync::Mutex`
/// (its regex manager) for a whole network check, so concurrent callers queue on it anyway; on
/// Android a contended futex parks and wakes threads so slowly that four WebView IO threads turned
/// a ~30 µs check into ~2 ms at the median. A short spin before yielding keeps the waiters on CPU
/// for the few microseconds a check takes, so the inner mutex is never contended.
pub struct Guarded {
    engine: Engine,
    busy: std::sync::atomic::AtomicBool,
}

const SPINS_BEFORE_YIELD: u32 = 200;

impl Guarded {
    pub fn new(engine: Engine) -> Self {
        Self { engine, busy: std::sync::atomic::AtomicBool::new(false) }
    }

    /// Exclusive access for setup (resources) before the handle is shared.
    pub fn engine_mut(&mut self) -> &mut Engine {
        &mut self.engine
    }

    pub fn with<T>(&self, f: impl FnOnce(&Engine) -> T) -> T {
        use std::sync::atomic::Ordering;
        let mut spins = 0u32;
        while self.busy.compare_exchange_weak(false, true, Ordering::Acquire, Ordering::Relaxed).is_err() {
            spins += 1;
            if spins < SPINS_BEFORE_YIELD {
                std::hint::spin_loop();
            } else {
                std::thread::yield_now();
            }
        }
        struct Release<'a>(&'a std::sync::atomic::AtomicBool);
        impl Drop for Release<'_> {
            fn drop(&mut self) {
                self.0.store(false, std::sync::atomic::Ordering::Release);
            }
        }
        let _release = Release(&self.busy);
        f(&self.engine)
    }
}

/// Runs `f`, turning a panic into `None`.
pub fn guard<T>(f: impl FnOnce() -> Option<T>) -> Option<T> {
    catch_unwind(AssertUnwindSafe(f)).ok().flatten()
}

pub fn request_type(code: i32) -> Option<&'static str> {
    Some(match code {
        0 => "other",
        1 => "document",
        2 => "subdocument",
        3 => "image",
        4 => "stylesheet",
        5 => "script",
        6 => "font",
        7 => "media",
        8 => "xmlhttprequest",
        9 => "websocket",
        10 => "ping",
        _ => return None,
    })
}

/// See [`Engine::from_lists`].
pub fn from_lists(lists: Vec<String>, trusted: &[bool]) -> Option<Engine> {
    guard(|| Engine::from_lists(lists.into_iter().map(Ok::<_, std::io::Error>), trusted).ok())
}

/// [`from_lists`] with the lists read here, one after another, so that the Java heap never holds one:
/// a 19 MB list takes 37 MB there (APP-593). `None` when a file cannot be read.
pub fn from_list_files(paths: &[String], trusted: &[bool]) -> Option<Engine> {
    guard(|| Engine::from_lists(paths.iter().map(|path| std::fs::read(path).map(text)), trusted).ok())
}

/// Malformed UTF-8 becomes U+FFFD, as when Java decodes the file: it costs the rules it stands in, not the list.
fn text(bytes: Vec<u8>) -> String {
    String::from_utf8(bytes).unwrap_or_else(|e| String::from_utf8_lossy(e.as_bytes()).into_owned())
}

pub fn from_serialized(bytes: &[u8]) -> Option<Engine> {
    guard(|| Engine::deserialize(bytes))
}

/// Reads a blob written by [`serialize_to_file`]. The bytes stay in native memory: a 32 MB Strict
/// engine read through the Java heap ran a 96 MB app heap out (APP-592).
pub fn from_serialized_file(path: &str) -> Option<Engine> {
    guard(|| from_serialized(&std::fs::read(path).ok()?))
}

/// Writes the serialized engine to `path`; false on any I/O error (the file may be partial then).
pub fn serialize_to_file(engine: &Engine, path: &str) -> bool {
    guard(|| Some(std::fs::write(path, engine.serialize()).is_ok())).unwrap_or(false)
}

/// Accepts a JSON array of resources, or an object with a `resources` array (the stubs file).
pub fn load_resources(engine: &mut Engine, json: &str) -> bool {
    guard(|| {
        let value: serde_json::Value = serde_json::from_str(json).ok()?;
        let array = match value {
            serde_json::Value::Object(mut o) => o.remove("resources")?,
            other => other,
        };
        let resources: Vec<Resource> = serde_json::from_value(array).ok()?;
        engine.use_resources(resources);
        Some(true)
    })
    .unwrap_or(false)
}

/// The type and the method in a `type` argument.
fn type_and_method(type_code: i32) -> Option<(&'static str, &'static str)> {
    let method = match type_code & (POST | HEAD) {
        POST => "POST",
        HEAD => "HEAD",
        _ => "GET",
    };
    Some((request_type(type_code & !(REPORT_EXCEPTIONS | POST | HEAD))?, method))
}

/// `type_code` is a [`request_type`] code, optionally with [`REPORT_EXCEPTIONS`] and [`POST`] or [`HEAD`].
pub fn check(engine: &Engine, url: &str, source: &str, type_code: i32) -> i32 {
    guard(|| {
        let force_exceptions = type_code & REPORT_EXCEPTIONS != 0;
        let (request_type, method) = type_and_method(type_code)?;
        let r = engine.check(url, source, request_type, method, force_exceptions)?;
        let mut flags = 0;
        if r.should_block() {
            flags |= BLOCK;
        }
        if r.important {
            flags |= IMPORTANT;
        }
        if r.exception.is_some() {
            flags |= EXCEPTION;
        }
        if r.redirect.is_some() {
            flags |= REDIRECT;
        }
        if r.filter.is_some() {
            flags |= MATCHED;
        }
        Some(flags)
    })
    .unwrap_or(0)
}

pub fn redirect(engine: &Engine, url: &str, source: &str, type_code: i32) -> Option<String> {
    guard(|| {
        let (request_type, method) = type_and_method(type_code)?;
        engine.check(url, source, request_type, method, false)?.redirect
    })
}

#[derive(Serialize, Default)]
struct Cosmetic {
    hide: Vec<String>,
    exceptions: Vec<String>,
    procedural: Vec<String>,
    generichide: bool,
    scriptlets: Vec<Vec<String>>,
}

fn sorted(set: HashSet<String>) -> Vec<String> {
    let mut v: Vec<String> = set.into_iter().collect();
    v.sort();
    v
}

/// The cosmetic data of a page, with the `$generichide` exceptions that [`rewrite`] turned into a
/// question the engine can answer: the crate makes the request for them itself, without entities.
fn cosmetic_resources(engine: &Engine, url: &str) -> UrlSpecificResources {
    let generichide_page = format!("https://{}/", hosts::GENERICHIDE);
    let mut resources = engine.url_cosmetic_resources(url);
    if !resources.generichide && check(engine, &generichide_page, url, DOCUMENT) & IMPORTANT != 0 {
        let generic = engine.url_cosmetic_resources(&generichide_page).hide_selectors;
        resources.hide_selectors.retain(|selector| !generic.contains(selector));
        resources.generichide = true;
    }
    resources
}

pub fn cosmetic_json(engine: &Engine, url: &str) -> String {
    guard(|| {
        let r = cosmetic_resources(engine, url);
        let c = Cosmetic {
            hide: sorted(r.hide_selectors),
            exceptions: sorted(r.exceptions),
            procedural: sorted(r.procedural_actions),
            generichide: r.generichide,
            scriptlets: parse_scriptlets(&r.injected_script),
        };
        serde_json::to_string(&c).ok()
    })
    .unwrap_or_else(|| "{}".to_string())
}

pub fn hidden_selectors(
    engine: &Engine,
    classes: Vec<String>,
    ids: Vec<String>,
    exceptions: Vec<String>,
) -> Vec<String> {
    let exceptions: HashSet<String> = exceptions.into_iter().collect();
    guard(|| Some(engine.hidden_class_id_selectors(classes, ids, &exceptions))).unwrap_or_default()
}

fn is_placeholder(s: &str) -> bool {
    s.strip_prefix("{{")
        .and_then(|r| r.strip_suffix("}}"))
        .is_some_and(|n| !n.is_empty() && n.bytes().all(|b| b.is_ascii_digit()))
}

/// The engine renders every template scriptlet as `try {\n<body>\n} catch ( e ) { }\n`, where the
/// body is the stub's JSON array with `{{n}}` filled by JSON-escaped arguments. Bodies are single
/// lines because the engine escapes newlines inside arguments. Unfilled trailing slots are dropped.
pub fn parse_scriptlets(injected: &str) -> Vec<Vec<String>> {
    injected
        .lines()
        .filter(|l| l.starts_with('['))
        .filter_map(|l| serde_json::from_str::<Vec<String>>(l).ok())
        .map(|mut v| {
            while v.len() > 1 && v.last().is_some_and(|s| is_placeholder(s)) {
                v.pop();
            }
            v
        })
        .collect()
}
