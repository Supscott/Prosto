# Orchestrate: practice log
Compacted: 2026-12-10

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns), and `→` the rule it changed. Newest first. Prune
details that no longer help judge a rule (a since-fixed tool, a changed flag); shorten settled
entries whose numbers are in *Baselines* to one line. Design and slicing evidence lives in
`../architect/PRACTICE_LOG.md`. Keep under ~60 lines.

## Entries
- 2026-12-10 — 11 tickets (2 asked for, 9 of the architect's 18 added mid-run; the user then stopped new
  intake): agents ~5.7M, orchestrator 1981k/115. Coders 79–885k, two with a fix-up (455 505k, 452 779k),
  Haiku harness 273k and 644k; reviews 63–229k, two found real bugs (a workspace-switch race, incognito
  tab ids written to disk). The one device run (321k/58, 9 checks) found a shipped crash older than the
  ticket under test. A usage limit: TaskStop, then SendMessage resumed from the worktrees. Two slips
  against existing rules: a `cd` into an agent worktree moved the session; a verify piped into `grep`
  reported exit 0 regardless, so its output had to be read.
- 2026-12-05 — eight tickets: orchestrator 2137k/95, agents ~8.9M; coders 140k–1959k, reviews 139–314k
  (all four found real bugs), device runs 99–375k. A coder that measures on the phone and then builds
  was too big; it waited for "phone free" and resumed cleanly (→ step 5). `--all` took 44 min on battery
  with the Mac sleeping (→ step 4.6). A `--all` started on a ticket then returned was wasted.
- 2026-12-04 — three runs (18 tickets): coders 111–617k, one 30-file ticket 1296k; reviews 132–307k,
  orchestrator 865–1200k. Probe ticket: a fresh agent read the saved logs and the fix merged in the same
  run (→ step 5). An fps baseline taken during the hold was unusable (→ step 5). The phone locked
  during coding, two runs BLOCKED → `wake` before each launch; `device.sh hold`/`release` and queued
  checks instead of stopping (→ steps 1, 5, 8). A usage limit stopped two coders; SendMessage resumed
  them from their worktrees. Agent findings and guessed causes were wrong three times: check one before
  filing it.
- 2026-12-03 — coders 88–870k (two fix-ups: a What-to-build line dropped under "no other behaviour
  change", and a test that could not fail), device 116–390k. Proving motion from clip frames cost the
  device agent 390k (→ step 5). A brief naming an exact commit was BLOCKED by another session's harness
  commit (→ step 5). Landing tickets joined; returns go to the architect's session (→ `LANDING.md`, step 6).
- 2026-11-30..12-01 — pasted notes kept an old `Base commit:` (→ step 3); post-merge `--changed` on main
  ran only core tests (→ `--base`). A device check opening an external link reached the user's own install
  (PRO-267). For the architect: read phone preconditions and UI labels from the source.
- 2026-11-28 — a mock the user judges gates its wiring ticket: ask with the PNGs opened.
- 2026-11-27 — user: file tasks in *Todo*. A `cd` into a worktree moves the session (→ step 4). Trimming
  a prompt dropped a rule only it had: diff such trims rule by rule. Injected touches never reproduce
  edge-gesture delays; the user watches motion ("user check"); passing tests missed what the phone caught.
- 2026-11-23..26 — reviewer on 1177 lines: 115k, 2 real bugs (→ review over ~100 lines); 4 of 5 findings
  right (→ confirm each). 13 device checks 1237k vs 6 at 114k (→ ~8 per run). A default-only verify let a
  lint crash through (→ `--changed`).
- 2026-11-19..22 — two builds on the 8 GB machine OOMed and a hung test JVM held the Gradle lock (→ at
  most 2 Gradle agents, one shared test run); half the orchestrator's Bash calls were device commands
  (→ `prosto-device`); 3 bugs passed 1572 tests (→ phone check before Done).
