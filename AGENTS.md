# Prosto Browser: agent rules

## Before a non-trivial task
1. Read [`LESSONS.md`](LESSONS.md) (active gotchas).
2. Run `rtk tools/verify.sh` for a green baseline.
3. Open work lives only in the file tracker `../tracker` (next to this repo). Linear is a read-only archive: never write there.

## Working with the user
- **Bug reports**: if the description is symptomatic ("sometimes X breaks"), ask for the exact repro steps before guessing across several paths.
- **UI tweaks**: find the current value first and offer concrete options ("spacing is 8.dp; 4.dp or 6.dp?").

## Commands
- Prefix commands with `rtk` where its filtering helps (git, test runs). Parallel Bash calls are fine. Never add a PreToolUse hook that rewrites Bash input: a rewrite voids auto mode's review of every call in that response (the cause of the old "no verdict" denials); block with a message instead. Parallel calls share one shell: after a `cd` elsewhere in one call, a later call that starts with a `cd` back to the original folder got a "no verdict" too (its review had dropped that `cd`). Do not change the shell's folder: use absolute paths or `git -C`.
- **Verification** (each run ends with `==> Tests: N/M passed` plus one `FAIL Class.test: message` line per failure; no need to open XML reports):
  - `rtk tools/verify.sh`: invariants + core tests (~20 s). `--ui`: UI previews and dock tests (added to the changed classes with `--changed`). `--all`: all unit tests, then Lint.
  - `rtk tools/verify.sh --changed`: invariants + test classes changed on the branch, the tests related to changed files, and Lint when a Kotlin file under `app/src` (main or test), a manifest, `res/`, Gradle file or lint config changed. A new test class runs only with `--changed` or `--all`. `--dry-run` prints the selection. `--base <rev>` compares with that revision instead of the merge base with main; after a fast-forward merge on main, run `rtk tools/verify.sh --changed --base ORIG_HEAD`.
  - Linkage errors (`NoSuchMethodError`, `NoClassDefFoundError` for an app class) mean stale test classes; `verify.sh` cleans and reruns once by itself. On its first real rerun, note it in PRO-81.
