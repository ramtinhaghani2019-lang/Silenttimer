#!/usr/bin/env bash
# Synthetic CI only. No owner signer, credentials, phone or public release.
set -euo pipefail
repo="$PWD"
payload="$repo/security/nexa-owner-qa313"
work="$repo/owner-qa-work"
mkdir "$work"
python3 "$payload/apply-overlay.py" "$repo/pinned-source/Nexa-FA312-Source.zip" "$work"
python3 "$repo/security/nexa-pro312/runner-readiness.py" --native "$repo/pinned-native"
python3 "$work/baseline/tools/ocr_native/verify_310_native.py" "$repo/pinned-native"
for mode in qa restore; do
  cp -a "$repo/pinned-native" "$work/$mode/ocr-native"
done
cp -a "$work/qa" "$work/fixture"
mkdir "$repo/pair"
qa_flags=(-Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true -PnexaOwnerQaPilotCapture=true)
secure_flags=(-Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true)
# Require the intended policy rejection, not an arbitrary Gradle failure.
show_failure(){ echo "FAIL $1"; tail -n 90 "$2"; exit 1; }
reject(){
  local name="$1" expected="$2" log; shift 2
  log="$repo/pair/negative-$name.txt"
  echo "BEGIN negative $name"
  if gradle --no-daemon "$@" tasks > "$log" 2>&1; then
    show_failure "$name unexpectedly accepted" "$log"
  fi
  if ! grep -Fq "$expected" "$log"; then
    show_failure "$name did not reject for the reviewed policy reason" "$log"
  fi
  echo "PASS negative $name: $expected"
}
(
 cd "$work/qa"
 # Negative config checks are pre-build policy, not production signing attempts.
 owner_only='Owner QA is only an isolated nondebuggable Pilot release; not regression QA'
 reject owner-only "$owner_only" -PnexaOwnerQaPilotCapture=true
 reject explicit-false 'Owner QA requires explicit true' -PnexaOwnerQaPilotCapture=false
 reject mixed-qa "$owner_only" "${qa_flags[@]}" -PnexaQaCapture=true
 reject missing-isolation "$owner_only" -Pandroid.useAndroidX=true -PnexaPilot=true -PnexaOwnerQaPilotCapture=true
 reject owner-flag-absent 'This isolated QA313 source is not a normal Pilot source' "${secure_flags[@]}"
 reject pilot-false "$owner_only" -Pandroid.useAndroidX=true -PnexaPilot=false -PnexaRegressionOnly=true -PnexaOwnerQaPilotCapture=true
 reject isolation-false "$owner_only" -Pandroid.useAndroidX=true -PnexaPilot=true -PnexaRegressionOnly=false -PnexaOwnerQaPilotCapture=true
 echo 'BEGIN positive owner QA task enumeration'
 tasklog="$repo/pair/owner-qa-tasks.txt"
 if ! gradle --no-daemon "${qa_flags[@]}" tasks --all > "$tasklog" 2>&1; then
   show_failure 'positive owner QA tasks' "$tasklog"
 fi
 if ! grep -E '^assembleRelease([[:space:]]|$)' "$tasklog"; then
   show_failure 'missing release task' "$tasklog"
 fi
 if grep -E '^assembleDebug([[:space:]]|$)' "$tasklog"; then
   show_failure 'unexpected debug variant' "$tasklog"
 fi
 echo 'PASS release task present; debug variant absent'
 # No debug APK output regardless of command result.
 echo 'BEGIN debug build guard'
 debuglog="$repo/pair/negative-debug.txt"
 if gradle --no-daemon "${qa_flags[@]}" assembleDebug > "$debuglog" 2>&1; then
   echo 'Debug request returned success; checking that no APK was generated'
 elif ! grep -Eq "Task 'assembleDebug' not found|Cannot locate tasks that match 'assembleDebug'" "$debuglog"; then
   show_failure 'debug request failed outside expected absent-task guard' "$debuglog"
 fi
 if [ -n "$(find app/build/outputs/apk -type f -name '*.apk' 2>/dev/null || true)" ]; then
   show_failure 'debug request generated APK' "$debuglog"
 fi
 echo 'PASS no debug APK'
 echo 'BEGIN actual QA313 release compile'
 gradle --no-daemon "${qa_flags[@]}" assembleRelease
 cp app/build/outputs/apk/release/app-release-unsigned.apk "$repo/pair/QA313-unsigned.apk"
)
(
 cd "$work/restore"
 gradle --no-daemon "${secure_flags[@]}" assembleRelease
 cp app/build/outputs/apk/release/app-release-unsigned.apk "$repo/pair/secure314-unsigned.apk"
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
for mode in QA313 secure314; do
 "$aapt" dump badging "$repo/pair/$mode-unsigned.apk" > "$repo/pair/$mode-badging.txt"
 if grep -F 'application-debuggable' "$repo/pair/$mode-badging.txt"; then echo 'Candidate unexpectedly debuggable'; exit 1; fi
 if "$apksigner" verify "$repo/pair/$mode-unsigned.apk"; then echo 'Expected unsigned candidate'; exit 1; fi
done
grep -F "package: name='com.example.silenttimer.pilot' versionCode='313' versionName='5.4.291-QA'" "$repo/pair/QA313-badging.txt"
grep -F "application-label:'Nexa Pilot QA Capture'" "$repo/pair/QA313-badging.txt"
grep -F "package: name='com.example.silenttimer.pilot' versionCode='314' versionName='5.4.292'" "$repo/pair/secure314-badging.txt"
grep -F "application-label:'Nexa Pilot'" "$repo/pair/secure314-badging.txt"
"$aapt" dump badging "$repo/pair/fixture-test.apk" > "$repo/pair/fixture-badging.txt"
"$aapt" dump xmltree "$repo/pair/fixture-test.apk" AndroidManifest.xml > "$repo/pair/fixture-manifest.txt"
grep -F "package: name='com.example.silenttimer.pilot.test'" "$repo/pair/fixture-badging.txt"
grep -E 'targetPackage[^=]*="com\.example\.silenttimer\.pilot"' "$repo/pair/fixture-manifest.txt"
(cd "$repo/pair" && sha256sum QA313-unsigned.apk secure314-unsigned.apk fixture-test.apk > SHA256SUMS)
