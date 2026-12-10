#!/usr/bin/env bash
set -euo pipefail

# Fast verification script for Prosto Browser
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# Names the failing step on a non-zero exit (PRO-443): set -e can stop the script with no message,
# and a run piped into tail then looked like a pass. ERR gives the command and its line; EXIT covers
# the explicit exits, which print their own message first. A passing run prints nothing here.
FAIL_NOTED=0
trap 'FAIL_NOTED=1; echo "==> FAILED (line $LINENO: $BASH_COMMAND)" >&2' ERR
trap 'rc=$?; if [[ $rc -ne 0 && $FAIL_NOTED -eq 0 ]]; then echo "==> FAILED (exit $rc)" >&2; fi' EXIT

# Arguments: one mode (--all, --changed, --ui; default: core set), with --changed optionally
# --base <rev> and --dry-run. BASE is empty unless --base was given (PRO-297). --ui with --changed
# adds the UI classes to the changed ones (PRO-364); with --all it changes nothing.
ORIG_ARGS=("$@")
MODE=""
UI=0
BASE=""
DRY_RUN=0
while [[ $# -gt 0 ]]; do
    case "$1" in
        --all|--changed) MODE="$1" ;;
        --ui) UI=1 ;;
        --dry-run) DRY_RUN=1 ;;
        --base)
            if [[ -z "${2:-}" ]]; then echo "verify.sh: --base needs a revision" >&2; exit 1; fi
            BASE="$2"
            shift
            ;;
    esac
    shift
done
if [[ -z "$MODE" && $UI -eq 1 ]]; then MODE=--ui; fi
UI_TESTS=(
    --tests "com.jestk.browser.ui.navigation.BottomBarPreviewTest"
    --tests "com.jestk.browser.ui.navigation.DockRefinementsTest"
    --tests "com.jestk.browser.ui.navigation.TabContextMenuTest"
)
if [[ -n "$BASE" ]] && ! git rev-parse --verify --quiet "$BASE^{commit}" >/dev/null; then
    echo "verify.sh: unknown revision for --base: $BASE" >&2
    exit 1
fi

# Test classes added or edited since the base (--base, else the merge base with main) or in the
# working tree.
changed_paths() {
    local base="$BASE"
    if [[ -z "$base" ]]; then base="$(git merge-base HEAD main 2>/dev/null || echo HEAD)"; fi
    { git diff --name-only "$base"; git ls-files --others --exclude-standard; } | sort -u
}

# Why --changed runs Android Lint: the first changed path that can change its result (empty: none).
# Any Kotlin file under app/src (main, test, androidTest) counts: Compose Lint checks run on it.
changed_lint_reason() {
    local f
    while IFS= read -r f; do
        case "$f" in
            *AndroidManifest.xml) echo "manifest changed"; return 0 ;;
            app/src/*.kt) echo "Kotlin changed"; return 0 ;;
            app/src/*/res/*) echo "resources changed"; return 0 ;;
            *.gradle.kts|gradle/libs.versions.toml) echo "build files changed"; return 0 ;;
            lint.xml|*/lint.xml|lint-baseline.xml|*/lint-baseline.xml) echo "lint config changed"; return 0 ;;
        esac
    done < <(changed_paths)
}

# Extra rules for --changed: a change to these paths can break tests that never mention the
# file (adding assets/filters/standard/ads/prosto.txt broke EngineStoreSelectionTest), so the
# tests they cover run too. One rule per line: "path glob|test group|label".
EXTRA_TEST_RULES=(
    "tools/filterlists/*|adblock|ad-block filter list sources"
    "app/src/main/assets/filters/*|adblock|bundled filter lists"
    "app/src/main/assets/adblock/*|adblock|ad-block resources"
    "app/src/main/assets/adblock_*.txt|adblock|ad-block host lists"
    "app/src/main/assets/scripts/*|scripts|bundled content scripts"
)

# The Test.kt files of a test group. Helpers without "Test" in the name are not classes.
extra_test_files() {
    case "$1" in
        adblock) find app/src/test -name '*Test.kt' -path '*/engine/adblock/*' || true ;;
        scripts) grep -rl --include='*Test.kt' 'scripts/' app/src/test || true ;;
    esac
}

# Prints the test file paths --changed runs. One note per rule hit goes to stderr.
test_file_paths() {
    local paths rule glob rest group label hits f tests names
    paths="$(changed_paths)"
    printf '%s\n' "$paths" | grep -E '^app/src/test/java/.*Test\.kt$' || true
    # Unedited tests of edited classes (tools/related_tests.py notes each hit on stderr).
    printf '%s\n' "$paths" | python3 tools/related_tests.py
    for rule in "${EXTRA_TEST_RULES[@]}"; do
        glob="${rule%%|*}"
        rest="${rule#*|}"
        group="${rest%%|*}"
        label="${rest#*|}"
        hits=""
        while IFS= read -r f; do
            # shellcheck disable=SC2254
            case "$f" in
                $glob) hits="${hits:+$hits }$f" ;;
            esac
        done <<<"$paths"
        [[ -n "$hits" ]] || continue
        tests="$(extra_test_files "$group" | grep -E '^app/src/test/java/.*Test\.kt$' || true)"
        names="$(printf '%s\n' "$tests" | sed -e 's|.*/||' -e 's|\.kt$||' | paste -sd, -)"
        echo "extra tests: $label changed ($hits) -> added $names" >&2
        printf '%s\n' "$tests"
    done
}

