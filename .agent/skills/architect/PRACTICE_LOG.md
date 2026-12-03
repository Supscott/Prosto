# Architect: practice log
Compacted: never

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns, fix-ups, `needs-spec` returns), and `→` the rule it
changed. Newest first. Prune entries whose rule is settled or replaced. Keep under ~60 lines.

## Entries
- 2026-12-03 (second run) — 7 Todo, all closed or Ready in one session, ~61 turns/941k: 6 fast-lane fixes
  done by the architect (PRO-312..316, 318) plus one new finding (PRO-319), 1 ticket Ready (PRO-317).
  PRO-314 ("13 opens made 11 tabs", seen once) reproduced in 1 run with logcat: Motorola's
  PhishingDetectionActivity drops VIEW intents sent while it is open; the app got all it was given →
  harness fix, not an app ticket → step 2 rule. PRO-317's guessed "focus highlight" was in fact
  `ModalBottomSheet(modifier = Modifier.border)` (Material3 applies `modifier` outside `draggableAnchors`),
  found by reading the M3 source. PRO-312's premise proved by running the new test on the old DAO.
- 2026-12-03 — PRO-294/299, 21 turns/290k. PRO-299's open cause settled by one `ffprobe` on the kept
  mp4s (one frame at pts 0.0), no phone run. A check hiding ffmpeg with `PATH=/usr/bin:/bin` would have
  hidden adb too; `which adb` caught it → confirms the 2026-12-01 rule (read what a check touches).
- 2026-12-01 — three ticket checks could not pass as written: PRO-295 `record 300 -- back` on a still
  home screen (0 frames), PRO-296 expected PNGs from a test class that captures none, PRO-297 expected
  test classes from a harness-only commit → run or read what a check observes before writing it.
- 2026-12-01 (second run): the first fully automatic session: 8 Todo, 22 turns/357k. 3 harness tickets
  Ready (PRO-298 merged into PRO-295, same files), 1 question in PRO-294, 3 skipped because they must
  wait (PRO-281 due 2027-01-11, PRO-290 the release on 2026-12-04, PRO-292 a public PR after it). Step 1
  said "take every Todo" → added the rule to skip issues that must wait. PRO-295's "suspected race" was
  traced to its real cause by reading `device_record.py` (frame times follow the wall clock).
- 2026-12-01: the user wants the architect fully automatic: no questions in the session, no approval of the
  list, breakdown or launch → questions go into the issue with three options and a free answer (label
  `user`); the launch is immediate; everything is committed first (the user: a file left uncommitted would
  stop the orchestrator), their changes as `wip:`. Not yet tried in a real session.
- 2026-12-01: PRO-291/283/287/286/282/288/293 (810k, 17 turns, measured before handoff; 10 Todo + 2 inbox
  notes → 7 Ready, 1 duplicate, 1 canceled, 3 left in Todo). PRO-284's main claim was false: `device.sh`
  reaches only the debug app's WebView socket (one read-only adb call showed it). PRO-285 got a throwaway
  Robolectric probe for exact dp, then the user canceled it: no phone to reproduce it on → step 1 rule on
  unproven findings. `sync` did not say why it left fresh inbox notes, so it ran 3 extra times → its message
  now gives the reason. zsh does not split `$VAR` into words, so a command kept in a variable failed 10
  times with nothing changed: use a shell function. The user rejected "user check" for PRO-287's still
  look: the agent checks still screens, the user checks motion → step 6 device-check rule; PRO-291 and
  PRO-293 changed the same way.
- 2026-11-30: results of PRO-267/268/266/269/272/276/271/263: all Done, none returned, one fix-up (PRO-276:
  its tests did not check the dock wiring). PRO-267 (5 issues in one Haiku ticket) cost 527k/25 turns; the
  other two Haiku tickets cost 98k and 122k. PRO-276's check did not name the theme to load GitHub in, and
  PRO-267 listed the commands to block and missed five (PRO-284) → two step 6 rules.
