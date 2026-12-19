#!/usr/bin/env bash
# Run only on a disposable Android emulator, never a user's live device.
set -euo pipefail
cd "$(dirname "$0")/.."
previous="$(realpath "$1")"
dest="app/src/androidTest/java/com/example/silenttimer/PhaseCUpgradeFixture.java"
cp tools/phase_c_upgrade/PhaseCUpgradeFixture.java "$dest"
cp tools/phase_c_upgrade/PhaseCUpgradeFixture.java "$previous/$dest"
(cd "$previous" && gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleDebug assembleDebugAndroidTest)
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleDebug assembleDebugAndroidTest
mkdir -p upgrade-evidence
apk="app/build/outputs/apk/debug/app-debug.apk"
testapk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
signer="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$signer" verify --print-certs "$previous/$apk" > upgrade-evidence/old-signer.txt
"$signer" verify --print-certs "$apk" > upgrade-evidence/new-signer.txt
diff <(grep 'certificate SHA-256 digest:' upgrade-evidence/old-signer.txt) <(grep 'certificate SHA-256 digest:' upgrade-evidence/new-signer.txt)
"$aapt" dump badging "$previous/$apk" > upgrade-evidence/old-badging.txt
"$aapt" dump badging "$apk" > upgrade-evidence/new-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='244'" upgrade-evidence/old-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='245'" upgrade-evidence/new-badging.txt
adb shell getprop ro.build.version.sdk | tee upgrade-evidence/api.txt
adb install -r "$previous/$apk" | tee upgrade-evidence/install-old.txt
adb install -r "$previous/$testapk" | tee upgrade-evidence/install-old-test.txt
adb shell am instrument -w -e class com.example.silenttimer.PhaseCUpgradeFixture#seedOnBuild244 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/seed.txt
grep -F 'OK (1 test)' upgrade-evidence/seed.txt
adb shell am force-stop com.example.silenttimer.regression
adb install -r "$apk" | tee upgrade-evidence/install-new.txt
adb install -r "$testapk" | tee upgrade-evidence/install-new-test.txt
adb shell am instrument -w -e class com.example.silenttimer.PhaseCUpgradeFixture#readAfterBuild245 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/verify.txt
grep -F 'OK (1 test)' upgrade-evidence/verify.txt
echo 'PASS in-place install + same signing certificate + synthetic PIN, recovery, Keystore Vault, reminders, preferences, media and limiter preserved' | tee upgrade-evidence/result.txt
