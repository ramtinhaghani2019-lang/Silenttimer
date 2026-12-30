#!/usr/bin/env bash
# Synthetic fixture ONLY. Never rebuild either candidate app package.
set -euo pipefail
repo="$PWD";payload="$repo/security/nexa-owner-qa313-baseline312";work="$repo/baseline312-fixture-work"
mkdir "$work"
python3 security/nexa-owner-qa313/apply-overlay.py pinned-source/Nexa-FA312-Source.zip "$work"
python3 security/nexa-pro312/runner-readiness.py --native pinned-native
python3 "$work/baseline/tools/ocr_native/verify_310_native.py" pinned-native
cp -a pinned-native "$work/qa/ocr-native"
mkdir fixture-output
(
 cd "$work/qa"
 python3 - <<'PY2'
from pathlib import Path
p=Path('app/build.gradle');s=p.read_text();assert s.count('android {\n')==1
p.write_text(s.replace('android {\n','android {\n    testBuildType "release"\n',1))
PY2
 cp "$payload/OwnerQaPilotTransitionFixture.java" app/src/androidTest/java/com/example/silenttimer/
 gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true -PnexaOwnerQaPilotCapture=true :app:assembleReleaseAndroidTest
 mapfile -t tests < <(find app/build/outputs/apk/androidTest -type f -name '*.apk')
 test "${#tests[@]}" -eq 1
 cp "${tests[0]}" "$repo/fixture-output/fixture-test.apk"
 # AGP task dependencies may compile intermediate classes; product APK output is forbidden.
 if find app/build/outputs/apk -type f -name '*.apk' ! -path '*/androidTest/*' | grep -q .; then echo 'Unexpected app APK output during fixture-only build';exit 1;fi
)
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$aapt" dump badging fixture-output/fixture-test.apk > fixture-output/fixture-badging.txt
"$aapt" dump xmltree fixture-output/fixture-test.apk AndroidManifest.xml > fixture-output/fixture-manifest.txt
grep -F "package: name='com.example.silenttimer.pilot.test'" fixture-output/fixture-badging.txt
grep -E 'targetPackage[^=]*="com\.example\.silenttimer\.pilot"' fixture-output/fixture-manifest.txt
(cd fixture-output && sha256sum fixture-test.apk > SHA256SUMS)
