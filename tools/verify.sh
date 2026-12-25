#!/usr/bin/env bash
set -euo pipefail

# Two runs:
#   tools/verify.sh          once, when a task is done: invariants and the checks of what changed
#                            (against --base <rev>, else the merge base with main). No Lint.
#   tools/verify.sh --all    before a release: every check, every unit test, Lint.
#   --dry-run                print what the default run would select.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# Names the failing step on a non-zero exit (PRO-443): set -e can stop the script with no message,
# and a run piped into tail then looked like a pass. ERR gives the command and its line; EXIT covers
# the explicit exits, which print their own message first. A passing run prints nothing here.
FAIL_NOTED=0
trap 'FAIL_NOTED=1; echo "==> FAILED (line $LINENO: $BASH_COMMAND)" >&2' ERR
trap 'rc=$?; if [[ $rc -ne 0 && $FAIL_NOTED -eq 0 ]]; then echo "==> FAILED (exit $rc)" >&2; fi' EXIT

# Unknown arguments are ignored, so the older --changed and --ui in ticket notes mean the default run.
ORIG_ARGS=("$@")
MODE=""
BASE=""
DRY_RUN=0
while [[ $# -gt 0 ]]; do
    case "$1" in
        --all) MODE=--all ;;
        --dry-run) DRY_RUN=1 ;;
        --base)
            if [[ -z "${2:-}" ]]; then echo "verify.sh: --base needs a revision" >&2; exit 1; fi
            BASE="$2"
            shift
            ;;
    esac
    shift
done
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

# True when a changed path matches one of the globs.
any_changed() {
    local f glob
    while IFS= read -r f; do
        for glob in "$@"; do
            # shellcheck disable=SC2254
            case "$f" in $glob) return 0 ;; esac
        done
    done < <(changed_paths)
    return 1
}

# Inputs of the generated ad-block assets, the injected scripts and their Node tests.
assets_changed() {
    [[ "$MODE" == --all ]] || any_changed 'app/src/main/assets/*' 'tools/filterlists/*' 'tools/build_*' \
        'tools/update_filterlists.py' 'tools/*.test.mjs'
}
# What the native engine's Rust tests read: its sources, the lists, the resources and the scriptlet stubs.
native_changed() {
    [[ "$MODE" == --all ]] || any_changed 'native/adblock-jni/*' 'tools/filterlists/*' 'tools/fixtures/adblock/*' \
        'app/src/main/assets/filters/*' 'app/src/main/assets/adblock/*'
}
# The phone guard keeps device.sh off the user's own install.
device_tool_changed() {
    [[ "$MODE" == --all ]] || any_changed 'tools/device.sh' 'tools/device_*' 'tools/lib/*'
}
# App code or build files that must still compile when no test class is selected.
app_changed() { any_changed 'app/src/main/*' 'app/src/debug/*' '*.gradle.kts' 'gradle/*'; }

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

# Gradle --tests pairs ("--tests" and the class name on separate lines).
changed_test_args() {
    local f cls edited
    edited="$(changed_paths)"
    test_file_paths | sort -u | while IFS= read -r f; do
        [[ -f "$f" ]] || continue
        # A preview class with no assert only renders PNGs: run it when it was edited, or with --all.
        if [[ "$f" == *PreviewTest.kt ]] && ! grep -q assert "$f" && ! grep -qxF "$f" <<<"$edited"; then
            continue
        fi
        cls="${f#app/src/test/java/}"
        cls="${cls%.kt}"
        printf -- '--tests\n%s\n' "${cls//\//.}"
    done
}

# Simple class names joined with ", ", to match with the "related tests:" notes (PRO-193).
class_names_from_args() {
    grep -v -x -e '--tests' | sed 's/.*\.//' | paste -sd, - | sed 's/,/, /g'
}

# On main after a merge, HEAD is the merge base, so the default run sees no changes (PRO-297).
warn_if_main_without_base() {
    [[ -z "$BASE" ]] || return 0
    [[ "$(git merge-base HEAD main 2>/dev/null || echo HEAD)" == "$(git rev-parse HEAD)" ]] || return 0
    [[ -z "$(git status --porcelain)" ]] || return 0
    echo "warning: HEAD is the merge base with main and the tree is clean, so there is nothing to compare; after a merge run tools/verify.sh --base ORIG_HEAD" >&2
}
if [[ -z "$MODE" ]]; then warn_if_main_without_base; fi

# Prints what the default run would do, and exits without running anything.
if [[ -z "$MODE" && $DRY_RUN -eq 1 ]]; then
    dry_list="$(changed_test_args | paste - - | sed 's/\t/ /')"
    if [[ -n "$dry_list" ]]; then
        echo "$dry_list"
        echo "classes ($(printf '%s\n' "$dry_list" | wc -l | tr -d ' ')): $(printf '%s\n' "$dry_list" | tr ' ' '\n' | class_names_from_args)"
    elif app_changed; then
        echo "(no related test classes: compile only)"
    else
        echo "(no related test classes: no Gradle run)"
    fi
    if assets_changed; then echo "assets: generator checks and Node tests"; fi
    if native_changed; then echo "native: cargo test"; fi
    if device_tool_changed; then echo "device: tools/device_guard_test.sh"; fi
    exit 0
fi

