# Architect: practice log

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns, fix-ups, `needs-spec` returns), and `→` the rule it
changed. Newest first. Prune entries whose rule is settled or replaced. Keep under ~60 lines.

## Entries
- 2026-11-27 — Skill created: design, triage, user questions and ticket slicing moved out of
  `orchestrate` (the orchestrator was 78% of a session's cost on 2026-11-20 and now runs on Sonnet).
  The rules below were inherited from the orchestrate log.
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
