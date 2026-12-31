#!/usr/bin/env bash
# Synthetic CI only. No owner signer, credentials, phone or public release.
set -euo pipefail
repo="$PWD"
payload="$repo/security/nexa-owner-qa316"
work="$repo/owner-qa-work"
mkdir "$work"
python3 "$payload/apply-overlay.py" "$repo/pinned-source/Nexa-FA315-Source.zip" "$work"
python3 "$repo/security/nexa-pro315-r02/runner-readiness.py" --native "$repo/pinned-native"
python3 "$work/baseline/tools/ocr_native/verify_310_native.py" "$repo/pinned-native"
printf '%s  %s\n' 'e0dc4a4c71d7defe6a35083051849461b8a15ef85a8ce6c6e34851d9acfae91e' "$repo/pinned-native/tesseract4android-4.9.0-nexa-png-1.6.59.aar" | sha256sum -c
for mode in qa restore; do
  cp -a "$repo/pinned-native" "$work/$mode/ocr-native"
done
cp -a "$work/qa" "$work/fixture"
mkdir "$repo/pair"
qa_flags=(-Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true -PnexaOwnerQaPilotCapture=true)
secure_flags=(-Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true)
reject(){ if gradle --no-daemon "$@" tasks > "$repo/pair/negative-$1.txt" 2>&1; then echo 'Unsafe configuration unexpectedly accepted'; exit 1; fi; }
(
 cd "$work/qa"
 # Negative config checks are pre-build policy, not production signing attempts.
 reject -PnexaOwnerQaPilotCapture=true
 reject -PnexaOwnerQaPilotCapture=false
 if gradle --no-daemon "${qa_flags[@]}" -PnexaQaCapture=true tasks > "$repo/pair/negative-mixed-qa.txt" 2>&1; then exit 1; fi
 if gradle --no-daemon -Pandroid.useAndroidX=true -PnexaPilot=true -PnexaOwnerQaPilotCapture=true tasks > "$repo/pair/negative-missing-isolation.txt" 2>&1; then exit 1; fi
 if gradle --no-daemon "${secure_flags[@]}" tasks > "$repo/pair/negative-owner-flag-absent.txt" 2>&1; then exit 1; fi
 if gradle --no-daemon -Pandroid.useAndroidX=true -PnexaPilot=false -PnexaRegressionOnly=true -PnexaOwnerQaPilotCapture=true tasks > "$repo/pair/negative-pilot-false.txt" 2>&1; then exit 1; fi
 if gradle --no-daemon -Pandroid.useAndroidX=true -PnexaPilot=true -PnexaRegressionOnly=false -PnexaOwnerQaPilotCapture=true tasks > "$repo/pair/negative-isolation-false.txt" 2>&1; then exit 1; fi
 gradle --no-daemon "${qa_flags[@]}" tasks --all > "$repo/pair/owner-qa-tasks.txt"
 grep -E '^assembleRelease([[:space:]]|$)' "$repo/pair/owner-qa-tasks.txt"
 ! grep -E '^assembleDebug([[:space:]]|$)' "$repo/pair/owner-qa-tasks.txt"
 # Debug variant must not generate a regression or production APK.
 if gradle --no-daemon "${qa_flags[@]}" assembleDebug > "$repo/pair/negative-debug.txt" 2>&1; then
   test -z "$(find app/build/outputs/apk -type f -name '*.apk' 2>/dev/null || true)"
 fi
 gradle --no-daemon "${qa_flags[@]}" assembleRelease
 cp app/build/outputs/apk/release/app-release-unsigned.apk "$repo/pair/QA316-unsigned.apk"
)
(
 cd "$work/restore"
 gradle --no-daemon "${secure_flags[@]}" assembleRelease
 cp app/build/outputs/apk/release/app-release-unsigned.apk "$repo/pair/secure317-unsigned.apk"
)
# Instrumentation APK only from a separate test checkout; never in either candidate binary.
(
 cd "$work/fixture"
 python3 - <<'PY2'
from pathlib import Path
p=Path('app/build.gradle');s=p.read_text();assert s.count('android {\n')==1
p.write_text(s.replace('android {\n','android {\n    testBuildType "release"\n',1))
PY2
 cp "$payload/OwnerQaPilotTransitionFixture.java" app/src/androidTest/java/com/example/silenttimer/
 gradle --no-daemon "${qa_flags[@]}" assembleReleaseAndroidTest
 mapfile -t tests < <(find app/build/outputs/apk/androidTest -type f -name '*.apk')
 test "${#tests[@]}" -eq 1
 cp "${tests[0]}" "$repo/pair/fixture-test.apk"
)
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
apksigner="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
for mode in QA316 secure317; do
 "$aapt" dump badging "$repo/pair/$mode-unsigned.apk" > "$repo/pair/$mode-badging.txt"
 ! grep -F 'application-debuggable' "$repo/pair/$mode-badging.txt"
 if "$apksigner" verify "$repo/pair/$mode-unsigned.apk"; then echo 'Expected unsigned candidate'; exit 1; fi
done
grep -F "package: name='com.example.silenttimer.pilot' versionCode='316' versionName='5.4.294-QA'" "$repo/pair/QA316-badging.txt"
grep -F "application-label:'Nexa Pilot QA Capture'" "$repo/pair/QA316-badging.txt"
grep -F "package: name='com.example.silenttimer.pilot' versionCode='317' versionName='5.4.295'" "$repo/pair/secure317-badging.txt"
grep -F "application-label:'Nexa Pilot'" "$repo/pair/secure317-badging.txt"
"$aapt" dump badging "$repo/pair/fixture-test.apk" > "$repo/pair/fixture-badging.txt"
"$aapt" dump xmltree "$repo/pair/fixture-test.apk" AndroidManifest.xml > "$repo/pair/fixture-manifest.txt"
grep -F "package: name='com.example.silenttimer.pilot.test'" "$repo/pair/fixture-badging.txt"
grep -E 'targetPackage[^=]*="com\.example\.silenttimer\.pilot"' "$repo/pair/fixture-manifest.txt"
python3 "$payload/verify-apk-native.py" "$repo/pinned-previous" "$repo/pair/QA316-unsigned.apk" "$repo/pair/secure317-unsigned.apk"
(cd "$repo/pair" && sha256sum QA316-unsigned.apk secure317-unsigned.apk fixture-test.apk > SHA256SUMS)
