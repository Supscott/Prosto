# Orchestrate: practice log
Compacted: never

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns), and `→` the rule it changed. Newest first. Prune
details that no longer help judge a rule (a since-fixed tool, a changed flag); shorten settled
entries whose numbers are in *Baselines* to one line. Design and slicing evidence lives in
`../architect/PRACTICE_LOG.md`. Keep under ~60 lines.

## Entries
- 2026-12-03 — PRO-300 (Sonnet 88k/7 turns), PRO-301 (Haiku 434k/20), PRO-303 (Sonnet high
  610k/24, one fix-up: the reviewer found no scroll when the previous pill is not laid out; reviewer
  189k). None returned, `verify.sh --all` 2078/2078. Device 5 checks 116k/18. Orchestrator Sonnet
  386k/21 at measurement. No rule changed.
- 2026-12-03 — PRO-294 (Sonnet 154k/12 turns) and PRO-299 (Haiku 344k/20) in parallel: no fix-ups,
  none returned, `verify.sh --all` 2065/2065. Device 7 checks 140k/22. Orchestrator Sonnet
  238k/10 turns at the report. No rule change.
- 2026-12-01 — PRO-295/296/297, Haiku coders in parallel: 134k/11, 103k/8, 229k/20 turns (one 1-line
  fix-up in 297: arguments shifted away before `gradle_lock`). Device agent 148k, orchestrator
  Sonnet ~290k/15 turns at the report. All merged; PRO-295 waits on a phone recheck (locked).
- 2026-12-01 — the architect now launches without asking and cannot open a second orchestrator → step 8
  takes newly startable tickets before the report. Not yet tried.
- 2026-12-01 — 7 tickets, no fix-ups, none returned: orchestrator Sonnet 501k/27 turns (at report
  time); PRO-291 95k/9; PRO-283 222k/19; PRO-287 251k/12 + review 103k (no bugs); PRO-286 126k/12;
  Haiku PRO-293 88k/7, PRO-282 154k/16, PRO-288 156k/16; device 7 checks 71k, 3 checks 103k. Two
  Haiku agents reported a base mismatch (pasted notes kept an older `Base commit:`) → step 3.
  Post-merge `verify.sh --changed` on main ran only core tests (PRO-297).
- 2026-11-30 (second run) — 8 tickets, none returned: PRO-267 Haiku 527k/25 turns; PRO-268 Haiku
  98k/9; PRO-266 179k/10; PRO-269 125k/10; PRO-272 295k/21; PRO-276 364k/15 + review 95k (fix-up:
  preview tests asserted nothing about the dock wiring); PRO-271 Haiku 122k/11; PRO-263 148k/10;
  device 158k (6 checks), 142k (7), 87k (2-check retry); orchestrator 655k/30. All first reports
  merged but one. For the architect: a device check that depends on a site's favicon must say which
  theme to load the page in (GitHub sends a white icon when loaded in dark).
- 2026-11-30 — 5 tickets, none returned: PRO-250 Sonnet 281k/18 turns (fix-up: white check ran only
  in `onSuccess`) + review 114k; PRO-260 155k/13; PRO-246 105k/8; PRO-253 Haiku 143k/13; PRO-261
  755k/24 at effort high (user's request; fix-up for 2 weak tests, a second agent 74k for a Lint
  error `--changed` missed, PRO-268) + review 205k at effort high; device 213k (8 checks), 43k
  (blocked: animator scale 0.5, ticket required 1), 103k (5 checks); orchestrator 850k/37.
  A check that opens an external link reached the user's own install (PRO-267). Linear's free issue
  limit stopped issue filing → the file tracker (step 7). For the architect: preconditions on user phone settings and exact UI
  labels ("New tab" vs "New Tab") need to be read from the phone or code.
- 2026-11-28 — 4 tickets, none returned: PRO-240 Sonnet 189k/15 turns; PRO-244 Sonnet 526k/21 (1 fix-up:
  review found per-draw allocations, user asked for a round icon); PRO-242 Haiku 104k/11; PRO-245
  Sonnet 284k/15; reviewer 62k; orchestrator 503k/22. A mock the user judges gates its wiring ticket:
  ask with the PNGs opened, and put new wishes into the wiring brief. Phone absent at the end.
