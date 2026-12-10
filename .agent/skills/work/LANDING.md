# Landing issues (`project: landing`)

The site prostobrowser.com lives in `../prosto-landing` (Next.js, Vercel). Its main checkout often holds the user's uncommitted work, and the user deploys by hand. So a landing issue is built in its own worktree, merged into the landing's local `main`, and is *Done* there. Never push, deploy, or stash the user's landing work.

## Build
- `tools/landing_worktree.sh add PRO-NN <base>` prints the worktree path (`../prosto-landing/.worktrees/PRO-NN`, branch `pro-nn`, dependencies installed). Work only inside it.
- Read its `AGENTS.md`. Every claim on the site matches the app's `README.md`, and this Next.js differs from training data: the guides are in `node_modules/next/dist/docs/`.
- Secrets go in `.env.local` and Vercel, never in the committed `.env`.

## Check
- While working: `npm --prefix <worktree> run -s typecheck` and `npm --prefix <worktree> test --silent`.
- Once, when finished: `tools/landing_check.sh <worktree> [-- '<site check with $URL>']` (typecheck, tests, build, Playwright smoke on a free port).
- Visible changes: a screenshot in the dark theme (default), the light one and at a mobile width.
- A check against the production site is the user's, after their deploy, and does not block *Done*.

## Merge
- `git -C <worktree> rebase main`, then `git -C ../prosto-landing merge --ff-only pro-nn`.
- Git refuses when the user's uncommitted changes touch the same files: leave the branch, set the issue *In Review* with `labels+=user` and log "branch pro-nn is ready; merge it after committing your changes to <files>".
- After the merge: `tools/landing_worktree.sh remove PRO-NN`. Say in the report that the landing `main` is ahead of `origin/main` until the user deploys.
