# Architect: practice log
Compacted: 2026-12-10

The evidence behind the rules in `SKILL.md`. Not loaded with the skill: read it when you change a
rule, and add an entry when you do. One entry per finding: the date, what was measured or what
failed (`tools/agent_cost.py` units, turns, fix-ups, `needs-spec` returns), and `→` the rule it
changed. Newest first. Prune entries whose rule is settled or replaced. Keep under ~60 lines.

## Entries
- 2026-12-10 (Todo sweep, 47 issues) — 30 agent findings from code review clustered on four files over the
  cap (WebViewPool, ExternalAppResolver, HoriDownloadManager, JestkWebViewClient); fixes there would fail the
  ratchet → 4 split tickets first, fixes blocked by them; 14 findings merged as Duplicate into 7 tickets by
  file → step 4 rule. A parallel PRO-442 session was found only through `ListAgents` (status In Progress, no log).
- 2026-12-10 (answers) — Fast lane merged on a piped verify: exit 0 was `tail`'s; verify.sh had stopped before
  the unit tests (Node 24), 4 tests were red on main for some minutes → step 4: unpiped, require the pass line.
  A parallel design session (PRO-442) set an order for new dock tickets; read inbox notes numbered mid-run.
- 2026-12-10 — 4 prioritized issues, small run: 1 landing ticket (70k coder, no fix-up, 3 min), 3 questions.
  The ticket named two places for the Discord link; the form's send-failure message named Telegram too and
  was missed → step 2: grep every mention of the sibling.
- 2026-12-04 — Cost per run: 950k and 1017k units before launch; step 8 added ~670k (each idle wake-up re-reads
  ~120k). Delegating wide searches estimated to save 10–15%, not yet compared → candidate: compact before step 8.
- 2026-12-04 — Batching "seen once" probes into one device checklist worked; probe tickets paid off
  (PRO-344: cause returned, fix in 6 turns) → step 1.
- 2026-12-04 — PRO-347 (text clipped in the pill), PRO-338 (recreated WebView untested, two fix-ups) → step 6.
- 2026-12-04 — PRO-349 shared state (step 2), PRO-334 every check (step 2), PRO-330 script navigation (step 6),
  PRO-332 retyped SVG paths (step 4), phone in use (step 3), refused hold told to the user (step 3).
- 2026-12-03 — Small-run saving not yet measured (an architect turn $0.05–0.08, an orchestrator run $0.63–0.83).
  Effort levels not compared on equal tickets (PRO-261 high: 755k, still a fix-up).
- 2026-12-03 — PRO-309 untested premise (step 2), PRO-304 unchecked negative claim (step 3).
- 2026-12-01 — Checks that could not pass (PRO-295/296/297, step 6); false findings (PRO-284/285, step 1).
- 2026-11-27/30 — Sizes: unrelated tasks 902k, mock+wiring 2895k, 31 files 2099k, unchecked API 2008k → steps 2, 4;
  PRO-233 dropped from a breakdown → step 4.
