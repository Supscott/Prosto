# Architect: practice log
Compacted: 2026-12-04

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns, fix-ups, `needs-spec` returns), and `→` the rule it
changed. Newest first. Prune entries whose rule is settled or replaced. Keep under ~60 lines.

## Entries
- 2026-12-04 (3rd run) — 22 Todo + 1 mid-run user bug, 69 turns, 950k units ($3.80) before launch. Two Explore runs
  (62k + 99k) checked ~17 code premises (most TRUE, fix points named); two background device runs (39k + 58k).
  Measuring before slicing changed 3 tickets: the code-read lead for PRO-399 (31 ms capture) did not explain a 0.5 s
  wait → probe ticket; PRO-397 was an adb KEYCODE_ENTER artifact → canceled, LESSONS #12; PRO-389's premise is
  contradicted by another draw site → the fix ticket must measure. 17 issues → 8 Ready tickets by file grouping
  (siblings set Duplicate). `hold` refused (no charger) and I fell back to `wake` silently; the user asked why.
  → step 3: a refused hold is told to the user in the same response.
- 2026-12-04 (2nd run, end) — Whole session 127 turns, 1690k units ($6.76), of which step 8 after launch ~670k:
  each idle wake-up re-reads ~120k of context. The PRO-344 probe ticket worked as designed: the orchestrator
  returned the cause with file:line and a proposed fix, and the fix ticket took 6 turns; the fix was merged
  (11094224) in the same run, and the probe's evidence closed PRO-393 as a duplicate. → keep probe tickets;
  candidate: compact before step 8 so that each wake-up is cheaper.
- 2026-12-04 (2nd run) — 20 Todo issues, 81 turns, 1017k units ($4.07). Five "seen once" phone issues went to
  one background `prosto-device` checklist (73k subagent tokens, 18 min) while one Explore run (73k)
  checked six code premises: 2 reproduced (PRO-372 3/3, PRO-344 1/3), 1 premise false (PRO-348 canceled),
  2 not reproduced (questions). Fast lane: 4 issues merged by me (358, 364, 366, 374), 110/110 after merge.
  → step 1: batch seen-once probes into one device checklist; outcome → probe ticket / close question / cancel.
- 2026-12-04 — PRO-347 (orchestrator evidence): "the heading fits the pill like other titles" passed while
  the pill shows only "Connectio"/"Connection", losing "not secure"; the test only checked the node exists.
  → candidate: for new pill or row text, the acceptance states which words must be readable.
- 2026-12-04 — PRO-349 returned (needs-spec): the notes saw only the snapshot hold; the same awaiting state
  carries the Home hold, so ending it on a download blanked Home, and the 204 path rested on a 300 ms progress
  timing. → step 2: list every path that sets a shared state; drop timing heuristics without a device check.
- 2026-12-04 — The user said they were using the phone: phone runs only with their consent. No probe ran;
  the three "seen once" phone issues (PRO-344/348/351) wait with a log entry, and PRO-339/345 carry a
  consent line in *Device checks*. Of 16 Todo issues: 3 closed (2 fast lane, 1 already fixed by 6ca5df58),
  2 merged, 4 questions, 4 Ready. PRO-354 was settled by one script tallying the tool calls of the two
  transcripts, not an agent run. → candidate: a step 3 rule for a phone the user is using.
- 2026-12-04 — PRO-338 needed two fix-ups (orchestrator evidence): the notes' *Proposed* "cleared on history
  update" broke the spec when the covered page rewrote its history (review), and neither notes nor device
  checks covered a recreated WebView, where Go back showed a blank page (review, then phone). 30 files,
  1296k + 350k. → candidate: for new per-tab WebView state, name the recreate paths (process death,
  eviction) in the notes and give one a device check.
- 2026-12-04 — PRO-334 returned: the diagnosis checked HTTP status and size, but the app's preprocessor also
  rejected `ubo-privacy` (a new upstream flag) → step 2: run the input through every check.
- 2026-12-04 — PRO-330 probe: a script `location.href` was dropped by the navigation guard, and the first
  result read as "the old page stays after a certificate error" → step 6: tap or type. Delegating the probe
  and the search worked: three probe rounds and one Explore run, only short reports in the architect.
- 2026-12-04 — The user asked why the architect reads so much itself. One session: context 42k → 161k over
  63 turns; code reading and research ~29k, screenshots ~15k. Delegating is estimated (not measured) to save
  10–15% → step 2 delegate wide searches. Compare `agent_cost.py` over the next 3–5 runs. PRO-332 needed a
  build loop and should have gone to a coder (step 4 already says so).
- 2026-12-04 — PRO-332 fast lane: SVG paths retyped into drawables rendered a broken Discord logo
  (packed arc flags); the user asked for downloaded files → step 4 fast lane: convert by script.
  PRO-334/335 (two one-line user notes) were settled by downloading every filter list: one is over the cap.
- 2026-12-03 — Cost: one architect run spent $2.42 of $3.92 writing fast-lane fixes with phone debugging;
  orchestrator runs of 13–27 turns cost $0.63–0.83, a late architect turn $0.05–0.08. Small-run saving
  not yet measured: check the real turn count after the first one (step 4).
- 2026-12-03 — Effort by difficulty: PRO-261 at high 755k/24 turns, still a fix-up; its review 205k
  against 114k. Levels not compared on equal tickets: keep logging cost and fix-ups per effort.
- 2026-12-03 — PRO-309: `@Transaction` on suspending DAO defaults failed 18 tests; a list `@Update` is
  already one transaction (check the generated `*_Impl`) → step 2 premise probe.
- 2026-12-03 — PRO-304's question claimed "nothing named Jev in the code"; a grep found it → step 3.
- 2026-12-01 — Three ticket checks could not pass as written (PRO-295/296/297) → step 6.
- 2026-12-01 — PRO-284's main claim was false; PRO-285 canceled as not reproducible → step 1.
- 2026-11-27/30 — Sizes: two unrelated tasks in one agent 902k; mock and wiring in one agent 2895k;
  31 files in one agent 2099k; PRO-75 designed on an unchecked API 2008k → steps 2 and 4.
- 2026-11-27 — PRO-233 fell out of a breakdown, caught at hand-off → step 4.
