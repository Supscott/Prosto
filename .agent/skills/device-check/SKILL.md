---
name: device-check
description: Drive the connected Android phone to check Prosto (install, smoke test, page and UI probes, logs, short recordings). Use for any check on the device, in the main session or in a subagent given a checklist.
---

# Device checks

One user of the phone at a time, from the main checkout. A subagent running a checklist reports what it saw and does not edit, debug or write to the tracker.

## Setup
1. `rtk tools/device.sh wake` (`hold` first for a series: display off, phone stays unlocked on a charger, up to 3 h; `release` when done). If it refuses because there is no charger, ask the user to plug in right away rather than falling back to `wake`. If the phone is locked, report it; do not retry in a loop.
2. `rtk tools/smoke.sh` after changes to WebView attachment, tab switching, intents or the Activity. Run it first: it installs unless `--no-install`, and wipes the debug app's data unless `--keep-state`.
3. Otherwise `rtk tools/device.sh install` ("waiting" means another build runs).

## Commands (`rtk tools/device.sh …`)
- App: `start` `stop` `kill` `reset` `install [--force]` `open <url>` `caller` `home` `back` `enter` `top`
- Screen: `ui [--compressed] [--native]` · `tapui [--compressed] <exact label>` · `dock` · `bounds [n] [interval_ms] [class]` · `shot [name]` · `record <ms> -- <subcommand> [args]`
- Touch: `tap <x> <y>` · `tap <url-prefix> <css-selector>` · `taps x1,y1 x2,y2 …` · `swipe <x1> <y1> <x2> <y2> [ms]` · `type <ascii text>`
- Page: `visible` · `pages` · `js <url-prefix> <js>`
- Other: `log [-i] <regex> [n]` · `clearlog` · `fps [seconds]` · `serve [stop]` (fixtures at `http://127.0.0.1:8765/`) · `perms reset [perm…]` · `pill-timeout <ms>|reset` · `secure off|on`
- Exit codes: 3 locked, 4 no device, 5 the user's own app in front.

## Limits
- Never touch `com.jestk.browser`, the user's own install. On exit 5 run `device.sh home`, report the check as blocked, and do not repeat the step that opened the link. Do not tap things that open external links (PRO-267).
- `reset` and `perms reset` only when the check asks for it: they destroy state.
- Do not switch dock tabs rapidly (PRO-115): tap one, confirm with `visible`, then the next.
- Whether motion or a gesture feels right is the user's call; `record` a clip for them. How a still screen looks is yours.
- End with `serve stop` if you started it, and `sleep`.

## Techniques
- Chain a check's steps with `&&`, ending with the command that reads the result. Prefer a state or number (`ui`, `visible`, `pages`, `js`, `log`, `top`) over a screenshot; take a `shot` for layout.
- Read exact UI labels from the string resources. Navigate by tap or typing: the app blocks script navigation without a gesture.
- Phone settings change results (animator scale, battery saver, theme): read them before judging. Judge `fps` by UI frames/s.
- Time-based behaviour: age `shared_prefs/<name>.xml` through `adb shell run-as com.jestk.browser.debug`, then cold start.
- Fullscreen needs a real gesture: inject a button whose handler calls `requestFullscreen()` and press it with `tap <url-prefix> <selector>` (`CDP_GESTURE=1` is not enough).
- `secure off` lets `shot` capture incognito (debug build); `secure on` afterwards.
- CDP tracing, cookies, storage: the `adb-webview-testing` skill.
