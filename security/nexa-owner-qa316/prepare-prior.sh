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
base=Path("pinned-source/Nexa-FA315-Source.zip")
assert sha(base)=="59ddca573712451e4487b553f62fcff49364a770a9613fac5040a0f0279a7c53"
unpack(base,Path("ownerqa-baseline"))
assert v==315
p=Path("pinned-previous/app/build/outputs/apk/release/app-release-unsigned.apk")
assert sha(p)=="22d51ecd453c35e1ccfb3a4e227b80fe627917963e11ab52f0b1e1a4ff3d9e41"
import shutil;shutil.copyfile(p,"prior-unsigned.apk")
PY2
python3 security/nexa-pro315-r02/runner-readiness.py --source ownerqa-baseline
python3 security/nexa-pro315-r02/runner-readiness.py --native pinned-native
python3 ownerqa-baseline/tools/ocr_native/verify_310_native.py pinned-native
python3 security/nexa-owner-qa316/verify-apk-native.py pinned-previous pair/QA316-unsigned.apk pair/secure317-unsigned.apk
aapt="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)"
apksigner="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
"$aapt" dump badging prior-unsigned.apk > prior-badging.txt
grep -F "package: name='com.example.silenttimer.pilot' versionCode='315' versionName='5.4.293'" prior-badging.txt
! grep -F 'application-debuggable' prior-badging.txt
if "$apksigner" verify prior-unsigned.apk; then exit 1; fi
sha256sum prior-unsigned.apk > prior-unsigned.sha256
