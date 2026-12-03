# Landing tickets (`project: landing`)

The site prostobrowser.com lives in `../prosto-landing` (Next.js, Vercel). Its main checkout often
holds the user's uncommitted work, and the user deploys by hand 1–2 times a week. So a landing
ticket is built in its own landing worktree, merged into the landing's local `main`, and is *Done*
there. You never push, deploy or stash the user's landing work.

## Dispatch (replaces step 3)
- `tools/landing_worktree.sh add PRO-NN <base commit from the notes>` prints the worktree path
  (`../prosto-landing/.worktrees/PRO-NN`, branch `pro-nn`, dependencies installed).
- Agent `landing-coder` (model and effort from the notes), **no `isolation`**, `run_in_background: true`.
  Brief: the step 3 brief with one more line on top: `Worktree: <path>`.
- Landing builds take no Gradle lock: a landing agent can run next to two Gradle agents.

## Review and merge (replaces step 4)
1. `git -C ../prosto-landing diff --stat main...pro-nn`, then the key files. Check the acceptance
   criteria and the landing's `AGENTS.md`: every claim matches the app's `README.md`, no secret in
   the committed `.env`, no planned feature shown as shipped. No `prosto-reviewer` (it knows the app only).
2. Fix-ups and returns as in step 4.3.
3. `git -C <worktree> rebase main`. If `main` moved, rerun
   `tools/landing_check.sh <worktree> [-- '<site checks>']` once.
4. `git -C ../prosto-landing merge --ff-only pro-nn`. Git refuses when the user's uncommitted
   changes touch the same files: then do not stash; leave the branch, set the ticket *In Review* with
   `labels+=user` and log "branch pro-nn is ready; merge it after committing your changes to <files>".
5. After the merge: `tools/landing_worktree.sh remove PRO-NN` (deletes the merged branch too).

## Site checks (replace step 5)
- The ticket's *Device checks* section holds site checks: commands with `$URL` for a local build,
  run by the agent through `tools/landing_check.sh`, and screenshots it describes. Read the agent's
  output against each expected line; a check against the production site is the user's, after
  their deploy, and never blocks *Done*.
- Motion and feel: "user check", as for the app.
- PASS → *Done* at the merge. FAIL → fix-up or return, as in step 5.

## Report
- Name the landing commits merged this run and that `main` of `../prosto-landing` is ahead of
  `origin/main` until the user deploys.
- An app ticket that links to a new site page (blocked by a landing ticket) can merge now, but the
  app release must wait for the deploy: say so; `/push-release` checks it too.
