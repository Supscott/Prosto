#!/usr/bin/env bash
set -euo pipefail

# Render Compose Previews to PNG using Robolectric native graphics.
# Usage: tools/preview.sh [--dry-run] [TestClass | TestClass.method | 'A|B|C'] ...   (default BottomBarPreviewTest)
# Several names run in one Gradle call: as separate arguments (preview.sh A B C) or one argument split on | ('A|B|C'), mixed freely.
# Each name becomes its own --tests "*NAME*" filter, so a single method works too
# (tools/preview.sh SearchOverlayPreviewTest.renderLoading): use it to bisect a hung test.
# A trailing $ drops the closing wildcard for that name only, so a name that prefixes another test runs alone
# (tools/preview.sh 'FooTest.bar$' runs FooTest.bar but not FooTest.barDark).
# --dry-run prints one filter per line and exits before the Gradle lock (no build, no device).
# A test running longer than 240 s is killed by gradle/test-watchdog.gradle.kts; change the limit with
# ORG_GRADLE_PROJECT_testTimeoutSeconds=N in the environment.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

DRY_RUN=0
if [[ "${1:-}" == "--dry-run" ]]; then
  DRY_RUN=1
  shift
fi

# Split every argument on |, drop empty parts, and turn each name into a --tests filter.
if [[ $# -eq 0 ]]; then
  set -- BottomBarPreviewTest
fi
FILTERS=()
for arg in "$@"; do
  IFS='|' read -r -a parts <<< "$arg" || true
  for part in ${parts[@]+"${parts[@]}"}; do
    [[ -z "$part" ]] && continue
    if [[ "$part" == *'$' ]]; then
      FILTERS+=("*${part%\$}")
    else
      FILTERS+=("*$part*")
    fi
  done
done
if [[ ${#FILTERS[@]} -eq 0 ]]; then
  echo "preview.sh: no test name given" >&2
  exit 2
fi
if [[ $DRY_RUN -eq 1 ]]; then
  printf '%s\n' "${FILTERS[@]}"
  exit 0
fi

cd "$ROOT"
# shellcheck source=tools/ensure_worktree_files.sh
source "$ROOT/tools/ensure_worktree_files.sh"
ensure_worktree_files "$ROOT"
# shellcheck source=tools/gradle_lock.sh
source "$ROOT/tools/gradle_lock.sh"
gradle_lock "$@"
# shellcheck source=tools/quiet_unless_failed.sh
source "$ROOT/tools/quiet_unless_failed.sh"

TEST_ARGS=()
for filter in "${FILTERS[@]}"; do
  TEST_ARGS+=(--tests "$filter")
done
# LOW_MEM=1 compiles in-process when the Kotlin daemon runs out of memory (parallel worktrees).
LOW_MEM_ARGS=()
if [[ "${LOW_MEM:-}" == "1" ]]; then
  LOW_MEM_ARGS=(-Pkotlin.compiler.execution.strategy=in-process -Pkotlin.daemon.jvmargs=-Xmx3g --max-workers=2)
fi

echo "==> Rendering previews for: ${FILTERS[*]}"
# Marker for this run: only PNGs written after it are listed (older ones in app/build are stale).
# A fixed path in build/ (no EXIT trap here: gradle_lock.sh owns it), so a failed run leaks nothing.
MARKER="$ROOT/build/preview-run-start"
mkdir -p "$ROOT/build"
touch "$MARKER"
# Gradle output stays quiet on a pass; test_summary.py prints the totals and failures from the XML.
started=$(date +%s)
status=0
quiet_unless_failed run_with_timeout ./gradlew -q testDebugUnitTest ${TEST_ARGS[@]+"${TEST_ARGS[@]}"} --rerun ${LOW_MEM_ARGS[@]+"${LOW_MEM_ARGS[@]}"} || status=$?

python3 tools/test_summary.py "$started"
new_pngs="$(bash "$ROOT/tools/list_new_pngs.sh" "$ROOT/app/build" "$MARKER")"
if [[ -n "$new_pngs" ]]; then
  echo "==> Rendered preview images written by this run:"
  echo "$new_pngs" | xargs ls -lh
else
  echo "==> No preview PNG was written by this run (none is newer than the start; check the Gradle output above)"
fi
exit "$status"
