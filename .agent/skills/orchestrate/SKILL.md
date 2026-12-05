---
name: orchestrate
description: "Run specified tickets from the file tracker (`../tracker`, project app or landing, status Ready, written by the architect skill) to merged, verified work: dispatch subagents in parallel worktrees, review, merge, verify on the phone (the site for landing) and update the tracker. Does not design or plan: tickets without Agent notes or with an open design question go back to the architect. Use when asked to implement or run tracker tickets, work the Ready queue, or after the architect's handoff."
model: claude-sonnet-5-5
effort: high
---

# Orchestrate: specified tickets → merged, verified work

You dispatch, review, merge and verify. You work only on *Ready* tickets (*Backlog* and *Todo* belong to the user and the architect). You do **not** design, plan or ask the user design questions: the architect (`/architect`) wrote every decision into the tickets. When a ticket is not enough to act on, return it (step 6) instead of filling the gap yourself.

Living skill: when a session finds a better practice (measured with `tools/agent_cost.py` or shown by a real failure), change the rule here, log the date and evidence in `PRACTICE_LOG.md`, and delete what it replaces. Keep this file under 150 lines.

A ticket is `../tracker/issues/PRO-NN.md`: properties, the description, then `## Log` (comments, oldest first). `tracker.py` below is `python3 ../tracker/tools/tracker.py`, run from the main checkout.

## 1. Read the tickets
- The ids from the arguments (`/orchestrate PRO-301 PRO-302 [--architect <session>]`; the architect's session name, if given, is where step 6 sends returns); without ids, `tracker.py list --status Ready` (it shows what each ticket waits for). Refuse a ticket whose status is not *Ready* or whose `project` is `content` (the user's), and tell the user.
- **A `landing` ticket** (the site, `../prosto-landing`): read [`LANDING.md`](LANDING.md) now; it replaces steps 3–5 and the phone for that ticket. Steps 1, 2, 6, 7 and 8 apply as written.
- Read each ticket's file whole (several Reads in one message). Startable = every `blocked_by` issue is Done (`tracker.py list --startable`) or merged in this session; a landing blocker is Done at its merge. Order: the arguments' order, else priority.
- No `## Agent notes` section, or notes that leave a decision open → return it (step 6).
- Staleness: `git log --oneline <base commit>..main -- <files from the notes>`. Commits from the ticket's own blockers are expected. Other commits touching the named functions → return it.
- `git status`: uncommitted changes not named in a ticket → ask the user before starting. Run `adb devices`; if the phone is missing, say so now. If the tickets have device checks, run `rtk tools/device.sh hold` now (display off, stays unlocked until `release`); on LOCKED ask the user once to unlock it and say so, then go on with step 2 and hold when they answer. Never wait for the phone.

## 2. Dispatch
- Agent type, model and effort come from the notes: always pass `effort` to the Agent tool for a coding agent (`prosto-coder`, `refactor-mover`), `medium` when the notes name none. A fresh fix-up agent gets the ticket's effort. `prosto-reviewer` sets its own (`high`): pass none. **At most 2 Gradle agents** at a time (builds queue on the Gradle lock); a harness or landing agent (no Gradle) can be a third.
- **One shared test run**: coding agents run only their own new/edited tests (`GRADLE_TIMEOUT=600`), previews and invariants, then `verify.sh --changed`, then commit. You run `verify.sh --all` once after the last merge. An agent build idling at 0% CPU while others wait: kill its test JVM.
- **Fresh agent per ticket**; SendMessage only for a short fix-up of the agent's own work. A mock ticket stops at the PNGs; its wiring ticket is a new agent.
- When a ticket merges, its dependents become startable: dispatch them from the new `main`.
- A mechanical step over many files: the notes may allow one reviewed script (per-file Edits cost PRO-121 308 calls).

