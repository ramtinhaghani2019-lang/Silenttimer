#!/usr/bin/env bash
# Run only on a disposable Android emulator, never a user's live device.
set -euo pipefail
cd "$(dirname "$0")/.."
previous="$(realpath "$1")"
cp -r ocr-native "$previous/"
dest="app/src/androidTest/java/com/example/silenttimer/ReleaseRemediationUpgradeFixture.java"
cp tools/release_remediation_upgrade/ReleaseRemediationUpgradeFixture.java "$dest"
cp tools/release_remediation_upgrade/ReleaseRemediationUpgradeFixture.java "$previous/$dest"
cp app/src/androidTest/java/com/example/silenttimer/OcrNativeParityTest.java "$previous/app/src/androidTest/java/com/example/silenttimer/OcrNativeParityTest.java"
cp tools/release_remediation_upgrade/TransferFixture.java app/src/androidTest/java/com/example/silenttimer/
cp tools/release_remediation_upgrade/RecoveryProcessFixture.java app/src/androidTest/java/com/example/silenttimer/RecoveryProcessFixture.java
(cd "$previous" && gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleRelease assembleDebugAndroidTest)
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleRelease assembleDebugAndroidTest
mkdir -p upgrade-evidence
oldapk="app/build/outputs/apk/release/app-release.apk"
apk="app/build/outputs/apk/release/app-release.apk"
testapk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
signer="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$signer" verify --print-certs "$previous/$oldapk" > upgrade-evidence/old-signer.txt
"$signer" verify --print-certs "$apk" > upgrade-evidence/new-signer.txt
diff <(grep 'certificate SHA-256 digest:' upgrade-evidence/old-signer.txt) <(grep 'certificate SHA-256 digest:' upgrade-evidence/new-signer.txt)
"$aapt" dump badging "$previous/$oldapk" > upgrade-evidence/old-badging.txt
"$aapt" dump badging "$apk" > upgrade-evidence/new-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='268'" upgrade-evidence/old-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='269'" upgrade-evidence/new-badging.txt
! grep -F "application-debuggable" upgrade-evidence/new-badging.txt
adb shell getprop ro.build.version.sdk | tee upgrade-evidence/api.txt
adb install -r "$previous/$oldapk" | tee upgrade-evidence/install-old.txt
adb install -r "$previous/$testapk" | tee upgrade-evidence/install-old-test.txt
adb shell am instrument -w -e class com.example.silenttimer.ReleaseRemediationUpgradeFixture#seedOnBuild268 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/seed.txt
grep -F 'OK (1 test)' upgrade-evidence/seed.txt
adb shell am instrument -w -e class com.example.silenttimer.OcrNativeParityTest com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/ocr-baseline.txt
grep -F 'OK (1 test)' upgrade-evidence/ocr-baseline.txt
adb shell am force-stop com.example.silenttimer.regression
adb install -r "$apk" | tee upgrade-evidence/install-new.txt
adb install -r "$testapk" | tee upgrade-evidence/install-new-test.txt
adb shell am instrument -w -e class com.example.silenttimer.ReleaseRemediationUpgradeFixture#readAfterBuild269 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/verify.txt
grep -F 'OK (1 test)' upgrade-evidence/verify.txt
adb shell am instrument -w -e class com.example.silenttimer.OcrNativeParityTest com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/ocr-candidate.txt
grep -F 'OK (1 test)' upgrade-evidence/ocr-candidate.txt
sed -n 's/^.*INSTRUMENTATION_STATUS: \(nexa_ocr_[a-z]*=.*\)$/INSTRUMENTATION_STATUS: \1/p' upgrade-evidence/ocr-baseline.txt | sort > upgrade-evidence/ocr-baseline-values.txt
sed -n 's/^.*INSTRUMENTATION_STATUS: \(nexa_ocr_[a-z]*=.*\)$/INSTRUMENTATION_STATUS: \1/p' upgrade-evidence/ocr-candidate.txt | sort > upgrade-evidence/ocr-candidate-values.txt
test "$(wc -l < upgrade-evidence/ocr-baseline-values.txt)" -eq 3
test "$(wc -l < upgrade-evidence/ocr-candidate-values.txt)" -eq 3
for key in english persian png; do
    test "$(grep -c "^INSTRUMENTATION_STATUS: nexa_ocr_${key}=" upgrade-evidence/ocr-baseline-values.txt)" -eq 1
done
diff -u upgrade-evidence/ocr-baseline-values.txt upgrade-evidence/ocr-candidate-values.txt | tee upgrade-evidence/ocr-parity-diff.txt
echo 'PASS synthetic OCR parity across same emulator and PNG decoder smoke test' | tee upgrade-evidence/ocr-parity-result.txt
echo 'PASS in-place install + same signing certificate + synthetic PIN, recovery, Keystore Vault, reminders, preferences, media and limiter preserved' | tee upgrade-evidence/result.txt

adb shell am instrument -w -e class com.example.silenttimer.RecoveryProcessFixture#stagePartialRestore com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/partial-restore.txt
grep -F 'OK (1 test)' upgrade-evidence/partial-restore.txt
adb shell am force-stop com.example.silenttimer.regression
adb shell am instrument -w -e class com.example.silenttimer.RecoveryProcessFixture#startupRecoveredAfterForceStop com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/recovery-after-force-stop.txt
grep -F 'OK (1 test)' upgrade-evidence/recovery-after-force-stop.txt
echo 'PASS durable encrypted rollback after force-stop and new process startup' | tee upgrade-evidence/recovery-result.txt
adb shell am instrument -w -e class com.example.silenttimer.TransferFixture#readPreviousExport com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee upgrade-evidence/transfer.txt
grep -F 'OK (1 test)' upgrade-evidence/transfer.txt
bash tools/test_pilot_upgrade.sh "$previous"
