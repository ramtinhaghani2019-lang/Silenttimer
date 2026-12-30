#!/usr/bin/env python3
"""Exact immutable full315 source artifact replay, one test-only replacement."""
import hashlib,json,sys,stat,zipfile,shutil
from pathlib import Path,PurePosixPath
base=Path(sys.argv[1]);dest=Path(sys.argv[2]);payload=Path(__file__).parent
sha=lambda x:hashlib.sha256(x).hexdigest()
assert sha(base.read_bytes())=='30417157878dcca406ea44d0a3908c71e95e603203ab9a6bf0b193e3e0fb246a' and not dest.exists()
with zipfile.ZipFile(base) as z:
 assert z.testzip() is None
 seen=set()
 for x in z.infolist():
  p=PurePosixPath(x.filename);assert not p.is_absolute() and '..' not in p.parts and '\\' not in x.filename and not stat.S_ISLNK(x.external_attr>>16) and x.filename not in seen;seen.add(x.filename)
 z.extractall(dest)
def inv(root):
 return {p.relative_to(root).as_posix():sha(p.read_bytes()) for p in root.rglob('*') if p.is_file()}
def canon(m):return sha((json.dumps(m,indent=2,sort_keys=True)+'\n').encode())
old=inv(dest);assert len(old)==843 and canon(old)=='ae54f1839cf27bdf451b4cf61a777ae6aad3d6560ab12a38cb35be95bbbf168b'
name='app/src/androidTest/java/com/example/silenttimer/R03OrbitFocusUiTest.java';assert old[name]=='ccbb05281ed243cdf675f8ae72bae8d13b7bdee45a054aa7447adb9851ad1a9f'
src=payload/'R03OrbitFocusUiTest.java';assert sha(src.read_bytes())=='ad7fa0d19def3ae059950ad3231db1e9e0aa00df573d8429de2cdd32362f42e9';shutil.copyfile(src,dest/name)
expected=dict(old);expected[name]=sha(src.read_bytes());actual=inv(dest);assert actual==expected and len(actual)==843 and canon(actual)=='32c6bcb3896d93539aa95b095563a9121c8d5cfdf1f4a6ca3c1a78665d348318'
print(json.dumps({'files':len(actual),'before':canon(old),'after':canon(actual),'onlyChangedPath':name,'exact':True},indent=2))
