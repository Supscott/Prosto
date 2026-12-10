#!/usr/bin/env bash
# Tests the adb time limit (tools/lib/device_adb.sh, PRO-407) and what tools/device.sh does with it, with a
# fake adb first on PATH: no phone. A call with no answer is stopped at its limit (exit 124, one message);
# no device, or no answer to get-state, exits 4 with one BLOCKED line within 15 s; start fails with a message
# when adb gives no answer; a uiautomator dump stopped at its limit also kills the phone-side uiautomator.
# Run: tools/device_adb_test.sh. Prints one line per check; exits 1 if any check fails.
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEVICE="$HERE/device.sh"
HELPER="$HERE/lib/device_adb.sh"
T="$(mktemp -d)"
trap 'rm -rf "$T"' EXIT
BIN="$T/bin"
LOG="$T/log"
mkdir -p "$BIN" "$T/state" "$T/shots"
: >"$LOG"
fails=0
OUT=""
ERR=""
RC=0
SECS=0

# The fake adb. $FAKE_MODE picks the call that hangs: "hang" every call, "hang_shell" every call but get-state,
# "uia_hang" exec-out only, "no_device" get-state with the usual error. A hang is one exec'd sleep, so the
# limit's kill stops all of it.
cat >"$BIN/adb" <<'FAKE_ADB'
#!/usr/bin/env bash
echo "$*" >>"$FAKE_LOG"
case "$FAKE_MODE" in
    no_device) if [[ "$1" == get-state ]]; then echo "error: no devices/emulators found" >&2; exit 1; fi ;;
    hang) exec sleep 60 ;;
    hang_shell) if [[ "$1" != get-state ]]; then exec sleep 60; fi ;;
    uia_hang) if [[ "$1" == exec-out ]]; then exec sleep 60; fi ;;
    # dock_hidden: a dump of the app with only page content (no native node); clear: two nodes named "Clear".
    dock_hidden) if [[ "$1" == exec-out ]]; then
        echo '<hierarchy rotation="0"><node package="com.jestk.browser.debug" bounds="[0,0][1080,2400]"><node class="android.webkit.WebView" bounds="[0,0][1080,2400]" /></node></hierarchy>'
        exit 0; fi ;;
    clear) if [[ "$1" == exec-out ]]; then
        echo '<hierarchy rotation="0"><node package="com.jestk.browser.debug" bounds="[0,0][1080,2400]"><node text="Clear" bounds="[100,300][400,380]" /><node text="Clear History" content-desc="Clear" bounds="[100,500][900,600]" /></node></hierarchy>'
        exit 0; fi ;;
esac
exit 0
FAKE_ADB
chmod +x "$BIN/adb"

check() { # check <name> <condition run by eval>
    local name="$1"
    shift
    if eval "$*"; then
        echo "ok   $name"
    else
        echo "FAIL $name"
        fails=$((fails + 1))
    fi
}

# run <mode> <ADB_LIMIT or empty> <PROSTO_UIA_LIMIT or empty> <device.sh args...>: sets RC, OUT, ERR and SECS.
run() {
    local mode="$1" limit="$2" uia="$3" start=$SECONDS
    shift 3
    RC=0
    OUT="$(env ADB_LIMIT="$limit" PROSTO_UIA_LIMIT="$uia" PATH="$BIN:$PATH" FAKE_MODE="$mode" FAKE_LOG="$LOG" \
        PROSTO_STATE_DIR="$T/state" PROSTO_SHOT_DIR="$T/shots" "$DEVICE" "$@" 2>"$T/err")" || RC=$?
    ERR="$(cat "$T/err")"
    SECS=$((SECONDS - start))
}

# 1. The helper alone: a call with no answer is stopped at its limit and returns 124 with one message.
helper_start=$SECONDS
helper_rc=0
helper_out="$(env PATH="$BIN:$PATH" FAKE_MODE=hang FAKE_LOG="$LOG" ADB_LIMIT=1 \
    bash -c 'source "$1"; adb shell true' _ "$HELPER" 2>&1)" || helper_rc=$?
helper_secs=$((SECONDS - helper_start))
check "a call with no answer returns 124 at its limit" '[[ $helper_rc -eq 124 && $helper_secs -le 4 ]]'
check "the stopped call names its limit" '[[ "$helper_out" == *"no answer in 1 s"* ]]'

# 2. No device: one BLOCKED line and exit 4, at once.
run no_device "" "" ui
check "no device exits 4 with one BLOCKED line" '[[ $RC -eq 4 && $(printf "%s\n" "$ERR" | grep -c "^BLOCKED: no device") -eq 1 ]]'

# 3. adb gives no answer to get-state: the same BLOCKED line, within 15 s (get-state has a 10 s limit).
run hang "" "" ui
check "no answer to get-state exits 4 with one BLOCKED line within 15 s" \
    '[[ $RC -eq 4 && $SECS -le 15 && $(printf "%s\n" "$ERR" | grep -c "^BLOCKED: no device") -eq 1 ]]'

# 4. start: a monkey call that gets no answer fails with a message and exit 1 (it used to exit 255 silently).
run hang_shell 2 "" start
check "start with no answer exits 1 with a message within 8 s" \
    '[[ $RC -eq 1 && $SECS -le 8 && "$ERR" == *"start: "*"was not started"* && "$ERR" == *"no answer in 2 s"* ]]'

# 5. A uiautomator dump past its limit is stopped, and the phone-side uiautomator is killed (PRO-407).
: >"$LOG"
run uia_hang "" 1 ui
check "a dump past PROSTO_UIA_LIMIT exits 1 naming the limit within 10 s" \
    '[[ $RC -eq 1 && $SECS -le 10 && "$ERR" == *"did not finish in 1 s"* ]]'
check "the stopped dump kills the phone-side uiautomator" 'grep -q -F "shell pkill -f uiautomator" "$LOG"'

# 6. ui --native with the dock hidden: one dump, exit 1 at once with the dock message (no retry).
: >"$LOG"
run dock_hidden "" "" ui --native
check "ui --native with the dock hidden exits 1 at once, naming the dock" \
    '[[ $RC -eq 1 && $SECS -le 5 && "$ERR" == *"the dock is hidden"* && $(grep -c "exec-out" "$LOG") -eq 1 ]]'

# 7. tapui: an ambiguous label taps nothing and lists the candidates; --desc picks the content-desc node.
: >"$LOG"
run clear "" "" tapui Clear
check "tapui on an ambiguous label exits 1, lists both, taps nothing" \
    '[[ $RC -eq 1 && "$ERR" == *"Clear History | Clear | [100,500][900,600]"* && "$ERR" == *"matches more than one node"* ]] && ! grep -q "input tap" "$LOG"'
run clear "" "" tapui --desc Clear
check "tapui --desc taps the content-desc node's centre" \
    '[[ $RC -eq 0 ]] && grep -q -F "shell input tap 500 550" "$LOG"'

echo
if [[ $fails -eq 0 ]]; then
    echo "all device adb checks passed"
    exit 0
fi
echo "$fails device adb check(s) failed"
exit 1
