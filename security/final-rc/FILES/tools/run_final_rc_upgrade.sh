#!/usr/bin/env bash
# Run only on a disposable Android emulator, never a user's live device.
set -euo pipefail
cd "$(dirname "$0")/.."
previous="$(realpath "$1")"
dest="app/src/androidTest/java/com/example/silenttimer/FinalRCUpgradeFixture.java"
cp tools/final_rc_upgrade/FinalRCUpgradeFixture.java "$dest"
cp tools/final_rc_upgrade/FinalRCUpgradeFixture.java "$previous/$dest"
(cd "$previous" && gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleDebug assembleDebugAndroidTest)
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleRelease assembleDebugAndroidTest
mkdir -p upgrade-evidence
oldapk="app/build/outputs/apk/debug/app-debug.apk"
apk="app/build/outputs/apk/release/app-release.apk"
testapk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
signer="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$signer" verify --print-certs "$previous/$oldapk" > upgrade-evidence/old-signer.txt
"$signer" verify --print-certs "$apk" > upgrade-evidence/new-signer.txt
diff <(grep 'certificate SHA-256 digest:' upgrade-evidence/old-signer.txt) <(grep 'certificate SHA-256 digest:' upgrade-evidence/new-signer.txt)
"$aapt" dump badging "$previous/$oldapk" > upgrade-evidence/old-badging.txt
"$aapt" dump badging "$apk" > upgrade-evidence/new-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='245'" upgrade-evidence/old-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='246'" upgrade-evidence/new-badging.txt
! grep -F "application-debuggable" upgrade-evidence/new-badging.txt
adb shell getprop ro.build.version.sdk | tee upgrade-evidence/api.txt
adb install -r "$previous/$oldapk" | tee upgrade-evidence/install-old.txt
adb install -r "$previous/$testapk" | tee upgrade-evidence/install-old-test.txt
adb shell am instrument -w -e class com.example.silenttimer.FinalRCUpgradeFixture#seedOnBuild245 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/seed.txt
grep -F 'OK (1 test)' upgrade-evidence/seed.txt
adb shell am force-stop com.example.silenttimer.regression
adb install -r "$apk" | tee upgrade-evidence/install-new.txt
adb install -r "$testapk" | tee upgrade-evidence/install-new-test.txt
adb shell am instrument -w -e class com.example.silenttimer.FinalRCUpgradeFixture#readAfterBuild246 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/verify.txt
grep -F 'OK (1 test)' upgrade-evidence/verify.txt
echo 'PASS in-place install + same signing certificate + synthetic PIN, recovery, Keystore Vault, reminders, preferences, media and limiter preserved' | tee upgrade-evidence/result.txt
