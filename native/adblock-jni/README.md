# adblock-jni

Thin JNI wrapper around Brave's [adblock-rust](https://crates.io/crates/adblock) for the Prosto
browser. Kotlin side: `com.jestk.browser.engine.adblock.AdblockNative` (contract in the content
blocking plan). The prebuilt `.so` files are committed under `app/src/main/jniLibs/`, so Gradle
builds need no Rust.

## Layout

- `src/core.rs`: pure logic (request check, cosmetic JSON, scriptlet parsing, type code mapping).
  Tested on the host.
- `src/engine.rs`: the crate's engine with the notes our rewritten rules need, and their file format.
- `src/hosts.rs`: builds a request with the host hashes the crate does not compute (see "Entities").
- `src/rewrite.rs`: rewrites rules whose options adblock-rust drops or ignores, before it parses a list
  (see "Rule rewrites").
- `src/glue.rs`: the `Java_com_jestk_browser_engine_adblock_AdblockNative_*` exports. Every call
  returns its safe value (0, null, `{}`) on bad input or panic and never throws.
- `tests/engine.rs`, `tests/hosts.rs`, `tests/rewrite.rs`, `tests/fixtures.rs`: `cargo test` suite. The first loads `tools/filterlists/scriptlet_stubs.json`, so the
  contract with `tools/build_scriptlets.mjs` is pinned by a test.

## Pinned versions

`adblock =0.13.9` (features `embedded-domain-resolver`, `full-regex-handling`, `css-validation`; default features off,
which drops `single-thread`), `jni =0.21.1`, Rust as in `rust-toolchain.toml`, NDK r28 (`28.2.13676358`), platform 26.
`nativeVersion()` returns `4-adblock-0.13.9`; the serialized engine format is only valid for the same
crate version and the same notes behind the blob, so cache file names must carry it. The blob goes through a file, never a Java byte
array (`createFromSerializedFile`, `serializeToFile`): a Strict engine is 32 MB, which a small Java heap
cannot hold next to the lists.

## Rebuild

```
tools/build_native.sh
```

Checks the toolchain, runs `cargo test`, builds `arm64-v8a`, `armeabi-v7a` and `x86_64` with
`cargo ndk`, links with `-z max-page-size=16384`, and fails unless every `LOAD` segment has
alignment >= 0x4000 (`llvm-readelf -l`). Prerequisites: rustup with the three Android targets,
`cargo-ndk`, an Android NDK under `$ANDROID_HOME/ndk`.

## Thread safety

With default features off, `Engine` is `Send + Sync`; `core.rs` asserts it at compile time
(`assert_send_sync::<Engine>()`). But adblock-rust holds one `std::sync::Mutex` (its regex manager)
for a whole network check, so concurrent checks run one at a time anyway. On a Motorola Edge 60
Fusion, four threads hammering one engine took a 27 us check to p50 2.3 ms / p99 8.7 ms: a contended
futex parks and wakes threads far slower than the check itself. Each handle therefore holds a
`core::Guarded` engine, a spin-then-yield lock in front of the engine; with it the same run is
p50 88 us / p99 377 us, close to plain queueing (pinned by `guarded_engine_serves_concurrent_callers_correctly`).
Rules for the Kotlin caller:

- `checkRequest`, `checkRequestRedirect`, `urlCosmeticResources`, `hiddenClassIdSelectors` and
  `serialize` may be called from any thread; they serialise on the handle's guard.
- `useResources` takes `&mut Engine`: call it right after create/deserialize, before the handle is
  shared. `destroy` must not race with any other call (Kotlin holds a write lock).

## Lists and trust (`createFromLists`)

The second argument says for each list whether it may use `trusted-*` scriptlets, which can write any
value or run any code in a page. A trusted list is parsed with permission bit 1, the one the stubs of
those scriptlets ask for (`"permission": 1`); from any other list such a rule does nothing. An array of
another length than the lists trusts none. The permission is part of the serialized engine. The Kotlin
side trusts uBlock's own lists and `prosto.txt` (`"trusted"` in `tools/filterlists/lists.json`).

## Rule rewrites (`src/rewrite.rs`)

adblock-rust skips a rule with an option it does not know. These uBlock options have an equivalent, so
`from_lists` rewrites them:

| In the list | Becomes | Same meaning? |
| --- | --- | --- |
| `denyallow=a\|b` | `to=~a\|~b`, joined with a `to=` of the rule | yes |
| `strict1p` | `1p` | wider: also other subdomains of the site |
| `strict3p` | `3p`; dropped next to `3p` | narrower: not other subdomains of the site |
| `strict1p` with `3p`, `strict3p` with `1p` | rule dropped | no equivalent |
| `reason=...` | removed | yes, it is only a text for the block page |
| `_____` | removed | yes, a placeholder |

| `@@*$ghide,domain=site.*` | `\|\|generichide.invalid^$document,important,domain=site.*` | yes, see "Entities" |

A rule is dropped rather than widened when a host in `denyallow=` or an excluded `to=`/`domain=` host is
one the crate cannot match (a wildcard other than `site.*`, a regex, an IDN). Still skipped by the crate: `ipaddress`, `header`,
`urlskip`, `uritransform`, `replace`, `permissions`, `cname`, `top`, `ehide`, `shide`, `inline-script`.

