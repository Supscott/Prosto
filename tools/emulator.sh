#!/usr/bin/env bash
# The check emulator: AVD light34wv, the light AOSP Android 34 image with the phone's Google WebView.
#
#   tools/emulator.sh start      boot it without a window and wait until it is ready
#   tools/emulator.sh stop       shut it down
#   tools/emulator.sh webview    copy the connected phone's WebView to the running emulator
#
# The AOSP image allows only its own com.android.webview (113, never updated). `webview` adds a
# resource overlay to /product that also allows com.google.android.webview, as Google's images do,
# then installs the phone's APK. /product changes are visible only with -writable-system, so always
# start the emulator here. No snapshots: a cold boot takes about 16 s, and a stale one hung it.
set -euo pipefail

AVD=light34wv
PORT=5580
EMU="emulator-$PORT"
PKG=com.google.android.webview
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
LOG="${TMPDIR:-/tmp}/prosto-emulator.log"

die() { echo "emulator.sh: $*" >&2; exit 1; }
emu() { adb -s "$EMU" "$@"; }
running() { pgrep -f "qemu-system.* -avd $AVD( |\$)" >/dev/null; }
provider() { emu shell dumpsys webviewupdate | tr -d '\r' | sed -n 's/.*Current WebView package (name, version): //p'; }

wait_boot() {
    local i
    for ((i = 0; i < 90; i++)); do
        [[ "$(emu shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]] && return 0
        running || die "the emulator exited; see $LOG"
        sleep 2
    done
    die "no boot in 180 s; see $LOG"
}

start() {
    if ! running; then
        nohup "$SDK/emulator/emulator" -avd "$AVD" -port "$PORT" -no-window -no-audio \
            -no-snapshot -writable-system >"$LOG" 2>&1 </dev/null &
        sleep 3
    fi
    wait_boot
    echo "$EMU is ready, WebView $(provider)"
}

stop() {
    running || { echo "not running"; return 0; }
    # A clean power-off keeps the last writes; emu kill is the fallback.
    emu shell reboot -p >/dev/null 2>&1 || true
    local i
    for ((i = 0; i < 30; i++)); do running || { echo "stopped"; return 0; }; sleep 1; done
    emu emu kill
}

reboot_emu() { emu reboot; sleep 5; wait_boot; }
remount() { emu root >/dev/null; sleep 3; emu wait-for-device; emu remount >/dev/null; }

install_overlay() {
    local dir="$1" bt platform
    bt="$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)"
    platform="$(find "$SDK/platforms" -mindepth 1 -maxdepth 1 -name 'android-3*' | sort -V | tail -1)/android.jar"
    mkdir -p "$dir/res/xml"
    cat >"$dir/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.prosto.emulator.webviewoverlay">
  <uses-sdk android:minSdkVersion="28" android:targetSdkVersion="28"/>
  <application android:hasCode="false"/>
  <overlay android:targetPackage="android" android:isStatic="true" android:priority="999"/>
</manifest>
XML
    cat >"$dir/res/xml/config_webview_packages.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<webviewproviders>
  <webviewprovider description="Google WebView" packageName="com.google.android.webview" availableByDefault="true"/>
  <webviewprovider description="AOSP WebView" packageName="com.android.webview" availableByDefault="true"/>
</webviewproviders>
XML
    "$bt/aapt2" compile --dir "$dir/res" -o "$dir/res.zip"
    "$bt/aapt2" link -I "$platform" --manifest "$dir/AndroidManifest.xml" -o "$dir/unsigned.apk" "$dir/res.zip"
    "$bt/zipalign" -f 4 "$dir/unsigned.apk" "$dir/aligned.apk"
    "$bt/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
        --out "$dir/WebViewProviderOverlay.apk" "$dir/aligned.apk"
    # The first remount turns verity off, which takes effect after a reboot.
    remount; reboot_emu; remount
    local target=/product/overlay/WebViewProviderOverlay
    emu shell mkdir -p "$target"
    emu push "$dir/WebViewProviderOverlay.apk" "$target/" >/dev/null
    emu shell "chmod 755 $target && chmod 644 $target/WebViewProviderOverlay.apk"
    reboot_emu
}

webview() {
    local phone path tmp
    running || die "start the emulator first"
    phone="$(adb devices | awk -F'\t' '$2 == "device" && $1 !~ /^emulator-/ {print $1; exit}')"
    [[ -n "$phone" ]] || die "connect the phone: its WebView is the source"
    path="$(adb -s "$phone" shell pm path "$PKG" | tr -d '\r' | sed 's/^package://')"
    # One path means one self-contained APK; a split or Trichrome build cannot be copied this way.
    [[ -n "$path" && "$path" != *$'\n'* ]] || die "the phone's WebView is not a single APK: $path"
    tmp="$(mktemp -d)"
    # shellcheck disable=SC2064
    trap "rm -rf '$tmp'" EXIT
    adb -s "$phone" pull "$path" "$tmp/webview.apk"
    if ! emu shell dumpsys webviewupdate | grep -q "$PKG"; then install_overlay "$tmp/overlay"; fi
    emu install -r "$tmp/webview.apk"
    emu shell cmd webviewupdate set-webview-implementation "$PKG"
    sleep 2
    echo "WebView is now $(provider)"
    [[ "$(provider)" == "($PKG,"* ]] || die "the emulator did not switch to $PKG"
}

case "${1:-}" in
    start | stop | webview) "$1" ;;
    *) sed -n '2,6p' "$0" | sed 's/^# \{0,1\}//'; exit 1 ;;
esac
