#!/usr/bin/env bash
set -euo pipefail
test "$GITHUB_ACTIONS" = true
mkdir -p appearance-proof
serial="$(adb devices | awk '$2=="device" {print $1}')"
test "$serial" = emulator-5554
test "$(adb -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" = 1
if adb -s "$serial" shell pm path com.example.silenttimer.regression | grep -q '^package:'; then exit 1; fi
{
  echo "Disposable GitHub Actions emulator: $serial"
  echo "profile: $APPEARANCE_PROFILE"
  adb -s "$serial" shell wm size
  adb -s "$serial" shell wm density
  adb -s "$serial" shell settings get system font_scale
  adb -s "$serial" shell getprop ro.build.version.sdk
} > appearance-proof/device-config.txt
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleDebug assembleDebugAndroidTest
adb -s "$serial" install app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
case "$APPEARANCE_PROFILE" in
 settings) method=actualSettingsAppearanceDraftsAndSixPresets; report=appearance-settings.json;;
 home) method=actualHomeReturnsFromSettingsWithSelectorsGone; report=appearance-home.json;;
 *) exit 1;;
esac
set +e
adb -s "$serial" shell am instrument -w -e class "com.example.silenttimer.NexaAppearanceSettingsAuditTest#$method" com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner > appearance-proof/result.txt
result=$?
set -e
adb -s "$serial" exec-out run-as com.example.silenttimer.regression cat "cache/$report" > "appearance-proof/$report" || true
cat appearance-proof/result.txt
test "$result" = 0
grep -F 'OK (1 test)' appearance-proof/result.txt
! grep -F 'FAILURES!!!' appearance-proof/result.txt
test -s "appearance-proof/$report"
python3 ../security/nexa-pro315-qa/validate_appearance.py appearance-proof "$APPEARANCE_PROFILE"
