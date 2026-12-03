#!/usr/bin/env bash
# Opens a new Ghostty window with a fresh, interactive orchestrator session for the given tickets.
# The architect skill calls it at the end of its run (the handoff); the user can call it by hand.
#
#   tools/launch_orchestrator.sh PRO-301 PRO-302      open the window
#   tools/launch_orchestrator.sh --dry-run PRO-301    print the command, open nothing
#   tools/launch_orchestrator.sh --architect browser-e6 PRO-301
#                    name the architect's session: the orchestrator messages it a ticket it returns
#                    with needs-spec (SendMessage) and waits for the answer before its report
#
# The new session runs Sonnet at high effort (the orchestrator's model) in the main checkout, with
# the landing repo (../prosto-landing, for landing tickets) and the tracker as extra directories.
# Every CLAUDE* variable of the calling session is removed: `open` passes the caller's
# environment on, and an inherited CLAUDE_CODE_CHILD_SESSION turns transcript saving off
# (tools/agent_cost.py needs the transcript). Refuses when an orchestrator already runs: two
# orchestrators in one checkout fight over branches, worktrees and the Gradle lock.
set -uo pipefail

dry_run=0
if [[ "${1:-}" == "--dry-run" ]]; then
    dry_run=1
    shift
fi
architect=""
if [[ "${1:-}" == "--architect" ]]; then
    architect="${2:-}"
    if [[ ! "$architect" =~ ^[A-Za-z0-9._-]+$ ]]; then
        echo "not a session name: '$architect' (expected the name ListAgents shows, like browser-e6)" >&2
        exit 2
    fi
    shift 2
fi
if [[ $# -eq 0 ]]; then
    echo "usage: tools/launch_orchestrator.sh [--dry-run] [--architect NAME] PRO-NN [PRO-NN ...]" >&2
    exit 2
fi
for id in "$@"; do
    if [[ ! "$id" =~ ^PRO-[0-9]+$ ]]; then
        echo "not a ticket id: $id (expected PRO-NN)" >&2
        exit 2
    fi
done

repo="$(git -C "$(dirname "${BASH_SOURCE[0]}")" worktree list --porcelain | awk '/^worktree/{print $2; exit}')"
claude_bin="$(command -v claude || echo "$HOME/.local/bin/claude")"
model="${ORCHESTRATOR_MODEL:-claude-sonnet-5-5}"
effort="${ORCHESTRATOR_EFFORT:-high}"
dir_args=()
for extra in "$repo/../prosto-landing" "$repo/../tracker"; do
    [[ -d "$extra" ]] && dir_args+=(--add-dir "$(cd "$extra" && pwd)")
done

unset_args=()
while IFS= read -r name; do
    unset_args+=(-u "$name")
done < <(env | grep -o '^CLAUDE[A-Za-z0-9_]*' | sort -u)

cmd=(/usr/bin/env "${unset_args[@]}" CLAUDE_CODE_FORCE_SESSION_PERSISTENCE=1
    "$claude_bin" --model "$model" --effort "$effort" ${dir_args[@]+"${dir_args[@]}"} "/orchestrate $*${architect:+ --architect $architect}")

if [[ $dry_run -eq 1 ]]; then
    printf '%q ' open -na Ghostty.app --args --working-directory="$repo" -e "${cmd[@]}"
    echo
    exit 0
fi

if pgrep -f 'claude .*/orchestrate' >/dev/null; then
    echo "an orchestrator session is already running; finish it first (pgrep -fl '/orchestrate')" >&2
    exit 1
fi
if [[ ! -d /Applications/Ghostty.app ]]; then
    echo "Ghostty.app not found; run by hand: /clear, then /orchestrate $*" >&2
    exit 1
fi

open -na Ghostty.app --args --working-directory="$repo" -e "${cmd[@]}"
echo "orchestrator launched in a new Ghostty window for: $*"