# Gradle --tests pairs ("--tests" and the class name on separate lines) for --changed.
changed_test_args() {
    local f cls
    test_file_paths | sort -u | while IFS= read -r f; do
        [[ -f "$f" ]] || continue
        cls="${f#app/src/test/java/}"
        cls="${cls%.kt}"
        printf -- '--tests\n%s\n' "${cls//\//.}"
    done
}

# The classes --changed runs, simple names joined with ", ": the final list after the related and
# extra rules, so it can be matched with the "related tests:" notes and the count line (PRO-193).
class_names_from_args() {
    grep -v -x -e '--tests' | sed 's/.*\.//' | paste -sd, - | sed 's/,/, /g'
}

CORE_TESTS=(
    --tests "com.jestk.browser.ui.viewmodel.TabCoordinatorTest"
    --tests "com.jestk.browser.ui.viewmodel.BrowserViewModelTest"
    --tests "com.jestk.browser.engine.JestkWebChromeClientTest"
)

# On main after a merge, HEAD is the merge base, so --changed without --base sees no changes.
# Only a warning: the run goes on as before (PRO-297).
warn_if_main_without_base() {
    [[ -z "$BASE" ]] || return 0
    [[ "$(git merge-base HEAD main 2>/dev/null || echo HEAD)" == "$(git rev-parse HEAD)" ]] || return 0
    [[ -z "$(git status --porcelain)" ]] || return 0
    echo "warning: HEAD is the merge base with main and the tree is clean, so --changed sees no branch changes; after git merge --ff-only run --changed --base ORIG_HEAD" >&2
}
if [[ "$MODE" == --changed ]]; then warn_if_main_without_base; fi

# Prints the --tests filter that --changed would run, and exits without running anything.
if [[ "$MODE" == --changed && $DRY_RUN -eq 1 ]]; then
    dry_list="$(changed_test_args | paste - - | sed 's/\t/ /')"
    if [[ -z "$dry_list" ]]; then
        echo "(no changed test classes: --changed would run the core set)"
    else
        echo "$dry_list"
        echo "classes ($(printf '%s\n' "$dry_list" | wc -l | tr -d ' ')): $(printf '%s\n' "$dry_list" | tr ' ' '\n' | class_names_from_args)"
    fi
    if [[ $UI -eq 1 ]]; then echo "ui: $(printf '%s\n' "${UI_TESTS[@]}" | class_names_from_args)"; fi
    lint_why="$(changed_lint_reason)"
    if [[ -n "$lint_why" ]]; then echo "lint: would run ($lint_why)"; else echo "lint: skipped"; fi
    exit 0
fi

# shellcheck source=tools/ensure_worktree_files.sh
source "$ROOT/tools/ensure_worktree_files.sh"
ensure_worktree_files "$ROOT"

echo "==> Checking architectural invariants..."
python3 tools/check_invariants.py

echo "==> Checking that the ad-block list matches tools/filterlists..."
python3 tools/build_adblock_list.py --check

echo "==> Checking that the bundled filter lists match tools/filterlists/lists.json..."
python3 tools/update_filterlists.py --check

echo "==> Checking the ad-block redirect resources..."
python3 tools/build_adblock_resources.py --check

echo "==> Self-testing the ad-block fixture server..."
python3 tools/fixture_server.py --self-test 2>/dev/null

# Every git-tracked Python test under tools/ (a new test file is picked up without editing this).
echo "==> Running the Python tool tests (tools/**/*_test.py)..."
py_status=0
while IFS= read -r py_test; do
    py_out=$(python3 "$py_test" 2>&1) || { echo "$py_out"; echo "FAIL $py_test"; py_status=1; }
done < <(git ls-files ':(glob)tools/**/*_test.py')
# Every git-tracked shell test under tools/ (install_stamp, launch_orchestrator).
echo "==> Running the shell tool tests (tools/**/*_test.sh)..."
while IFS= read -r sh_test; do
    sh_out=$(bash "$sh_test" 2>&1) || { echo "$sh_out"; echo "FAIL $sh_test"; py_status=1; }
done < <(git ls-files ':(glob)tools/**/*_test.sh')
# Node tests of the CDP helpers (node --test; PRO-186). A missing node skips them with a note.
if command -v node >/dev/null 2>&1; then
    echo "==> Running the Node tool tests (tools/**/*_test.mjs)..."
    while IFS= read -r mjs_test; do
        mjs_out=$(node --test "$mjs_test" 2>&1) || { echo "$mjs_out"; echo "FAIL $mjs_test"; py_status=1; }
    done < <(git ls-files ':(glob)tools/**/*_test.mjs')
