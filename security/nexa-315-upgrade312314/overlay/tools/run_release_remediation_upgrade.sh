#!/usr/bin/env bash
# Run only on a disposable Android emulator, never a user's live device.
set -euo pipefail
cd "$(dirname "$0")/.."
previous="$(realpath "$1")"
expected="$2"
case "$expected" in 297|298|299|300|302|304|305|307|308|309|310|311|312|314) ;; *) echo "Unsupported baseline" >&2; exit 1;; esac
evidence="upgrade-evidence/$expected"
export UPGRADE_EVIDENCE_DIR="$evidence"
cp -r ocr-native "$previous/"
dest="app/src/androidTest/java/com/example/silenttimer/ReleaseRemediationUpgradeFixture.java"
cp tools/release_remediation_upgrade/ReleaseRemediationUpgradeFixture.java "$dest"
cp tools/release_remediation_upgrade/ReleaseRemediationUpgradeFixture.java "$previous/$dest"
cp app/src/androidTest/java/com/example/silenttimer/OcrNativeParityTest.java "$previous/app/src/androidTest/java/com/example/silenttimer/OcrNativeParityTest.java"
cp tools/release_remediation_upgrade/TransferFixture.java app/src/androidTest/java/com/example/silenttimer/
cp tools/release_remediation_upgrade/RecoveryProcessFixture.java app/src/androidTest/java/com/example/silenttimer/RecoveryProcessFixture.java
if [[ "$expected" == "310" || "$expected" == "311" || "$expected" == "312" || "$expected" == "314" ]]; then cp tools/release_remediation_upgrade/AnnualOccasionUpgrade311Fixture.java app/src/androidTest/java/com/example/silenttimer/AnnualOccasionUpgrade311Fixture.java; fi
(cd "$previous" && gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleRelease assembleDebugAndroidTest)
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleRelease assembleDebugAndroidTest
mkdir -p "$evidence"
oldapk="app/build/outputs/apk/release/app-release.apk"
apk="app/build/outputs/apk/release/app-release.apk"
testapk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
signer="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$signer" verify --print-certs "$previous/$oldapk" > "$evidence"/old-signer.txt
"$signer" verify --print-certs "$apk" > "$evidence"/new-signer.txt
diff <(grep 'certificate SHA-256 digest:' "$evidence"/old-signer.txt) <(grep 'certificate SHA-256 digest:' "$evidence"/new-signer.txt)
"$aapt" dump badging "$previous/$oldapk" > "$evidence"/old-badging.txt
"$aapt" dump badging "$apk" > "$evidence"/new-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='$expected'" "$evidence"/old-badging.txt
grep -F "package: name='com.example.silenttimer.regression' versionCode='315'" "$evidence"/new-badging.txt
! grep -F "application-debuggable" "$evidence"/new-badging.txt
adb shell getprop ro.build.version.sdk | tee "$evidence"/api.txt
adb install -r "$previous/$oldapk" | tee "$evidence"/install-old.txt
adb install -r "$previous/$testapk" | tee "$evidence"/install-old-test.txt
adb shell am instrument -w -e nexaExpectedPrior "$expected" -e class com.example.silenttimer.ReleaseRemediationUpgradeFixture#seedOnPriorBuild com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/seed.txt
grep -F 'OK (1 test)' "$evidence"/seed.txt
adb shell am instrument -w -e class com.example.silenttimer.OcrNativeParityTest com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/ocr-baseline.txt
grep -F 'OK (1 test)' "$evidence"/ocr-baseline.txt
adb shell am force-stop com.example.silenttimer.regression
adb install -r "$apk" | tee "$evidence"/install-new.txt
adb install -r "$testapk" | tee "$evidence"/install-new-test.txt
adb shell am instrument -w -e nexaExpectedPrior "$expected" -e class com.example.silenttimer.ReleaseRemediationUpgradeFixture#readAfterBuild315 com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/verify.txt
grep -F 'OK (1 test)' "$evidence"/verify.txt
if [[ "$expected" == "310" || "$expected" == "311" || "$expected" == "312" || "$expected" == "314" ]]; then
    adb shell am instrument -w -e nexaExpectedPrior "$expected" -e class com.example.silenttimer.AnnualOccasionUpgrade311Fixture#actualPriorRawPreservedAfterInPlaceUpgrade com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/annual-preservation.txt
    grep -F 'OK (1 test)' "$evidence"/annual-preservation.txt
fi
adb shell am instrument -w -e class com.example.silenttimer.OcrNativeParityTest com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/ocr-candidate.txt
grep -F 'OK (1 test)' "$evidence"/ocr-candidate.txt
sed -n 's/^.*INSTRUMENTATION_STATUS: \(nexa_ocr_[a-z]*=.*\)$/INSTRUMENTATION_STATUS: \1/p' "$evidence"/ocr-baseline.txt | sort > "$evidence"/ocr-baseline-values.txt
sed -n 's/^.*INSTRUMENTATION_STATUS: \(nexa_ocr_[a-z]*=.*\)$/INSTRUMENTATION_STATUS: \1/p' "$evidence"/ocr-candidate.txt | sort > "$evidence"/ocr-candidate-values.txt
test "$(wc -l < "$evidence"/ocr-baseline-values.txt)" -eq 3
test "$(wc -l < "$evidence"/ocr-candidate-values.txt)" -eq 3
for key in english persian png; do
    test "$(grep -c "^INSTRUMENTATION_STATUS: nexa_ocr_${key}=" "$evidence"/ocr-baseline-values.txt)" -eq 1
done
diff -u "$evidence"/ocr-baseline-values.txt "$evidence"/ocr-candidate-values.txt | tee "$evidence"/ocr-parity-diff.txt
echo 'PASS synthetic OCR parity across same emulator and PNG decoder smoke test' | tee "$evidence"/ocr-parity-result.txt
echo 'PASS in-place install + same signing certificate + synthetic PIN, recovery, Keystore Vault, reminders, preferences, media and limiter preserved' | tee "$evidence"/result.txt

adb shell am instrument -w -e class com.example.silenttimer.RecoveryProcessFixture#stagePartialRestore com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/partial-restore.txt
grep -F 'OK (1 test)' "$evidence"/partial-restore.txt
adb shell am force-stop com.example.silenttimer.regression
adb shell am instrument -w -e class com.example.silenttimer.RecoveryProcessFixture#startupRecoveredAfterForceStop com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/recovery-after-force-stop.txt
grep -F 'OK (1 test)' "$evidence"/recovery-after-force-stop.txt
echo 'PASS durable encrypted rollback after force-stop and new process startup' | tee "$evidence"/recovery-result.txt
adb shell am instrument -w -e nexaExpectedPrior "$expected" -e class com.example.silenttimer.TransferFixture#readPreviousExport com.example.silenttimer.regression.test/androidx.test.runner.AndroidJUnitRunner | tee "$evidence"/transfer.txt
grep -F 'OK (1 test)' "$evidence"/transfer.txt
bash tools/test_pilot_upgrade.sh "$previous" "$expected"