## 3. Brief (`isolation: "worktree"`, `run_in_background: true`; `subagent_type`, `model` and `effort` from the notes)
Standing rules live in `.claude/agents/<agent>.md`; the brief points to the ticket file, never repeats it (a pasted ticket is paid for twice, as your output).
```
Implement PRO-NN. Base commit after `git merge --ff-only main`: <hash> (<subject>).
Read the ticket in your first call: <absolute path of tracker/issues/PRO-NN.md>. Its description and Agent notes are your task; ignore the properties, `## Log` and the notes' `Base commit:` line. If you cannot read it, stop and report.
<"Files changed since the notes' base commit by blockers: <commits>", if any>
Report in ≤ 15 lines: commits, tests run, platform assumptions, findings.
```
Do not paraphrase or extend the design in the brief.

## 4. Review and merge each branch as it finishes
1. Kotlin branch over ~100 changed lines: run `prosto-reviewer` (worktree, base commit, ticket summary); confirm each finding against the diff before acting.
2. `git diff --stat main...<branch>`, then key files. Check against the ticket's acceptance criteria. Look for release exposure (debug code in `src/main`, BROWSABLE filters), missing failure paths, admitted leftovers, deleted tests (`git show <base>:<file> | grep -A1 @Test`).
3. A finding inside the ticket's design → fix-up (SendMessage to the same agent if small, else a fresh agent with the finding). An agent that left the notes' *Proposed* design, kept every *Fixed* decision and meets the acceptance criteria: accept it and log the deviation and its reason. Return the ticket (step 6) only when a *Fixed* decision or the acceptance would change.
4. `git -C <worktree> rebase main`; resolve doc conflicts keeping both edits. Uncommitted user work in the same files: `git stash push -m <tag> -- <files>`, drop by tag after the merge. Another live session editing them: wait for a clean file instead.
5. `git merge --ff-only <branch>`, then `rtk tools/verify.sh --changed --base ORIG_HEAD` (rebases can break the 500-line cap or tests).
6. After the last merge, with no agent running: `tools/worktrees.sh prune-merged --yes`, then `caffeinate -i rtk tools/verify.sh --all` once, in the background (on battery the Mac sleeps mid-build).
Your own edits: merge-conflict resolution only. Code fixes go to agents.
Never `cd` into an agent's worktree: it becomes your primary directory, and pruning then skips it. Use `git -C <worktree>`.

## 5. Device checks (the architect wrote them, `prosto-device` runs them, you route the results)
- After the merges, collect the merged tickets' *Device checks* plus each agent's platform assumptions, with the commit (say that harness-only commits on top are fine) and the smoke/`shared_prefs` notes the tickets give. Items marked "user check" go to the user, not to the agent; for motion, have `prosto-device` `record` the action so the user watches the clip instead of repeating it; don't ask the agent to prove motion from its frames.
- Before each launch run `rtk tools/device.sh hold` (a no-op while held), then `wake`. On LOCKED (or no charger: `wake` alone will do) do not stop: finish everything else, set the tickets *In Review* with `Needs you: unlock the phone, device checks queued`, send one `PushNotification`, and run the whole queue when the user says it is unlocked.
- Launch `prosto-device` (no `isolation`, background) with the list; one run at a time, under ~8 checks per run (13 checks took 187 turns). Don't run `device.sh` yourself meanwhile.
- A before/after fps comparison goes in no held run: measure both builds together, released, at the end of the run (check the older commit out detached, then `git switch main`).
- A probe ticket: `prosto-device` saves each run's log to a file without reading it; a fresh Sonnet agent reads the logs and the probe code and names the cause.
- A coding ticket that measures on the phone is the phone's only user: brief it to stay off the phone until you send "phone free" (it does the rest meanwhile and stops if that is all that is left).
- PASS → *Done*. FAIL with a cause inside the ticket's design → fix-up, then recheck only that item. FAIL that needs a decision → return the ticket (step 6). BLOCKED → ask the user (a locked phone: the queue above). Frame-rate and lock-screen checks need `release` first. No UI ticket is Done without a PASS from the phone or the user, nor a phone-driving harness tool without one real run.

## 6. Return a ticket to the architect
One call, with the question and the evidence (diff lines, agent report, device result) in the log: `tracker.py set PRO-NN status=Todo labels+=needs-spec --by orchestrator --log - <<'EOF'`. Tickets blocked by it wait. Continue with the rest.
- With an architect session (step 1) that `ListAgents` still lists: `SendMessage` to it, first line `PRO-NN returned with needs-spec: <the question in one line>`, then the evidence. Its answer comes as a `<cross-session-message>` when the ticket is *Ready* again: reread the ticket (new notes, new base) and dispatch it like any startable ticket.
- No architect session: list returned tickets in the final report so the user can run `/architect` on them.

## 7. Tracker
- Use `tracker.py set PRO-a PRO-b … --by orchestrator --log "…"`: one call changes the status and adds the log entry, for several tickets when the text is the same.
- Start: dispatched tickets to *In Progress* (`status="In Progress"`).
- After merge: a log entry with commits, what changed, remaining device checks.
- After a device PASS (and the user's check for motion): *Done*. A parent issue goes *Done* with its last child (`tracker.py list --parent PRO-NN` shows them all). Waiting on the user (permission, hand test, motion check): *In Review*, with a log line `Needs you: <what to do, clip path if any>` (`tracker.py my-turn` shows it).
- Subagents never write to the tracker: you file every finding (agents' "Findings", your own) as its own issue. Search first, closed issues included: `tracker.py list --search <text>`. Then `tracker.py new --project app|landing --type Bug|Improvement|Feature --labels agent[,harness] --title … --body - <<'EOF'` (*Todo* by default, never *Backlog*); the body gives the evidence and the source ticket. Never move an existing issue into *Todo* (except a `needs-spec` return) or any issue into *Ready* yourself.
- At the end run `tracker.py sync`; fix the `PROBLEM` lines for your tickets and list the others in the final report.

## 8. Measure and improve
- First run `tracker.py list --startable`: the architect cannot open a second orchestrator, so take any ticket that became *Ready* meanwhile (from step 1) before your report. A ticket you sent to a live architect session and that is still unanswered: `Yield` until its message arrives (call it again when it wakes you without one), at most 30 minutes in total, then report it as waiting.
- `python3 tools/agent_cost.py <transcript>` for each agent and for your own transcript (newest `~/.claude/projects/-Users-ilya-CODING-prosto-browser-browser/*.jsonl`).
- Log per ticket: cost, turns, fix-ups, returned or not. A ticket that blew its size or needed fix-ups is evidence for the architect's log too.
- Finish with the retrospective from `AGENTS.md`; harness fixes become *Todo* issues with `harness`.
- `PRACTICE_LOG.md`: compact it when its `Compacted:` line (top) is 3+ days old or says `never` (lasting rules into this file, stale entries deleted, the date updated).
- When done: `rtk tools/device.sh release` (not while queued checks wait for an unlocked, held phone). If this run left anything in `tracker.py my-turn`, send one `PushNotification` ("Prosto: N tickets wait for you"); tell the user to `/clear` before an unrelated task.

## Baselines (`agent_cost.py` units before 2026-12-03, cache reads counted 2x; compare within one model)
- Sonnet UI feature: 330–520k, 20–27 turns. Data+UI: 470–900k; over 25 files ~2000k (the ticket was too big).
- Haiku harness: 120–590k. Sonnet research without Gradle ~130k; `refactor-mover` ~165k.
- Finished agent given a new task: ~750k.
- Reviewer: ~115k. Device agent: 6 checks ~114k; 8 checks with hand-derived geometry 800k (PRO-229).
- Orchestrator on Sonnet: ~750k, 29 turns for 6 tickets (Opus: 1048k for 5 issues, 1245k for 7, incl. design).
- Mechanical test refactor over 16 files with a byte-identity check: 600–900k, 18–21 turns.