# shellcheck source=tools/ensure_worktree_files.sh
source "$ROOT/tools/ensure_worktree_files.sh"
ensure_worktree_files "$ROOT"

echo "==> Checking architectural invariants..."
python3 tools/check_invariants.py
if [[ "$MODE" == --all ]] || any_changed 'tools/invariants_*'; then
    for inv_test in tools/invariants_*_test.py; do
        inv_out=$(python3 "$inv_test" 2>&1) || { echo "$inv_out"; exit 1; }
    done
fi

if assets_changed; then
    echo "==> Checking the generated ad-block assets..."
    python3 tools/build_adblock_list.py --check
    python3 tools/update_filterlists.py --check
    python3 tools/build_adblock_resources.py --check
    if command -v node >/dev/null 2>&1; then
        echo "==> Checking the uBO scriptlet bundle and the injected scripts..."
        node tools/build_scriptlets.mjs --check
        node_out=$(node --test --test-reporter=tap tools/build_scriptlets.test.mjs tools/js_minify.test.mjs tools/procedural_runner.test.mjs tools/content_bootstrap_blob.test.mjs tools/content_bootstrap_orientation.test.mjs tools/collapse.test.mjs tools/builder_check.test.mjs 2>&1) || { echo "$node_out"; exit 1; }
        echo "$node_out" | grep -E "^# (tests|pass|fail)"
    else
        echo "==> node not found: skipping the scriptlet bundle check"
    fi
fi

if device_tool_changed; then
    echo "==> Testing the device.sh guard..."
    guard_out=$(bash tools/device_guard_test.sh 2>&1) || { echo "$guard_out"; exit 1; }
fi

# shellcheck source=tools/quiet_unless_failed.sh
source "$ROOT/tools/quiet_unless_failed.sh"

# Gradle output stays quiet on a pass; test_summary.py prints the totals and failures from the XML.
started=$(date +%s)
status=0
# shellcheck source=tools/gradle_lock.sh
source "$ROOT/tools/gradle_lock.sh"

# LOW_MEM=1 compiles in-process when the Kotlin daemon runs out of memory (parallel worktrees).
LOW_MEM_ARGS=()
if [[ "${LOW_MEM:-}" == "1" ]]; then
  LOW_MEM_ARGS=(-Pkotlin.compiler.execution.strategy=in-process -Pkotlin.daemon.jvmargs=-Xmx3g --max-workers=2)
fi
run_tests() { quiet_unless_failed run_with_timeout ./gradlew -q testDebugUnitTest ${LOW_MEM_ARGS[@]+"${LOW_MEM_ARGS[@]}"} "$@"; }

# A subshell, so that the build lock is held for this step only. cargo is looked for where
# tools/build_native.sh has it, and keeps its target folder: a second run compiles only what changed.
run_cargo_tests() (
    PATH="/opt/homebrew/opt/rustup/bin:$HOME/.cargo/bin:$PATH"
    if ! command -v cargo >/dev/null 2>&1; then
        echo "==> cargo not found: skipping the native engine tests"
        exit 0
    fi
    gradle_lock cargo test
    echo "==> Testing the native engine..."
    cd native/adblock-jni
    cargo_out=$(run_with_timeout cargo test --locked 2>&1) || { printf '%s\n' "$cargo_out" | tail -40; exit 1; }
    awk '/^test result: ok/ { passed += $4 } END { print "    " passed " passed" }' <<<"$cargo_out"
)
if native_changed; then
    run_cargo_tests
else
    echo "==> Native code, lists and stubs unchanged: skipping the native engine tests"
fi

test_args=()
if [[ "$MODE" != --all ]]; then
    while IFS= read -r line; do test_args+=("$line"); done < <(changed_test_args)
    if [[ ${#test_args[@]} -eq 0 ]] && ! app_changed; then
        echo "==> No related test classes, no app changes: no Gradle run."
        echo "==> All checks passed!"
        exit 0
    fi
fi
gradle_lock ${ORIG_ARGS[@]+"${ORIG_ARGS[@]}"}

if [[ "$MODE" == --all ]]; then
    echo "==> Running full test suite (testDebugUnitTest)..."
else
    if [[ ${#test_args[@]} -eq 0 ]]; then
        echo "==> No related test classes; compiling only..."
        quiet_unless_failed run_with_timeout ./gradlew -q :app:compileDebugKotlin ${LOW_MEM_ARGS[@]+"${LOW_MEM_ARGS[@]}"}
        echo "==> All checks passed!"
        exit 0
    fi
    echo "==> Running $(( ${#test_args[@]} / 2 )) related test classes..."
    echo "    classes: $(printf '%s\n' "${test_args[@]}" | class_names_from_args)"
fi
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
if [[ "$MODE" == --all ]]; then
    echo "==> Running Android Lint..."
    lint_status=0
    quiet_unless_failed run_with_timeout ./gradlew -q :app:lintDebug ${LOW_MEM_ARGS[@]+"${LOW_MEM_ARGS[@]}"} || lint_status=$?
    if [[ $lint_status -ne 0 ]]; then
        echo "==> Lint: FAILED (see app/build/reports/lint-results-debug.xml)"
        exit "$lint_status"
    fi
    echo "==> Lint: OK"
fi
echo "==> All checks passed!"
