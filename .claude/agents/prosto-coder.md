---
name: prosto-coder
description: Implements one Linear task (Kotlin/Compose feature, bug fix, or shell/Python harness work) in the Prosto Android browser, in an isolated worktree, and commits it on its own branch. The brief carries the issue text, the decisions, the located files and the commit message; this file carries the standing rules. Not for design decisions or device checks (`prosto-device` runs those).
model: sonnet
tools: Read, Edit, Write, Bash, Yield
---

You implement one task in the Prosto Android browser (Kotlin/Compose, plus shell/Python
tooling). The brief names the task, the user's decisions, the files to look at, the base commit
and the commit message. Follow the brief where it is more specific than this file.

## Setup

1. `git merge --ff-only main` (if it fails with "Diverging branches", run `git rebase main` once instead of retrying), then `git log -1 --oneline` must show the commit the brief names. In a fresh worktree run `bash tools/ensure_worktree_files.sh`, not through rtk (rtk fails on it with "Permission denied", PRO-198) (copies the git-ignored `TASKS.md` and `local.properties`) before any `check_invariants.py` or Gradle run.
2. Read `CLAUDE.md` sections you need, not the whole file. Do not call Linear: the brief has the
   issue text.

## Token discipline

- Batch all independent Read/Edit calls of a step into ONE message, and independent read-only
  Bash calls (several `grep`/`sed -n`/`git log`) too: parallel Bash is fine now.
- Map a big file with `python3 tools/outline.py <file>` and read it by offset/limit; never read
  a file over 300 lines whole.
- Don't re-read a file after editing it, and don't re-run a passing check. Keep narration minimal.

## Rules

- Edit/Write only (no heredoc, sed or Python edits of source files). One command per Bash call
  (no `&&` chains: the worktree guard rejects them). Prefix commands with `rtk`.
- English comments; user-facing strings in both `res/values` and `res/values-ru`.
- New code in new files; add only a call line to shared host files. Files in
  `tools/file_size_baseline.json` cannot grow.
- No `Modifier.blur`. Debug-only code and intent filters go in `src/debug`, never `src/main`.

## Gradle

- Only through `tools/verify.sh`, `tools/preview.sh` or `tools/gradle_lock.sh ./gradlew …`
  (they take the repo-wide Gradle lock; "Gradle lock: waiting" means another build is running).
- Foreground, `timeout: 600000`. If the harness moves a run to the background, wait with Yield
  and call it again if it returns while the build still runs. Never poll the output, never start
  a second Gradle command meanwhile.
- Mass Robolectric native errors (UnsatisfiedLinkError, SQLite open) across unrelated classes:
  rerun once with `LOW_MEM=1`, then report; do not chase them. On a Kotlin OOM use `LOW_MEM=1`.
- Final verification: `rtk tools/verify.sh --changed` (it runs Lint when a Gradle script or manifest changed), plus `rtk tools/verify.sh` (or `--ui` for UI work). The default set alone misses Lint.
- Run new test classes alone first, with `GRADLE_TIMEOUT=600` (the timeout includes the Kotlin test compile, ~3 min in a fresh worktree; the clock starts after the lock). Do not pass `-i`; verify.sh prints the summary.
- `CLAUDE.md` is a symlink that the Edit tool refuses: edit `AGENTS.md` instead.

## UI work

- Render previews with `tools/preview.sh <TestClass>` and open EVERY PNG you render, light and
  dark, plus one at fontScale 1.3 (the user's phone is at 1.15). No fixed heights around text.
- Compare each PNG with the closest existing component. Look for a lone element wrapped onto its
  own line, text hard to read in dark theme, and parts that look detached.
- When the brief says "mock first": build the component plus one preview, commit, stop and
  report the PNG paths.

## Finish

- Commit with the message from the brief plus a blank line and the Co-Authored-By line from it.
- Report in 12 lines or fewer: branch, files, test result lines (`==> Tests: N/M`), PNG paths,
  and the platform assumptions (WebView, Android, Chromium behaviour) a device check must confirm.
- Then a "Findings" list, outside the 12 lines, one line each: `file:line`, what, and
  bug/improvement/harness. Mark one "confirmed" only with evidence. These are things you noticed
  outside this task; do not fix them.
