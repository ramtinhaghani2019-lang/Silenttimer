#!/usr/bin/env bash
set -euo pipefail
prior="$1"; repo="$PWD"
python3 - "$prior" <<'PY2'
from pathlib import Path,PurePosixPath
import hashlib,sys,stat,zipfile
v=int(sys.argv[1]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def unpack(p,d):
 assert not d.exists()
 with zipfile.ZipFile(p) as z:
  assert z.testzip() is None
  seen=set()
  for f in z.infolist():
   n=PurePosixPath(f.filename);assert not n.is_absolute() and ".." not in n.parts and not stat.S_ISLNK(f.external_attr>>16) and f.filename not in seen;seen.add(f.filename)
  z.extractall(d)
base=Path("pinned-source/Nexa-FA312-Source.zip")
assert sha(base)=="93232034a507c877b859d5f3d79ee9148cbf6f97fa60c7600cc6580c12cfc96e"
unpack(base,Path("ownerqa-baseline"))
if v==312:
 p=Path("pinned-previous/app/build/outputs/apk/release/app-release-unsigned.apk")
 assert sha(p)=="9433cfca66e67d5713221fcd826037cbebfc29367c2b5450cfe0f87e6385e9a0"
 import shutil;shutil.copyfile(p,"prior-unsigned.apk")
else:
 expected={309:"e187da99b5158d484ad6555f25538bc055bea6710ba46534dd77241b7ea3961e",311:"3530acd2f91c68d437a744d536f4f2c882043763bb36bf886b101a93047f1ff0"}
 p=Path(f"pinned-previous/Nexa-FA312-Upgrade-Baseline-{v}.zip")
 assert sha(p)==expected[v];unpack(p,Path("previous-source"))
PY2
python3 security/nexa-pro312/runner-readiness.py --source ownerqa-baseline
python3 security/nexa-pro312/runner-readiness.py --native pinned-native
if [ "$prior" != 312 ]; then
 cp -a pinned-native previous-source/ocr-native
 (cd previous-source && gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true assembleRelease)
 cp previous-source/app/build/outputs/apk/release/app-release-unsigned.apk prior-unsigned.apk
fi
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
"$aapt" dump badging prior-unsigned.apk > prior-badging.txt
grep -F "package: name='com.example.silenttimer.pilot' versionCode='$prior '" prior-badging.txt || grep -F "package: name='com.example.silenttimer.pilot' versionCode='$prior'" prior-badging.txt
! grep -F 'application-debuggable' prior-badging.txt
sha256sum prior-unsigned.apk > prior-unsigned.sha256
