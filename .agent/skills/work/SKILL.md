---
name: work
description: "Take issues of the file tracker (`../tracker`, projects app and landing, status Todo or Ready) to merged, checked work in this session: explore, decide the technical side, implement, check, merge, update the tracker. Use when asked to plan, specify, implement or run tracker tasks, or to work the queue."
---

# Work: tracker issues → merged, checked changes

The goal is each taken issue merged into local `main`, checked and recorded. How you get there is your call; this file says what "done" means and gives the limits the code does not show.

`tracker.py` below is `python3 ../tracker/tools/tracker.py`, run from the main checkout.

## Which issues
- The ids given; otherwise the `app` and `landing` issues in *Ready* and *Todo*, by priority. `content` is the user's. *Backlog* means the user is still deciding.
- A *Ready* issue carries `## Agent notes` (files, decisions, device checks). Use them after checking they are still true (`git log <base>..main -- <files>`).
- An issue with a later `due` date, one that waits for a release, or one needing a public action the user has not approved waits. Name it in the report.
- Another session may be working (`ListAgents`, *In Progress* issues). Leave its issues and branches alone, and work in your own worktree: two sessions in one checkout overwrite each other.
- For `landing` issues read [`LANDING.md`](LANDING.md).

## Done means
- The acceptance criteria hold (write them into the issue first if it has none).
- `rtk tools/verify.sh` passed on the finished change, after rebasing onto `main`. One pass is enough: no baseline run before and no rerun after a fast-forward merge.
- A UI or WebView change was seen on the phone (the `device-check` skill), or the issue is *In Review* with `Needs you: …`. Motion and gestures are the user's check: injected touches do not reproduce them.
- Merged with `git merge --ff-only`, not pushed. Commit your own changes only; the user's uncommitted work stays as it is.
- Tracker: *In Progress* when started; *Done* with a log line naming the commits; findings outside the task filed as new issues; `tracker.py sync` shows no `PROBLEM` for yours.

## Questions only the user can answer
The user decides behaviour and looks they will notice, whether to cancel an issue, anything irreversible or touching their data, and what a vague issue means. You decide the rest. If the answer blocks one issue among several, do not stop the session: write the question into that issue, before `## Agent notes` and `## Log`, in the user's language, with the current value and three concrete options from the code:
```
## Вопрос
Какой отступ между вкладками? Сейчас 8.dp.

- [ ] **4.dp (рекомендую)**: плотнее, влезает больше
- [ ] **6.dp**: компромисс
- [ ] **Оставить 8.dp**: задачу закрыть
- [ ] Свой вариант:
```
Then `tracker.py set PRO-NN labels-=agent labels+=user --log "<what you found>"`, keep it *Todo* and go on. A ticked box or text after «Свой вариант:» is the answer: move the decision into the description, delete the section, restore the label. If the user is in the chat and nothing else can proceed, just ask.

## What has gone wrong before
- A finding "from reading the code" is a guess: check the premise, and whether it is already fixed (`git log -S`), before building on it (PRO-284).
- Check WebView and Android lifecycle contracts in their reference (Context7, `duckduckgo-reference`, AOSP) before designing: `deleteProfile` refuses a loaded profile (PRO-75). Prove an untested premise with the cheapest probe (PRO-309: `@Transaction` failed 18 tests).
- A fix that clears a shared state (a hold, a flag) has to account for every path that sets it (PRO-349).
- A bug seen only in the user's release install: compare with the release tag and the setting defaults. Run `device.sh top` before probing: opening the debug app can lose the state that shows the bug (PRO-265).
- A file over the 500-line cap cannot grow, so split it first.
- An app change that alters a claim of `README.md` or links to a new site page needs a paired `landing` issue; the app release then waits for the user's deploy.

## Subagents
Optional. Each starts cold and re-derives context, so use one when its output would swamp yours or the work really runs in parallel: a wide search (`model: "haiku"` when the answer is checkable), a phone checklist (a general agent told to use `device-check`, one at a time), independent issues in parallel worktrees (`isolation: "worktree"`, at most two running Gradle). Point the brief at the issue file instead of pasting it. Only the main session writes to the tracker.

## End
Report what was merged, how it was checked and what waits for the user. `rtk tools/device.sh release` if you held the phone; `tools/worktrees.sh prune-merged --yes` when no agent or other session is running.
