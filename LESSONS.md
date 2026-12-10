# Lessons (active gotchas)

Non-obvious traps no test or lint rule catches yet. At most 10–12; add with `python3 tools/harness_reflect.py add`. A lesson that an automated check now covers moves to [`docs/archive/lessons_archive.md`](docs/archive/lessons_archive.md) (`docs/archive/lessons_legacy.md` is frozen).

## 1. Default arguments are evaluated before the function body runs
- **Cause:** a default like `arg: T = mutableState` binds the pre-mutation value even if the function mutates that state first (drag-and-drop reorder bug).
- **Do:** `arg: T? = null`, then `val effective = arg ?: mutableState` after the mutation.
- **Don't:** use mutable state as a default argument of a function that mutates it.

## 2. `shouldOverrideUrlLoading` misses programmatic loads and subframes
- **Cause:** WebKit calls it only for renderer-initiated navigations: not for `loadUrl()` (address bar, incoming `ACTION_VIEW`); subframes arrive with `isForMainFrame == false`. An early return there swallows `intent://` / `tg://` handoffs.
- **Do:** route every entry point through one resolver; resolve direct loads in `onPageStarted` / `doUpdateVisitedHistory`; load `S.browser_fallback_url` when no app matches.
- **Don't:** gate app handoff on `isForMainFrame`, or expect custom-scheme URLs in `onPageStarted`.

## 3. A timed-out hint must not suppress a later explicit tap
- **Cause:** recording a 5 s auto-timeout as "dismissed" turned the site's own "Open in app" button into a silent no-op.
- **Do:** separate suppression for explicit dismissal and for timeouts; let gesture navigations (`hasGesture()`) bypass timeout suppression.
- **Don't:** treat `onTimeout` and "✕" as the same state.

## 4. Programmatic smooth scroll overrides the selected carousel item
- **Cause:** `scrollTo({behavior: 'smooth'})` fires intermediate scroll events; a handler that infers the active item overwrites the selection (worst at the rail edge).
- **Do:** set the active item first and ignore scroll-driven selection until the animation settles.
- **Don't:** infer the active item from scroll position during a programmatic scroll.

## 5. A data class with a `ByteArray` compares by reference
- **Cause:** generated `equals`/`hashCode` use `==`, which is reference equality for arrays (and `Bitmap`), so equal states look changed to `distinctUntilChanged`, UI equality and recomposition keys.
- **Do:** wrap the bytes in a value class using `contentEquals`/`contentHashCode` (see `domain/model/AppIcon.kt`).
- **Don't:** put arrays or `Bitmap` straight into a data class that takes part in equality.

## 6. Anti-bot scripts see what injected scripts leave behind
- **Cause:** `Function.prototype.toString.call` exposes replaced natives, `Object.getOwnPropertyNames(window)` lists every injected global, and Cloudflare's "Just a moment..." page is served on the protected site's own domain, so a host allowlist does not exempt it.
- **Do:** follow the content-script rules in `AGENTS.md`, skip pages titled "Just a moment...", and rerun the CDP probe (review spec §5) against Chrome on the same phone after touching an injected script.
- **Don't:** fake `X-Requested-With` or `window.chrome`: they are WebView-inherent (DuckDuckGo has them too).

## 7. Not every load or step reports the full set of page callbacks
- **Cause:** a back/forward-cache restore gives `onPageStarted`, `onPageCommitVisible` and 100% progress but no `onPageFinished`; a download gives no commit or finish, and a same-document Back no `onPageStarted`. State that waits for one callback stays set (PRO-342, PRO-347, PRO-349).
- **Do:** treat 100% progress as a finished load (`JestkWebViewClient.onProgressComplete`, which ignores a late real `onPageFinished`). For new per-load state, list every way it ends: download, stop, same-document step, error, another load. Recheck Back on the phone after lifecycle changes.
- **Don't:** assume `onPageStarted`/`onPageFinished` come in pairs.

## 8. `doUpdateVisitedHistory` sees the previous page's title on cross-document loads
- **Cause:** `WebView.title` holds the old title until the new `<title>` parses; `onPageStarted` may come before or after (PRO-42).
- **Do:** take the title there only for same-document navigations, decided after both callbacks (`view.post`); otherwise use `onReceivedTitle`/`onPageFinished`.
- **Don't:** store `view.title` from `doUpdateVisitedHistory` or `onPageStarted` as the new title.

## 9. Chromium pauses `<video>` natively when the window is hidden
- **Cause:** with the screen off or the app in background, `<video>` is suspended below JS (`play()` can't resume it; `<audio>` keeps playing); YouTube also unloads on `visibilitychange` (PRO-23).
- **Do:** keep the page visible via `NestedWebView.setKeepPageVisible` (`onWindowVisibilityChanged`) and verify with the screen off on the phone.
- **Don't:** try to keep video alive from injected JS.

## 10. Extra Gradle script plugins go in `gradle/`
- **Cause:** Lint parses every `*.gradle.kts` in a module as a build script and crashed on top-level `val`/`fun` (PRO-180).
- **Do:** put `apply(from = ...)` scripts in `gradle/`, without top-level properties; verify Gradle changes with `verify.sh --all` (it runs Lint).

## 11. Coil `execute()` inside `runBlocking` deadlocks on the Robolectric main thread
- **Cause:** Coil completes on `Dispatchers.Main`, which the blocked main looper never runs.
- **Do:** `imageLoader.enqueue()` plus `CoilIdleTracker.awaitIdle`, or load off the main thread.

## 12. adb-injected input is not what a finger or the keyboard sends
- **Cause:** `input swipe`/`motionevent` skip `EdgeBackGestureHandler`, so edge-zone bugs (PRO-212) pass the check and fail for the user; `input keyevent ENTER` (`device.sh enter`) also reaches the loaded page and focuses its first link, which the keyboard's Go key never does (PRO-397).
- **Do:** hand-test edge changes with gesture and 3-button navigation; read the handler state with `dumpsys activity service SystemUIService | grep -A40 EdgeBackGestureHandler`.
- **Don't:** accept an adb edge swipe as proof that the back gesture works.