- 2026-11-30: Linear's free issue limit stopped issue filing → the file tracker `../tracker`: status in
  the properties, comments in `## Log`, ids from `tracker.py new`. The Linear-formatting rule is gone.
  First real session (16 Todo → 8 Ready, 6 duplicates, 2 canceled; 29 turns/1147k measured before the
  handoff, most of it reading code and PNGs): tracker commands ran in 4 steps before the edge-case tests
  and 2 after the breakdown. Tests on a copy (`TRACKER_DIR`) found 6 gaps, all fixed with tests: silent `sync`,
  no `list --parent`, a section after `## Log`, `related:` without `[]`, phrase-only search, inbox notes
  without all properties. Not fixed: `new` has no `--due`. `cd ../tracker` in a parallel call cost two
  refused calls → `AGENTS.md` Commands.
- 2026-11-30: agents had no effort of their own and the orchestrator runs at medium. In the 10 tickets of
  2026-11-27/28, 3 needed fix-ups; 2 were subtle and found in review (PRO-226 late request, PRO-244 per-draw
  allocations). The user asked for effort by difficulty → step 4 *Effort*, the ticket template field,
  orchestrate step 2, and `effort: high` for `prosto-reviewer`. First ticket at high: PRO-261, 755k/24 turns,
  still a fix-up (2 weak tests) and a Lint fix by a second agent; its review at high cost 205k (PRO-250's
  review: 114k, effort not logged). Different tickets, so this does not compare the levels: keep logging
  cost and fix-ups per effort.
- 2026-11-30: results of PRO-250/261/260/246/253: none returned, fix-ups on PRO-250 and PRO-261. PRO-250's
  notes put the white-icon check only in `onSuccess`, which missed the theme being turned on after the icon
  had loaded. Three device checks were wrong: animator scale 1 (the phone has 0.5; run blocked), "New tab"
  (the label is "New Tab"), and an external link that reached the user's own install (PRO-267) → step 6
  device-check rule.
- 2026-11-30: PRO-250/261/260/246/253 (804k, 22 turns, measured before handoff; 12 issues became 5 tickets).
  PRO-265 showed only in the release install. Its media code matched v0.15.0 and the setting it needs is off
  by default, so the debug retry may have had it off. The release app was in the foreground, so the debug
  app was not opened → step 2 release-install rule. Pixel values from an old screenshot showed that PRO-250's
  icon had loaded, without a new device run. The transcript path in both skills named the old project
  folder → fixed.
- 2026-11-27 — PRO-226/228/229/227/232/233 (951k, 46 turns): PRO-233 fell out of the breakdown
  and was caught only at hand-off → check the breakdown against the taken issues.
  Counting duplicate test code (33 files) turned a vague user answer into a decision.
- 2026-11-27 — One Sonnet agent with two unrelated tasks: 62 turns/902k, about two agents' cost
  → never bundle unrelated issues (step 4).
- 2026-11-27 — PRO-181: one agent continued mock → wiring → 2 fix-ups, 121 turns/2895k; fresh
  agents for later rounds 437–829k → mock and wiring are separate tickets.
- 2026-11-26 — PRO-194/197/192 (data events + UI, 31 files, one agent): 105 turns/2099k, 196 Edits;
  comparable single features 356–814k → split over ~25 files even after a mock. Two items of
  PRO-177 were already on main; the agent found out only after reading the code → `git log -S`
  before writing a ticket.
- 2026-11-19 — PRO-75 incognito (35 files, one agent): 79 turns/2008k; the design assumed
  `ProfileStore.deleteProfile` worked on a loaded profile, which it refuses → check platform API
  contracts before deciding; split over ~25 files.

## 2026-12-03: a question for the user swaps `agent` for `user`
The user's rule: an issue that waits for their answer keeps only `user`, so the two labels never mean "agent can work on it" and "blocked on me" at once. Steps 1, 3 and 8 swap the labels; `tracker.py sync` now reports an issue that carries both.

## 2026-12-03: run PRO-300..307
Six Todo: PRO-300, PRO-301 (+ PRO-302 merged as Duplicate) and PRO-307 to Ready; PRO-303 and PRO-304 wait with `user`. Near miss: the first PRO-304 question said "nothing named Jev in the code"; a grep found `tools/test_with_jev.py` and PRO-24. A negative claim in a question gets a grep first, like any premise (step 1).

## 2026-12-03: launch threshold
The user's rule: more than 3 Ready tickets launch at once, without waiting for answers to `user` questions. With 3 or fewer and a question open, the run waits for the answer so it is not too small to be worth a session (step 7.4).

