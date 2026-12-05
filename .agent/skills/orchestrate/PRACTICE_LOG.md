# Orchestrate: practice log
Compacted: 2026-12-03

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns), and `→` the rule it changed. Newest first. Prune
details that no longer help judge a rule (a since-fixed tool, a changed flag); shorten settled
entries whose numbers are in *Baselines* to one line. Design and slicing evidence lives in
`../architect/PRACTICE_LOG.md`. Keep under ~60 lines.

## Entries
- 2026-12-05 — PRO-378/391/382/385/388/392/394/399 (Sonnet orchestrator 2137k/95 at measurement, all agents
  ~8.9M): coders 834k with a fix-up (378), 619k with a fix-up (391), 280k (382), 160k (385), 564k with a
  fix-up (388), 1959k/105 + 470k fix-up (392), 845k Haiku (394), 140k probe + 348k (399), 414k flaky-test
  fix. Reviews 139–314k: all four (378, 388, 391, 392) found real bugs. One planned return (399 probe,
  analysis 352k), re-specified and merged in the same run. Device runs 99–375k. 392 was too big: a coder
  that measures on the phone and then builds. It was told to stay off the phone until "phone free", stopped
  and was resumed cleanly (→ step 5). `--all` took 44 min on battery with the Mac sleeping (→ step 4.6).
  Wrong device-check premises (architect's evidence): a Stop control that no UI offers; Back resets to Home
  only for the only tab; neverssl.com answers over https now (httpforever.com refuses it). One `cd` into an
  agent worktree moved the session there for the rest of the run: the step 4 rule is right.
  After the phone came back: 392 PASS; 399 option A missed 0.15 into DeepL, option B (69k coder, 2 device
  runs) gained nothing, was returned and reverted by the architect (spec error: the limit allowed no dropped
  frame; the architect changed its own skill). A `--all` started on a returned ticket's merge was wasted.
- 2026-12-04 (evening) — PRO-365/370/361/363/356/372/373/344 (3 added mid-run): coders 387k Haiku (365),
  136k (370), 474k (361), 186k (363), 410k (356), 197k (372), 484k (373), 83k (344 fix); reviews 175–249k, no
  blocking finding; no fix-up; one planned return (344 probe: logging 174k, phone 213k, a fresh agent read the
  saved logs in 116k/5 turns, specified, fixed and merged in the same run → step 5, probe tickets). Device
  runs 247k, 252k, 97k, 213k. Orchestrator 1031k/62. `verify.sh --all` 2228/2228. Waste: an fps baseline taken
  during the hold was unusable, and release then locked the phone (→ step 5, fps comparisons); PRO-372's
  written trigger never raised its card (a scheme-less address loads over HTTPS), one extra run.
- 2026-12-04 — PRO-339/342/343/345/347/349/355 (the last three added mid-run by the architect's
  messages): coders 145k (339), 277k (343), 195k Haiku (345), 565k (347), 290k + 358k redo (349, one
  `needs-spec`), 617k/22 with a fix-up (342), 385k/33 Haiku with a fix-up (355: its test reimplemented the
  matcher it tested). Reviews 132–203k: 349 caught the Home regression, 342 two stale-state bugs, 343 none.
  Device 228k/41 for 6 checks; orchestrator 1200k/69 at measurement. `verify.sh --all` 2185/2185. A usage
  limit hit mid-run: two coders stopped with TaskStop resumed later by SendMessage from their uncommitted
  worktrees, nothing redone. `hold` refused without a charger and `wake` was enough for the run.
- 2026-12-04 — the phone locked several times a session and the user cannot leave the OLED lit →
  `device.sh hold`/`release` (scrcpy, display off; verified on the Edge 60 fusion: ui, shot, tap,
  record), steps 1, 5 and 8 hold and queue checks instead of stopping. `wake` narrowed stay-on before
  raising the timeout and put an idle phone to sleep: order fixed. Runs stay under ~8 checks.
- 2026-12-04 — PRO-334/337/338 (all Sonnet): coders 2×111k (334, one `needs-spec` round), 206k (337),
  1296k/43 turns (338, 30 files) + 350k device fix-up; review 307k (2 of 3 findings real); device
  83–476k per run; orchestrator 865k/52 turns at measurement. `verify.sh --all` 2144/2144. Two device
  runs BLOCKED (24k each) on a phone that locked during coding → step 5: `wake` before each launch.
  A device agent's guessed cause (leftover debug list) was refuted by reading `refresh()`, and two
  coder findings (Manrope glyphs, size ratchet) were wrong: check a finding before filing it.
- 2026-12-03 — PRO-317 alone: Sonnet 324k/18 turns, no fix-up, review 112k (no bug in the design),
  `verify.sh --all` 2100/2100, orchestrator Sonnet 278k/17 at measurement. Device run BLOCKED on a
  lock screen (26k), as on 11-27 and 12-01 → step 1 announces the unlocked phone. The rerun passed
  5/5 but the agent totalled 390k/47 turns, 66 Reads: the brief asked it to show the border moving
  in clip frames → step 5.
- 2026-12-03 — PRO-307..311: coders 114–265k, PRO-311 870k/38 turns with two fix-ups (a What-to-build
  line dropped under "no other behaviour change"; a test that could not fail); PRO-309 returned once
  (suspending `@Transaction` broke 18 tests). Orchestrator ~820k+/38. A device brief naming an exact
  commit was BLOCKED after another session's harness commit → step 5; that session's edits → step 4.4.
- 2026-12-03 — landing tickets joined (user's decision; `content` stays the user's): one orchestrator,
  specifics in `LANDING.md`. `needs-spec` returns go to the architect's session (`SendMessage`; a
  different permission mode holds them for approval). *In Review* carries `Needs you:`;
  `/push-release` runs `landing_check.sh --prod` against `origin/main`.
