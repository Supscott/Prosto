# Prosto Browser: agent notes

Android browser in Kotlin, Compose and WebView. [`LESSONS.md`](LESSONS.md) lists the platform traps no check catches: read it before touching WebView, Compose state or tests. Open work lives only in the file tracker `../swiler2`; the `work` skill takes tickets from it.

## Working with the user
- A symptomatic bug report ("sometimes X breaks"): ask for the exact repro steps before guessing across paths.
- UI tweaks: find the current value first and offer concrete options ("spacing is 8.dp; 4.dp or 6.dp?").
- A ticket you have checked (tests, previews, emulator) goes to *done*. *in_review* is only for what a person has to judge or do: smooth motion and gestures, looks, their own account, a decision or a public action. When a check needs the phone, ask for it: the user will hand it over.

## Checking
- `rtk tools/verify.sh`, once, when the change is finished: invariants and the tests related to the changed files (generator, script and device-guard checks when their inputs changed). `--base <rev>` compares with that revision instead of the merge base with main; `--dry-run` prints the selection.
- `rtk tools/verify.sh --all` (every test and Lint) belongs to a release. Before that, run it only after changing Gradle files or lint config, which nothing else checks.
- Hooks run `tools/check_invariants.py` after every edit under `app/` and `tools/`, and refuse edits to generated files, naming the generator.
- Unit tests by hand: `rtk tools/gradle_lock.sh ./gradlew testDebugUnitTest --tests …`; bare `./gradlew test` fails on `testReleaseUnitTest`. In coroutine tests `advanceUntilIdle()` skips `backgroundScope` work: use `runCurrent()`.
- Previews: `rtk tools/preview.sh <TestName> …` renders Compose previews to PNG without a device. For UI work look at light, dark and fontScale 1.3 (the user's phone is at 1.15); no fixed heights around text.
- Devices: the `device-check` skill. Check on the emulator (`tools/emulator.sh start`: AVD `light34wv`, Android 34, 720×1560, the phone's WebView) whatever it can show, WebView and site behaviour included; use the phone only for anti-bot checks (the emulator's GPU name gives it away), Android 17 behaviour and how smooth something feels. For a quick look at layout, page rendering or a crash, `tools/apksim.sh` (Google's `apksim`: the debug APK on the Mac in about a second, no emulator, headless unless `--window`) is cheaper; it has no devtools socket, reports Android 10 and is not the phone's WebView, so it never counts as the device check. Never touch `com.jestk.browser` (the user's own install). Changes to WebView attachment, tab switching, intents or the Activity need a `tools/smoke.sh` run.

## Tools
- Prefix commands with `rtk` where its filtering helps (git, test runs). Never add a PreToolUse hook that rewrites Bash input: it voids auto mode's review of every call in that response.
- Parallel Bash calls share one shell, so do not change its folder: use absolute paths or `git -C` (a later `cd` back gets its call refused).
- Tracker: `../swiler2` (format and rules in its `AGENTS.md`), one file per ticket, `<project>/<ID>.md` (`app/APP-N.md`, `landing/LAN-N.md`, `desktop/DSK-N.md`), text edited in place. `"/Applications/Swift Todo.app/Contents/MacOS/tix" --workspace ../swiler2` lists (`list --open`), creates (`new`, the only way to get a number), moves (`move`), sets fields (`set`), links (`link`) and checks (`check`). Never rename a ticket file or change its `id`; close a ticket with `status: canceled`, never delete it. A subagent may change the status and notes of its own tickets; creating tickets and `check` stay with the main session. Old `PRO-N` numbers in commits and comments map to new IDs in `../tracker/PRO-to-swiler2.tsv`; `../tracker` keeps only attachments and specs.
- Large files: map with `python3 tools/outline.py <file>`, read by offset/limit. A move-only refactoring moves bodies verbatim, keeps public API, tests and log tags, and is checked with `python3 tools/move_check.py <base> [--sub OLD=NEW]`.
- Gradle builds take a repo-wide lock (`tools/gradle_lock.sh`), so a second build waits. On a Kotlin `OutOfMemoryError` rerun `verify.sh` or `preview.sh` with `LOW_MEM=1`.
- A fresh worktree lacks `local.properties`: `tools/ensure_worktree_files.sh`. `CLAUDE.md` is a symlink the Edit tool refuses: edit `AGENTS.md`.
- `app/src/main/baseline-prof.txt` names the classes Android compiles ahead (start, Home, dock, menus). `tools/baseline_profile.sh` makes it on the emulator in 3 minutes: run it after adding a screen and before a release.
- Debug-only code and intent filters go in `src/debug`, never `src/main`.
- Subagents: you may give independent tickets (different files, or the landing repo) to parallel subagents in worktrees without a separate request from the user, when each ticket is big enough to repay a cold start. Do small tickets yourself; tickets that share files run one after another. At most two run Gradle at once: the user's MacBook is weak and gets hot. Use fewer when it is hot, and tell the user. Also use one when output would swamp your context; for a lookup with a checkable answer pass `model: "haiku"`.

## After the work
- A non-obvious trap goes to `LESSONS.md` (`python3 tools/harness_reflect.py add`; at most 12 are active, so `graduate` one when it is full); better, make it an invariant or a test.
- Anything else you found goes to the tracker: search first (`tix --workspace ../swiler2 search <words>`), then `tix --workspace ../swiler2 new "<title>" --project app|landing --tag feat|improvement|bug --tag agent[,harness]` and write `## Description` and `## Acceptance criteria` into the file. Status *backlog* (the `new` default); `harness` (scripts, invariants, docs and prompts) only when a tool is broken, gave a wrong result or stopped work on the app, not for ideas to improve it; `verif` only on a `bug` with evidence; `desktop` tickets are the user's.

## Architecture invariants

### Favicons
- The only source of a page's favicon is `WebChromeClient.onReceivedIcon`. Never read it in `WebViewClient` (`onPageStarted`/`view.favicon` return the previous page's icon on cross-domain navigation).
- Check `isSameDomain(tab.url, pageUrl)` before updating a tab's favicon or domain cache; on cross-domain navigation call `FaviconManager.deleteTabFavicons(tabId)`.

### Compose and WebView
- No unkeyed `remember { }` capturing volatile values (`currentTab`, `targetUrl`) in `WebViewContainer`; use `rememberUpdatedState` or look the tab up by id.
- No `Modifier.blur()` and no `dev.chrisbanes.haze`: a live WebView under blur flickers on Android 12+.
- The domain layer stays pure Kotlin: no `android.view/widget/graphics` or Compose types.

### Content scripts and anti-bot
- User-Agent metadata: read `WebSettingsCompat.getUserAgentMetadata`, keep Chromium's brands, GREASE and versions; only map `"Android WebView"` → `"Google Chrome"` (as DuckDuckGo does).
- Never inject ad-blocking, auto-consent or user scripts into challenge pages (`challenges.cloudflare.com`, `cloudflarecaptcha.com`, `/cdn-cgi/challenge-platform`).
- Injected scripts leave no trace: no `window.*` names (even non-enumerable), no replaced natives (`Function.prototype.toString.call` exposes them). Patch a native only while needed (see the fullscreen orientation bridge in `assets/scripts/content_bootstrap.js`). Theme goes through `UiModeManager.setApplicationNightMode`, never a `matchMedia` polyfill. Verify on the phone with `tools/device.sh js`, against the signal table in `docs/specs/2026-11-codebase-review.md` §5.
- Ad-block assets (`adblock_domains.txt`, `adblock_popup_hosts.txt`, `assets/filters/**`, `assets/adblock/**`, `assets/scripts/scriptlets.js`) and `app/schemas/**` are generated; the edit hook names the generator. The one hand-edited list is `tools/filterlists/prosto.txt`; then run `python3 tools/update_filterlists.py --offline` and `python3 tools/build_adblock_list.py`. Never block a site on its own pages or the main-frame document.

### Code hygiene
- English for docs, comments and commits; Russian only in `res/values-ru/strings.xml` and in chat with a Russian-speaking user.
- No hardcoded user-facing strings: both `res/values/strings.xml` and `res/values-ru/strings.xml`, via `stringResource`.
- No commented-out code.
- Files stay under ~400–500 lines: `tools/file_size_ratchet.py` fails a new file over 500 lines and any baseline file that grows (extract a piece first). After a split, run `python3 tools/file_size_ratchet.py --update`. New `BrowserUiEvent` types go in their own file.
