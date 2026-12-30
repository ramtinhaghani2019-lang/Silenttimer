#!/usr/bin/env bash
# Disposable emulator and throwaway keys only. Run after the regular regression upgrade.
set -euo pipefail
cd "$(dirname "$0")/.."
prev=$(realpath "$1")
expected="$2"
case "$expected" in 297|298|299|300|302|304|305|307|308|309|310|311|312|314) ;; *) exit 1;; esac
test "${UPGRADE_EVIDENCE_DIR:-}" = "upgrade-evidence/$expected"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
export NEXA_PILOT_PASSWORD=$(openssl rand -hex 24)
pkg=com.example.silenttimer.pilot
log="$UPGRADE_EVIDENCE_DIR/pilot.txt"
build_pilot(){ gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true assembleRelease; }
unsigned=app/build/outputs/apk/release/app-release-unsigned.apk
# Build genuine verified prior source unchanged; predecessor already supports Pilot isolation.
(cd "$prev"; build_pilot)
build_pilot
pilot_tool(){ python3 tools/pilot_sign.py "$@"; }
pilot_tool init --home "$tmp/one" | tee "$log"
pilot_tool init --home "$tmp/two" >> "$log"
oldhash=$(sha256sum "$prev/$unsigned"|cut -d' ' -f1)
newhash=$(sha256sum "$unsigned"|cut -d' ' -f1)
pilot_tool sign --home "$tmp/one" --apk "$prev/$unsigned" --sha256 "$oldhash" --first --out "$tmp/old.apk" | tee -a "$log"
adb install "$tmp/old.apk" | tee -a "$log"
adb shell dumpsys package "$pkg" | grep "versionCode=$expected " >> "$log"
adb shell pm path com.example.silenttimer.regression | grep '^package:' >> "$log"
adb shell pm grant "$pkg" android.permission.READ_CONTACTS
adb shell dumpsys package "$pkg" | grep 'android.permission.READ_CONTACTS: granted=true' >> "$log"
sign_next(){ pilot_tool sign --apk "$unsigned" --sha256 "$newhash" --previous "$tmp/old.apk" "$@"; }
if sign_next --home "$tmp/two" --out "$tmp/wrong.apk" > "$tmp/error" 2>&1; then exit 1; fi
grep -F 'Pilot certificate mismatch' "$tmp/error" >> "$log"
test ! -e "$tmp/wrong.apk"
sign_next --home "$tmp/one" --out "$tmp/next.apk" | tee -a "$log"
adb install -r "$tmp/next.apk" | tee -a "$log"
adb shell dumpsys package "$pkg" | grep 'versionCode=315 ' >> "$log"
adb shell dumpsys package "$pkg" | grep 'android.permission.READ_CONTACTS: granted=true' >> "$log"
adb shell pm revoke "$pkg" android.permission.READ_CONTACTS
adb shell pm path com.example.silenttimer.regression | grep '^package:' >> "$log"
echo 'PASS pilot coexistence, wrong-key rejection, retained synthetic permission and version upgrade' | tee -a "$log"