## 2026-12-03: run PRO-306, 308..311 (a landing issue on request)
Four app Todo to Ready (PRO-308 P1 first), no `user` questions. The user asked to take landing PRO-306 too; the orchestrator refuses non-app tickets, so the architect made the 10-line `next.config.ts` redirect itself on a landing worktree branch (the landing main checkout held the user's uncommitted winter work), checked it with a local build and curl, and left the push to the user. A symlinked `node_modules` broke the Turbopack build in the worktree; `npm ci` fixed it. Rule added to the tracker contract. Cost: 45 turns, ~758k units.

## 2026-12-03: landing is agent work; labels are a fixed list
The user's decision: `app` and `landing` go through both skills, `content` is the user's. The 2026-12-03 rule "do a user-named landing issue yourself" is replaced by `landing-coder` tickets with site checks against a local build. Labels: `agent`, `user`, `verif` (only on a Bug), `harness`, `needs-spec`, plus `marketing`/`video` for content; the type stays in the `type` field, not in labels (one validated value). `tracker.py sync` now reports an unknown label, `verif` on an open non-Bug, agent labels on `content`, and a Ready `landing` ticket without Agent notes. New pairing rule: an app change to README claims or a link to a new site page gets a `landing` ticket.

## 2026-12-03: PRO-309 returned; orchestrator effort
- PRO-309: the spec's `@Transaction` on two suspending DAO default methods failed 18 tests ("Cannot access database on a different coroutine context inherited from a suspending transaction": with `InstantTaskExecutorRule` the observed Flow re-queries inside the transaction). The coder's batch `@Update(entity = …)` over a partial-row class is one transaction in Room's generated code (list `@Update` = `beginTransaction` + `handleMultiple`) and was accepted. For an atomic batch write in Room, prefer a list `@Update`/`@Insert` to a suspending `@Transaction` method; read the generated `*_Impl` to confirm.
- Also: while writing the return, the notes first claimed `TabDao.updatePosition` had other callers; a grep showed the hits were other DAOs. A caller claim gets a grep scoped to the class.
- The user's rule: the orchestrator runs at high effort (`launch_orchestrator.sh` default, the skill's frontmatter, step 7.4).

## 2026-12-03: fewer returns, fast lane, one source for settings
The user agreed to: *Fixed*/*Proposed* design in the notes (an agent may leave the proposed way and say why; the orchestrator accepts it when the acceptance holds); a Haiku probe for an untested premise (PRO-309); a fast lane for ~10-line changes with no device checks (Haiku coder, the architect merges, no orchestrator); no base-commit refresh (the orchestrator's staleness check covers it); model and effort only in each skill's frontmatter (`launch_orchestrator.sh` reads them); log compaction every 3 days.

## 2026-12-03: small runs without an orchestrator
The user's decision: 1–2 *Ready* tickets with no device checks do not get an orchestrator. Measured in dollars from the transcripts (Opus 5.5 is 2x Sonnet 5.5 per token): orchestrator runs of 13–27 turns cost $0.63–0.83; a late architect turn costs $0.05–0.08. So the lane saves only while the architect needs under ~10 extra turns (expected saving $0.2–0.4 per run, not yet measured) → step 4 *Small run*: lean, one fix-up, then the orchestrator. Check the real turn count after the first such run.

## 2026-12-03: tokens that buy no quality
The user's goal: not saving as such, but quality work without wasted tokens. Measured on 4 architect and 5 orchestrator sessions: in one architect run (d141f9eb, $3.92) $2.42 went on writing fast-lane fixes itself, with phone debugging → step 4: fast lane ends at debugging or the phone (cheaper in total: not proven, measure). Ticket texts were generated a second time into briefs → the brief names the ticket file. 43 skills and the artifact tools loaded in every session, with 0 artifact calls in 89 transcripts → hidden in `.claude/settings.local.json` (`syncClaudeAiSkills`, `skillOverrides`, `enableArtifact`); headless start 33.2k → 27.6k from skills alone. `agent_cost.py` counted 5.5 cache reads twice and 1h writes low → fixed (PRO-321). Kept as they buy quality: reviewer, device checks, code exploration, premise probes. Rejected: a batching rule (89% of architect turns had one call, but commands were already chained).