## Entities (`src/hosts.rs`)

`site.*` in `domain=`, `from=`, `to=` or `denyallow=` is the site under any public suffix: `site.com`,
`www.site.co.uk`, not `mysite.com` or `site.example.com`. adblock-rust compares the hosts of a rule and a
request by the hash of their text and knows no entities, so it hashes `site.*` as it stands. We build the
request ourselves and add the hashes of `www.site.*` and `site.*` to those of its hosts, but only of
entities some list names (kept in the notes behind the serialized engine): each further hash is looked up
in every table of the engine, and adding them all made a check 12% slower.

The crate makes the request for `$generichide` itself, without these hashes. A `@@*$ghide` exception with
an entity therefore becomes an `$important` block rule for the made-up page `generichide.invalid`, and
`urlCosmeticResources` asks whether that page would be blocked from the real one.

## `checkRequest` type and flags

`type` is the type code, optionally with bit `0x100`, which asks for exceptions too: a request that no rule
blocks but an exception allows then answers `4` EXCEPTION, where it is `0` without the bit. It costs one more
lookup, so set it only where an exception matters by itself.

`1` BLOCK, `2` IMPORTANT, `4` EXCEPTION, `8` REDIRECT, `16` MATCHED (a block filter matched, even if
excepted). `0` = allow, also for every error (empty or unparseable URL, unknown type code).

## Resources JSON (`useResources`)

A JSON array of adblock-rust `Resource` objects, or an object with a `resources` array (extra keys
such as `_format` are ignored). Resources replace the previous set and are not serialized with the
engine: call it again after every `createFromSerializedFile`.

- Redirect resources: `{"name":"googletagmanager_gtm.js","aliases":[...],"kind":{"mime":"application/javascript"},"content":"<base64>"}`.
- Scriptlet stubs (format finally used; generated by `tools/build_scriptlets.mjs` into
  `tools/filterlists/scriptlet_stubs.json`):
  `{"name":"json-prune.js","aliases":[...],"kind":"template","content":"<base64>"}` where the
  decoded content is the single-line JSON array `["json-prune","{{1}}","{{2}}",...,"{{10}}"]`.
  adblock-rust fills `{{n}}` with the JSON-escaped arguments of `##+js(name, a1, a2)` and emits
  `try {\n<array>\n} catch ( e ) { }\n` per scriptlet. `urlCosmeticResources` parses each array
  line back into `[name, arg1, ...]` and drops trailing unfilled `{{n}}` slots, so no JS is ever
  returned. Up to 10 arguments. Aliases (`aopr`, `acs`, ...) resolve to the canonical name stored
  in the stub body, which is the key into the `scriptlets.js` bundle. `"permission": 1` marks a
  scriptlet only a trusted list may use.
- Redirect scripts that are scriptlets too (`##+js(noeval)`): their text ends with the line `["noeval"]`,
  the same array line a stub gives, naming the copy in the bundle.

## `urlCosmeticResources` JSON

`{"hide":[..],"exceptions":[..],"procedural":[..],"generichide":false,"scriptlets":[["json-prune","a","b"]]}`;
on error `{}`. Sets are sorted for stable output.

`procedural` holds one JSON-encoded adblock-rust `ProceduralOrActionFilter` string per rule:
`{"selector":[{"type":"css-selector","arg":".a"},{"type":"has-text","arg":"/foo/i"}],"action":{"type":"remove"}}`.
`selector` is a list of operators (`css-selector`, `has-text`, `upward`, `xpath`, `matches-css`,
`matches-css-before`, `matches-css-after`, `matches-attr`, `matches-path`, `min-text-length`; each
`arg` is a string); `action` is absent (hide) or one of `remove`, `style`, `remove-attr`,
`remove-class` (`arg` is a string except for `remove`). The `css-validation` crate feature is
required: without it adblock-rust keeps `.a:has-text(x)` as one opaque CSS selector and puts it
into `hide`, where it invalidates the whole stylesheet rule it is grouped into (pinned by
`procedural_operators_are_split_out_of_the_hide_list`).

## `$popup`

adblock-rust has no popup request type, so `||host^$popup` never matches a `document` request
(pinned by `popup_option_does_not_block_document_requests`). The Kotlin side compiles the lists'
`$popup` rules into a third, small "popup" engine, rewritten to `$document` (`PopupRules`), and
checks a popup's target there as a `document` request with the opener as source; this covers
path rules, `domain=`, exceptions and downloaded lists (pinned by
`rewritten_popup_rules_block_the_fixture_popup_targets`). The build-time `$popup` host list is only
the fallback before the engines are ready.

## Sizes (stripped, LTO, `opt-level = 3`, 16 KB aligned)

| ABI | bytes |
| --- | --- |
| arm64-v8a | 3,407,008 |
| armeabi-v7a | 2,343,788 |
| x86_64 | 3,604,344 |

`opt-level = 3` over `"z"`: on the phone a check takes p50 14 us vs 28 us (p99 20 vs 40 us), which
halves the time each check holds the guard, for about 17% more library size (arm64 2.79 MB with `z`).

## License

adblock-rust is MPL-2.0 (`LICENSES/MPL-2.0.txt`), statically linked; the source is the crates.io
release `adblock 0.13.9`. This wrapper is part of Prosto (GPL-3.0).
