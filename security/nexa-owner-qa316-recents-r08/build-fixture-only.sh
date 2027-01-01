#!/usr/bin/env bash
# Exact R07 APK bytes, new diagnostic instrumentation APK only, disposable CI.
set -euo pipefail
repo="$PWD"; old="$repo/security/nexa-owner-qa316"; diag="$repo/security/nexa-owner-qa316-recents-r08"; work="$repo/owner-qa-diagnostic-work"
(cd pair && printf '%s\n' 'f5b0488916fcb8022ca42a7204766dee4167559fe78988b34b0f353e028ab1a9  QA316-unsigned.apk' '416e85852ca36a84c8425f8e7445e884bc675568da8c8cb9da9a8ffa1125a044  secure317-unsigned.apk' '2b640adf17b4e6d48a94ec386237d1c7e13c198aa0d9c5b9e4800bca12edd7db  fixture-test.apk' | sha256sum -c - && sha256sum -c SHA256SUMS)
mkdir "$work"
python3 "$old/apply-overlay.py" "$repo/pinned-source/Nexa-FA315-Source.zip" "$work"
python3 "$repo/security/nexa-pro315-r02/runner-readiness.py" --native "$repo/pinned-native"
python3 "$work/baseline/tools/ocr_native/verify_310_native.py" "$repo/pinned-native"
printf '%s  %s\n' 'e0dc4a4c71d7defe6a35083051849461b8a15ef85a8ce6c6e34851d9acfae91e' "$repo/pinned-native/tesseract4android-4.9.0-nexa-png-1.6.59.aar" | sha256sum -c
cp -a "$repo/pinned-native" "$work/qa/ocr-native"
(
cd "$work/qa"
python3 - <<'PY2'
from pathlib import Path
p=Path('app/build.gradle');s=p.read_text();assert s.count('android {\n')==1
p.write_text(s.replace('android {\n','android {\n    testBuildType "release"\n',1))
PY2
cp "$diag/OwnerQaPilotTransitionFixture.java" app/src/androidTest/java/com/example/silenttimer/
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true -PnexaOwnerQaPilotCapture=true :app:assembleReleaseAndroidTest
mapfile -t tests < <(find app/build/outputs/apk/androidTest -type f -name '*.apk')
test "${#tests[@]}" -eq 1
cp "${tests[0]}" "$repo/pair/fixture-test.apk"
)
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$aapt" dump badging "$repo/pair/fixture-test.apk" > fixture-diagnostic-badging.txt
"$aapt" dump xmltree "$repo/pair/fixture-test.apk" AndroidManifest.xml > fixture-diagnostic-manifest.txt
grep -F "package: name='com.example.silenttimer.pilot.test'" fixture-diagnostic-badging.txt
grep -E 'targetPackage[^=]*="com\.example\.silenttimer\.pilot"' fixture-diagnostic-manifest.txt
(cd pair && printf '%s\n' 'f5b0488916fcb8022ca42a7204766dee4167559fe78988b34b0f353e028ab1a9  QA316-unsigned.apk' '416e85852ca36a84c8425f8e7445e884bc675568da8c8cb9da9a8ffa1125a044  secure317-unsigned.apk' | sha256sum -c - && sha256sum QA316-unsigned.apk secure317-unsigned.apk fixture-test.apk > SHA256SUMS && sha256sum -c SHA256SUMS)
python3 "$old/verify-apk-native.py" "$repo/pinned-previous" "$repo/pair/QA316-unsigned.apk" "$repo/pair/secure317-unsigned.apk"
