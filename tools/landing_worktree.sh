#!/usr/bin/env bash
# Worktrees of the landing repo (../prosto-landing) for landing tickets. The Agent tool's
# `isolation: "worktree"` only makes worktrees of this repo, and the landing's main checkout often
# holds the user's uncommitted work, so landing agents work in one of these instead.
#
#   tools/landing_worktree.sh add LAN-NN [<base>]   new branch lan-NN from <base> (default: main),
#                                                   dependencies installed; prints the path
#   tools/landing_worktree.sh remove LAN-NN          remove the worktree; the branch only if merged
#   tools/landing_worktree.sh list                   the landing repo's worktrees
#
# Worktrees live in <landing>/.worktrees/ (excluded through .git/info/exclude, nothing committed).
# Dependencies come from `npm ci`: a symlinked node_modules breaks the Next.js build (PRO-306).
# LANDING_DIR overrides the landing repo's path.
set -euo pipefail

main_checkout="$(git -C "$(dirname "${BASH_SOURCE[0]}")" worktree list --porcelain | awk '/^worktree/{print $2; exit}')"
landing="${LANDING_DIR:-$(cd "$main_checkout/.." && pwd)/prosto-landing}"

die() { echo "landing_worktree.sh: $*" >&2; exit 2; }
[[ -d "$landing/.git" ]] || die "no landing repo at $landing (set LANDING_DIR)"

ticket_arg() {
    [[ "${1:-}" =~ ^(LAN|PRO)-[0-9]+$ ]] || die "expected a ticket id like LAN-12 (or an old PRO-12), got '${1:-}'"
}

case "${1:-}" in
    add)
        ticket_arg "${2:-}"
        id="$2" base="${3:-main}"
        path="$landing/.worktrees/$id"
        branch="$(echo "$id" | tr '[:upper:]' '[:lower:]')"
        [[ -e "$path" ]] && die "$path already exists"
        exclude="$landing/.git/info/exclude"
        grep -qxF '.worktrees/' "$exclude" 2>/dev/null || echo '.worktrees/' >> "$exclude"
        git -C "$landing" worktree add -q -b "$branch" "$path" "$base"
        npm --prefix "$path" ci --no-audit --no-fund --loglevel=error >/dev/null
        echo "$path"
        ;;
    remove)
        ticket_arg "${2:-}"
        id="$2"
        path="$landing/.worktrees/$id"
        branch="$(echo "$id" | tr '[:upper:]' '[:lower:]')"
        [[ -e "$path" ]] && git -C "$landing" worktree remove --force "$path"
        if git -C "$landing" show-ref --quiet "refs/heads/$branch"; then
            if git -C "$landing" merge-base --is-ancestor "$branch" main; then
                git -C "$landing" branch -q -d "$branch"
            else
                echo "kept branch $branch: not merged into main"
            fi
        fi
        ;;
    list)
        git -C "$landing" worktree list
        ;;
    *)
        die "usage: tools/landing_worktree.sh add PRO-NN [<base>] | remove PRO-NN | list"
        ;;
esac