- 2026-11-27 — The user: file tasks in *Todo*, not *Backlog* → steps 7 and 8 (also `AGENTS.md`
  and the architect's state table).
- 2026-11-27 — First Sonnet orchestrator: 6 tickets, 29 turns/751k, none returned. PRO-226
  593k/24 turns + reviewer 149k (fix-up: a pending request that could fire late), PRO-235 242k/13,
  PRO-236 594k/18, PRO-237 894k/21, PRO-233 Haiku 257k/12 (fix-up: the trim dropped a rule only
  the prompt had → diff prompt trims rule by rule). PRO-235..237 (test-only) merged without the
  reviewer: `@Test`/assert line counts checked instead. An orchestrator `cd` into a worktree moved
  the session there → step 4 `git -C`. Phone locked at device time: checks left for the user.
- 2026-11-27 — Split: design, triage and user questions moved to the `architect` skill; the
  orchestrator runs on Sonnet (medium) and returns unclear tickets with `needs-spec`. First
  Sonnet sessions set the new orchestrator baseline.
- 2026-11-27 — 5 issues, Opus orchestrator 56 turns/1048k. Sonnet dock fix 22 turns/435k. Device
  run of 8 checks: 87 turns/800k, mostly deriving dock geometry by hand (PRO-229); 5 fps checks
  49 turns/179k. Haiku harness 153–238k. The user watches motion and animation themselves → step 5
  "user check". PRO-218 passed its tests but captured no animation on the phone → a phone-driving
  harness tool needs one real run before Done.
- 2026-11-27 — 7 issues, orchestrator 110 turns/2600k (two user feedback rounds on the phone).
  Frame-rate runs read gfxinfo's total (double-counts WebView frames), one ran in battery saver
  → `device.sh fps`, wake warns. Injected touches never reproduce edge-gesture delays; the user's
  hand test + a 2-line timing log settled PRO-212 in 4 calls → hand test for edge gestures.
- 2026-11-26 — `prosto-reviewer` on a 1177-line branch (PRO-172): 8 turns/115k, 2 real bugs →
  review every Kotlin branch over ~100 lines. Device runs: 13 checks 1237k, 6 checks 114k → under
  ~8 checks per run. A device check found what no unit test could (getUserMedia needed
  MODIFY_AUDIO_SETTINGS, PRO-186).
- 2026-11-25 — A coder that ran only the default verify set let a lint crash through (PRO-180) →
  coders finish with `verify.sh --changed`. A Sonnet agent with 3 unrelated test issues
  (1082k/62 turns) hung a Gradle worker (PRO-164).
- 2026-11-23 — First `prosto-reviewer` run: 4 of 5 findings fixed, 1 rejected (`isTrusted` would
  drop names on `a.click()`) → keep the review step, confirm each finding.
- 2026-11-22 — PRO-93 hung its test JVM twice (TestScope used as the engine scope) and held the
  Gradle lock ~26 min → one shared test run after merging.
- 2026-11-20 — Orchestrator 189 turns/4950k; half its Bash calls were device commands →
  `prosto-device` runs the checks. Two builds at once on the 8 GB machine: a 34 min preview run
  and a Kotlin OOM → `tools/gradle_lock.sh`; at most 2 Gradle agents.
- 2026-11-19 — Device checks found 3 bugs that 1572 green tests missed → no UI ticket Done before
  the phone check. A concurrent Gradle run caused 188 failures → foreground Gradle, LOW_MEM=1
  rerun instead of chasing.

## 2026-12-03: landing tickets join the pipeline
The user's decision: the architect and the orchestrator take `app` and `landing`; `content` stays the user's. A landing ticket is Done at its merge into the landing's local `main` (the user deploys 1–2 times a week without agents, so Done-at-deploy would leave them moving tickets by hand). One orchestrator, not a second skill: dispatch, review, tracker and linked app+site tickets stay in one run; the landing specifics are in `LANDING.md`, read only for landing tickets. New: agent `landing-coder`, `tools/landing_worktree.sh` (the Agent tool's worktree isolation covers this repo only; `npm ci`, because a symlinked `node_modules` breaks the Next build), `tools/landing_check.sh` (typecheck, tests, build, smoke on a free port, plus the ticket's `$URL` site checks; one real run on PRO-306: all ok and the 302 seen, and a type error reported as FAILED). `launch_orchestrator.sh` adds the landing repo and the tracker with `--add-dir`.

## 2026-12-03: needs-spec returns go to the architect's session directly
The user relayed PRO-309 by hand between the two sessions. Local Claude sessions can message each other (`ListAgents`, `SendMessage`); a hook cannot (it runs inside its own session). Now `launch_orchestrator.sh --architect <name>` passes the architect's session, step 6 messages each return to it, the architect answers when the ticket is Ready again, and step 8 waits up to 30 minutes for open answers before the report. Caveat: a session in a different permission mode holds cross-session messages for its user's approval.

## 2026-12-03: the user's turn and the live site
`tracker.py my-turn` lists what waits for the user with each issue's `Needs you:` line; the orchestrator writes that line on every *In Review*, records motion checks with `prosto-device record` for the user to watch, and sends one `PushNotification` when anything waits. `tracker.py new`/`set` commit only their own issues (an orchestrator's `set` had committed the architect's uncommitted tool changes). `/push-release` runs `landing_check.sh --prod`: smoke from `origin/main` (the working tree's smoke.mjs already tested the user's undeployed theme toggle and failed on the live site) plus the site checks of landing tickets closed since the last tag; a site check must exit non-zero on a wrong answer (a `grep` of the status line passed a 404).

## 2026-12-03: PRO-308/309/311/310/307 run (Sonnet, ~820k+ at 38 turns before the last ticket's wrap-up)
Agents: 308 129k/12 turns, no fix-up; 309 265k/22, returned once (the design's suspending `@Transaction` broke 18 tests; the architect accepted the coder's batch `@Update`); 311 870k/38, two fix-ups (a What-to-build line left out because the design said "no other behaviour change"; then a folder case and a test that could not fail, both found by the reviewer, 153k); 310 157k/16 (haiku), one fix-up (executable bit); 307 114k/9. For the architect: a design not tried against the test setup, and an acceptance list weaker than What to build, caused the return and the first fix-up. Another session edited and committed harness files in `main` during the run: merges waited for a clean file instead of stashing, and a device brief naming an exact commit came back BLOCKED once HEAD moved (name the commit and say harness-only commits on top are fine).
