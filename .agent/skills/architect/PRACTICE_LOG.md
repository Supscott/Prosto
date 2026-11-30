# Architect: practice log

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns, fix-ups, `needs-spec` returns), and `→` the rule it
changed. Newest first. Prune entries whose rule is settled or replaced. Keep under ~60 lines.

## Entries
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
- 2026-11-28: the orchestrator was launched with the architect's skill edits and the user's
  edits still uncommitted. It stopped to work out what to do with them, then committed them itself
  (989cbc7d) → step 7.2: retrospective and a clean `git status` before any launch.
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
- 2026-11-20 — PRO-83 (new prompt card, 519k): three visual fixes after the agent → mock first for
  new visual components; edge-case layout in the notes.
- 2026-11-20 — PRO-77…80 with pre-located files in the brief: cheaper runs → *Agent notes* carry
  files, functions, line ranges and APIs to reuse.
- 2026-11-19 — PRO-75 incognito (35 files, one agent): 79 turns/2008k; the design assumed
  `ProfileStore.deleteProfile` worked on a loaded profile, which it refuses → check platform API
  contracts before deciding; split over ~25 files.
- 2026-11-18 — PRO-51…60: the token-discipline block in briefs cut Sonnet runs to 328k from
  462–773k (now in `AGENTS.md`).
