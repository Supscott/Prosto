#!/usr/bin/env bash
# The fastest look at the debug app: Google's Android CLI `apksim` runs the APK on the Mac, no emulator
# and no boot (first frame in about a second), with Chromium WebView 145.
#
#   tools/apksim.sh start [--window]   run the APK (default: app/build/outputs/apk/debug, or $APK);
#                                      headless unless --window; waits until it answers
#   tools/apksim.sh open URL           deliver a VIEW intent to the running app
#   tools/apksim.sh shot FILE.png      PNG of the app's display
#   tools/apksim.sh check              scan the log for a crash or ANR; exit 1 when there is one
#   tools/apksim.sh stop               quit the app and the engine
#
# Limits: no devtools socket (so no device.sh js or CDP), the UA says Android 10, no Play services or
# camera, not the phone's WebView. It does not replace tools/emulator.sh, the phone or tools/smoke.sh:
# use it for layout, page rendering and a quick crash look. The first run downloads a 277 MB pack.
set -euo pipefail

PKG=com.jestk.browser.debug
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="${APK:-$ROOT/app/build/outputs/apk/debug/app-debug.apk}"
LOG="${TMPDIR:-/tmp}/prosto-apksim.log"
export ANDROID_CLI_APKSIM=1

die() { echo "apksim.sh: $*" >&2; exit 1; }
sim() { android apksim -- "$@"; }
running() { pgrep -f "apksim_engine.* --run=$PKG" >/dev/null; }

start() {
    local mode=--headless
    [[ "${1:-}" == --window ]] && mode=--window
    command -v android >/dev/null || die "no android CLI: https://developer.android.com/tools/agents/android-cli/download"
    [[ -f "$APK" ]] || die "no $APK: tools/gradle_lock.sh ./gradlew assembleDebug"
    running && die "already running: tools/apksim.sh stop first"
    nohup android apksim -- "$APK" --profile phone "$mode" >"$LOG" 2>&1 </dev/null &
    local i
    for ((i = 0; i < 150; i++)); do
        sim ctl "$PKG" ping >/dev/null 2>&1 && { echo "$PKG is up"; return 0; }
        pgrep -f "android.* apksim" >/dev/null || die "exited at start; see $LOG"
        sleep 2
    done
    die "no answer in 300 s; see $LOG"
}

check() {
    if grep -E 'FATAL EXCEPTION|Fatal signal|ANR in ' "$LOG"; then
        return 1
    fi
    echo "no crash or ANR in $LOG"
}

stop() {
    running || { echo "not running"; return 0; }
    sim ctl "$PKG" quit >/dev/null 2>&1 || true
    local i
    for ((i = 0; i < 15; i++)); do running || { echo "stopped"; return 0; }; sleep 1; done
    pkill -f "apksim_engine.* --run=$PKG" || true
}

cmd="${1:-}"
[[ $# -gt 0 ]] && shift
case "$cmd" in
    start) start "$@" ;;
    open) [[ $# -eq 1 ]] || die "usage: open URL"; sim am start -a android.intent.action.VIEW -d "$1" "$PKG" ;;
    shot) [[ $# -eq 1 ]] || die "usage: shot FILE.png"; sim screenshot "$1" ;;
    check) check ;;
    stop) stop ;;
    *) sed -n '2,/^set /p' "$0" | sed '$d;s/^# \{0,1\}//'; exit 2 ;;
esac