- **Previews**: `rtk tools/preview.sh <TestName> [<TestName> ...]` renders Compose previews to PNG (Robolectric, no device) in one Gradle run, quiet on a pass, then prints the `==> Tests: N/M passed` line and the PNG list (a failure adds the Gradle tail and exits non-zero); names go as separate arguments or split on `|` (`'A|B$'`); a trailing `$` drops the closing wildcard for that name. `tools/preview.sh --dry-run ...` prints the filters only. In a preview test use `renderComposePreview` for static content and `composeRule.capturePreview("name.png")` after an interaction (both in `app/src/test/java/com/jestk/browser/testing/`).
- **Unit tests**: `rtk tools/gradle_lock.sh ./gradlew testDebugUnitTest`; never bare `./gradlew test` (`testReleaseUnitTest` fails). In coroutine tests `advanceUntilIdle()` skips `backgroundScope` work; use `runCurrent()`. Robolectric SDK is 35; the invariants reject other pins ≥ 33. On a mass `UnsatisfiedLinkError` (PRO-112), save the first exception from the XML before rerunning.
- **Invariants**: `python3 tools/check_invariants.py` must pass (it includes unused imports, `tools/unused_imports.py`). Hooks run it after every Edit/Write under `app/` and `tools/`, and refuse edits to generated files, naming the generator.
- **Device**: checks go to the `prosto-device` agent; to drive the phone yourself, use the `device-check` skill. `tools/device.sh hold` keeps the unlocked phone usable with its display off; `release` ends it. Never touch `com.jestk.browser` (the user's own install). After changes to WebView attachment, tab switching, intents or the Activity, a `tools/smoke.sh` run is required.
- **Tracker**: one file per issue, `../tracker/issues/PRO-N.md`; read it and edit its text directly. `python3 ../tracker/tools/tracker.py` (run from the main checkout, `--help` for the syntax) does the rest: `list` (filters, `--search` for all the words in any order, `--parent` for an issue's children with the closed ones, `--startable`), `new` (the only way to get a number), `set` (status, fields, labels and a `## Log` entry, several issues in one call), `sync` (numbers the user's inbox notes, checks, commits). Run `sync` after direct edits and fix each `PROBLEM` line you caused. Never rename an issue file or change its `id`. Never delete a `*.sync-conflict-*` copy without the user. **Only the main session writes to the tracker; subagents never do.**
- **Large files**: map with `python3 tools/outline.py <file>` and read by offset/limit. Check a move-only refactoring with `python3 tools/move_check.py <base> [<head>] [--sub OLD=NEW]`. Delegate the moving to the `refactor-mover` agent.

## Parallel agents and worktrees
- Gradle builds take a repo-wide lock (`tools/gradle_lock.sh`; `verify.sh`, `preview.sh`, `device.sh install` use it), so a second build waits. On a Kotlin `OutOfMemoryError` rerun with `LOW_MEM=1`.
- Delegate coding to `prosto-coder` (Sonnet; `model: "haiku"` for shell/Python harness work), device checks to `prosto-device`, first-pass review to `prosto-reviewer`, site work to `landing-coder` (in a `tools/landing_worktree.sh` worktree, checked with `tools/landing_check.sh`). Other delegated agents: edit with Write/Edit only, one command per Bash call (the worktree guard rejects compound commands), and list the platform assumptions their design relies on: those become the first device checks.
- A fresh worktree lacks `local.properties`: run `bash tools/ensure_worktree_files.sh` (not through rtk, PRO-198) before a bare Gradle run or `check_invariants.py`.
- `tools/worktrees.sh list` shows worktrees and merge state. After the last merge of a session, when no agent is running, run `tools/worktrees.sh prune-merged --yes`.

## After the work
- **Retrospective** after non-trivial work and at the end of every session: what slowed you down, whether the bug class can be prevented mechanically (invariant, test, seam), what in the harness would help. Record gotchas with `python3 tools/harness_reflect.py add` (10–12 active lessons). Fix small harness issues at once (in a long session, hand them to one Haiku `prosto-coder`).
- **Tracker** for everything else you found (bugs, ideas, harness gaps outside the task). A subagent lists it under "Findings" in its report, and the main session files it: search for a duplicate (`tracker.py list --search <text>`), then `tracker.py new --project app|landing --type Bug|Improvement|Feature --labels agent[,harness] --title … --body -` (`harness` for scripts, invariants, docs, agent prompts; `landing` for the site; `content` is the user's and gets no `agent`). Labels are a fixed list (`../tracker/AGENTS.md`); the type goes in `--type`, never in a label. Status Todo (the default), not Backlog: the architect takes it from Todo and specifies it into Ready. Add `verif` only to a `Bug` confirmed with evidence in the issue.

## Orchestration and token economy
Two skills, two sessions, the tracker in between; both take `app` and `landing` issues (a landing ticket is *Done* when merged into the landing repo's local `main`; the user deploys the site by hand), never `content`. [`/architect`](.agent/skills/architect/SKILL.md) takes the *Todo* issues (the user decided to build them), decides the technical questions itself, leaves those only the user can answer in the issue (label `user`), and writes a spec (`../tracker/specs/`) plus tickets with *Agent notes* into *Ready*; `tools/launch_orchestrator.sh`, run without asking, then opens a fresh [`/orchestrate`](.agent/skills/orchestrate/SKILL.md) session (each skill's model and effort live only in its frontmatter) that dispatches, reviews, merges and verifies, and returns unclear tickets with `needs-spec`, messaging each one to the architect's session (`SendMessage`; the launch passes its name), which decides, moves it back to *Ready* and answers, so the user does not relay between them. A run of only 1–2 *Ready* tickets with no device checks gets no orchestrator: the architect dispatches and merges it. Each skill keeps its evidence in its own `PRACTICE_LOG.md`. Cost ≈ turns × context size (`python3 tools/agent_cost.py <transcript.jsonl>`). Core rules:
- Paste into every coding brief: *"Batch all independent Read/Edit and read-only Bash calls of a step into ONE message. Map a big file with `python3 tools/outline.py` and read it by offset/limit; never read a >300-line file whole. Don't re-read a file after editing it, and don't re-run a passing check. Keep narration minimal."*
- The architect pre-locates files, entry points and APIs to reuse in the ticket's *Agent notes*; the brief names the ticket file and the agent reads only that one (pasting it would pay for the text twice).
- A fresh agent beats continuing a finished one (continuing carries its whole history); continue only for a short fix-up.
- Haiku for shell/Python harness work, Sonnet for Kotlin/Compose; the architect keeps design, the orchestrator review and merging.
- Group small tasks touching the same files into one ticket; run independent ones in parallel worktrees, at most two Gradle users. New code goes in its own file, with only a call line in shared host files.
- Design questions are settled by the architect before any ticket reaches *Ready*: it never stops to ask, it writes the question with three options into the issue. Outside the two skills, do few-line fixes yourself. Merge with `git -C <worktree> rebase main` and `git merge --ff-only`, then rerun `rtk tools/verify.sh --changed --base ORIG_HEAD`. Ask agents for reports of ≤ 15 lines.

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
- Injected scripts leave no trace: no `window.*` names (even non-enumerable), no replaced natives (`Function.prototype.toString.call` exposes them). Patch a native only while needed (see the fullscreen orientation bridge in `assets/scripts/content_bootstrap.js`). Theme goes through `UiModeManager.setApplicationNightMode`, never a `matchMedia` polyfill. Verify with the CDP probe in `docs/specs/2026-11-codebase-review.md` §5.
- Ad-block assets (`adblock_domains.txt`, `adblock_popup_hosts.txt`, `assets/filters/**`, `assets/adblock/resources.json`) are generated: run `tools/update_filterlists.py` / `tools/build_adblock_resources.py`. The one hand-edited list is `tools/filterlists/prosto.txt`; then run `tools/update_filterlists.py --offline`. Never block a site on its own pages or the main-frame document.

### Code hygiene
- English for docs, comments and commits; Russian only in `res/values-ru/strings.xml` and in chat with a Russian-speaking user.
- No hardcoded user-facing strings: both `res/values/strings.xml` and `res/values-ru/strings.xml`, via `stringResource`.
- No commented-out code.
- Files stay under ~400–500 lines: `tools/file_size_ratchet.py` fails a new file over 500 lines and any baseline file that grows (extract a piece first). After a split, run `python3 tools/file_size_ratchet.py --update`. New `BrowserUiEvent` types go in their own file.