- 2026-12-03 — PRO-294/299 and PRO-300/301/303: coders 88–610k, one fix-up (reviewer found a missing
  scroll), device 116–140k, orchestrator 238–386k.
- 2026-12-01 — 10 tickets in two runs: coders 88–283k, orchestrator 290–501k. Pasted notes kept an
  older `Base commit:` → step 3. Post-merge `--changed` on main ran only core tests → `--base`.
- 2026-11-30 — 13 tickets: orchestrator 655–850k; fix-ups from weak tests and a Lint error `--changed`
  missed. A device check opening an external link reached the user's own install (PRO-267). For the
  architect: read phone preconditions, UI labels and favicon theme (GitHub's differs) from the source.
- 2026-11-28 — a mock the user judges gates its wiring ticket: ask with the PNGs opened and put new
  wishes into the wiring brief.
- 2026-11-27 — user: file tasks in *Todo*, not *Backlog*. First Sonnet orchestrator: 29 turns/751k
  (Opus 1048k/56, and 2600k with two feedback rounds). Trimming a prompt dropped a rule only it had
  → diff such trims rule by rule. A `cd` into a worktree moved the session → step 4.
- 2026-11-27 — device: injected touches never reproduce edge-gesture delays (hand test settled
  PRO-212); the user watches motion themselves → "user check"; PRO-218 passed tests but captured
  nothing on the phone → step 5; frame rates via `device.sh fps`.
- 2026-11-26 — `prosto-reviewer` on 1177 lines: 115k, 2 real bugs (PRO-172) → review over ~100 lines.
  13 device checks 1237k vs 6 at 114k → ~8 per run. Only the phone caught PRO-186's permission.
- 2026-11-25 — a default-only verify let a lint crash through (PRO-180) → `verify.sh --changed`.
- 2026-11-23 — reviewer: 4 of 5 findings right → confirm each against the diff.
- 2026-11-19..22 — two builds on the 8 GB machine OOMed and a hung test JVM held the Gradle lock →
  `gradle_lock.sh`, at most 2 Gradle agents, one shared test run; half the orchestrator's Bash calls
  were device commands → `prosto-device`; 3 bugs passed 1572 tests → phone check before Done.
