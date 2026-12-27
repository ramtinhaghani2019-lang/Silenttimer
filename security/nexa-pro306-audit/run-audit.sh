#!/usr/bin/env bash
set -euo pipefail
test "$GITHUB_ACTIONS" = true
mkdir -p release-readiness-proof
serial="$(adb devices | awk '$2=="device" {print $1}')"
test "$serial" = emulator-5554
test "$(adb -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" = 1
if adb -s "$serial" shell pm path com.example.silenttimer.regression | grep -q '^package:'; then exit 1; fi
if [ "$AUDIT_PROFILE" != cohort ]; then
  adb -s "$serial" shell wm size "$AUDIT_DISPLAY_SIZE"
  adb -s "$serial" shell wm density 360
  adb -s "$serial" shell settings put system font_scale "$AUDIT_FONT_SCALE"
  test "$(adb -s "$serial" shell settings get system font_scale | tr -d '\r')" = "$AUDIT_FONT_SCALE"
fi
{
  echo "disposable GitHub Actions emulator: $serial"
  echo "profile: $AUDIT_PROFILE"
  adb -s "$serial" shell wm size
  adb -s "$serial" shell wm density
  adb -s "$serial" shell settings get system font_scale
  adb -s "$serial" shell getprop ro.build.version.sdk
} > release-readiness-proof/device-config.txt
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleDebug assembleDebugAndroidTest
adb -s "$serial" install app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if [ "$AUDIT_PROFILE" = cohort ]; then
  class=com.example.silenttimer.NexaLegacyCohortAuditTest
  report=legacy-cohort-audit.json
  validator=validate_cohort.py
else
  class=com.example.silenttimer.NexaAdaptiveReleaseAuditTest
  report=adaptive-release-audit.json
  validator=validate_adaptive.py
fi
set +e
adb -s "$serial" shell am instrument -w -e class "$class" -e nexa_profile "$AUDIT_PROFILE" com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner > release-readiness-proof/result.txt
result=$?
set -e
adb -s "$serial" exec-out run-as com.example.silenttimer.regression cat "cache/$report" > "release-readiness-proof/$report" || true
cat release-readiness-proof/result.txt
test "$result" = 0
grep -F 'OK (1 test)' release-readiness-proof/result.txt
! grep -F 'FAILURES!!!' release-readiness-proof/result.txt
test -s "release-readiness-proof/$report"
python3 "../security/nexa-pro306-audit/$validator" release-readiness-proof