else
    echo "==> Skipping the Node tool tests: node is not installed"
fi
if [[ $py_status -ne 0 ]]; then
    echo "==> Python tool tests FAILED"
    exit 1
fi

if command -v node >/dev/null 2>&1; then
    echo "==> Checking the uBO scriptlet bundle..."
    node tools/build_scriptlets.mjs --check
    node_out=$(node --test --test-reporter=tap tools/build_scriptlets.test.mjs tools/procedural_runner.test.mjs tools/content_bootstrap_blob.test.mjs 2>&1) || { echo "$node_out"; exit 1; }
    echo "$node_out" | grep -E "^# (tests|pass|fail)"
else
    echo "==> node not found: skipping the scriptlet bundle check"
fi

# shellcheck source=tools/quiet_unless_failed.sh
source "$ROOT/tools/quiet_unless_failed.sh"

# Gradle output stays quiet on a pass; test_summary.py prints the totals and failures from the XML.
started=$(date +%s)
status=0
# shellcheck source=tools/gradle_lock.sh
source "$ROOT/tools/gradle_lock.sh"
gradle_lock ${ORIG_ARGS[@]+"${ORIG_ARGS[@]}"}

# LOW_MEM=1 compiles in-process when the Kotlin daemon runs out of memory (parallel worktrees).
LOW_MEM_ARGS=()
if [[ "${LOW_MEM:-}" == "1" ]]; then
  LOW_MEM_ARGS=(-Pkotlin.compiler.execution.strategy=in-process -Pkotlin.daemon.jvmargs=-Xmx3g --max-workers=2)
fi
run_tests() { quiet_unless_failed run_with_timeout ./gradlew -q testDebugUnitTest ${LOW_MEM_ARGS[@]+"${LOW_MEM_ARGS[@]}"} "$@"; }

test_args=()
case "$MODE" in
    --all)
        echo "==> Running full test suite (testDebugUnitTest)..."
        ;;
    --changed)
        # The core set is fixed, so a new test class runs only here or with --all.
        changed=()
        while IFS= read -r line; do changed+=("$line"); done < <(changed_test_args)
        if [[ ${#changed[@]} -eq 0 ]]; then
            echo "==> No changed test classes; running the core coordination & engine tests..."
            test_args=("${CORE_TESTS[@]}")
        else
            echo "==> Running the $(( ${#changed[@]} / 2 )) test classes changed on this branch..."
            echo "    classes: $(printf '%s\n' "${changed[@]}" | class_names_from_args)"
            test_args=("${changed[@]}")
        fi
        if [[ $UI -eq 1 ]]; then
            echo "    plus the UI & preview tests (--ui)"
            test_args+=("${UI_TESTS[@]}")
        fi
        ;;
    --ui)
        echo "==> Running UI & preview tests (BottomBar, Dock, Dialogs)..."
        test_args=("${UI_TESTS[@]}")
        ;;
    *)
        echo "==> Running core coordination & engine unit tests (new test classes: --changed)..."
        test_args=("${CORE_TESTS[@]}")
        ;;
esac
run_tests ${test_args[@]+"${test_args[@]}"} || status=$?

python3 tools/test_summary.py "$started"
if [[ $status -ne 0 ]]; then
    # Linkage errors (NoSuchMethodError/NoSuchFieldError, NoClassDefFoundError for app classes) mean
    # stale incremental test classes, not a real failure: drop their compiled output and rerun the
    # same selection once. A second failure is reported as it is.
    stale_rc=0
    python3 tools/test_summary.py "$started" --stale-check || stale_rc=$?
    if [[ $stale_rc -eq 3 ]]; then
        echo "==> Stale incremental test classes (linkage errors); cleaning and rerunning once"
        rm -rf app/build/tmp/kotlin-classes/debugUnitTest app/build/kotlin/compileDebugUnitTestKotlin
        started=$(date +%s)
        status=0
        run_tests ${test_args[@]+"${test_args[@]}"} || status=$?
        python3 tools/test_summary.py "$started"
    fi
fi
if [[ $status -ne 0 ]]; then
    echo "==> Tests FAILED"
    exit "$status"
fi
# Android Lint, the same task the pre-push hook runs. --all always lints; --changed lints when a
# changed path can change its result. Runs only after the tests passed.
lint_why=""
case "$MODE" in
    --all) lint_why="full run" ;;
    --changed) lint_why="$(changed_lint_reason)" ;;
esac
if [[ -n "$lint_why" ]]; then
    run_lint() { quiet_unless_failed run_with_timeout ./gradlew -q :app:lintDebug ${LOW_MEM_ARGS[@]+"${LOW_MEM_ARGS[@]}"}; }
    echo "==> Running Android Lint ($lint_why)..."
    lint_status=0
    run_lint || lint_status=$?
    if [[ $lint_status -ne 0 ]]; then
        echo "==> Lint: FAILED (see app/build/reports/lint-results-debug.xml)"
        exit "$lint_status"
    fi
    echo "==> Lint: OK"
fi
echo "==> All checks passed!"
