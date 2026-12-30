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
m=json.loads((payload/'overlay-manifest.json').read_text());assert sha((payload/'overlay-manifest.json').read_bytes())=='57ca3f123c51a3e7c2b6be265418eccf32af4375ca58b82569365c141ab83af7'
old=inv(dest);assert len(old)==m['baseFiles']==843 and canon(old)==m['baseManifestSHA256']
expected=dict(old);assert len(m['updates'])==7
for name,row in m['updates'].items():
 assert old.get(name)==row['before'],name
 f=payload/'overlay'/name;assert sha(f.read_bytes())==row['after'],name
 d=dest/name;d.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(f,d);expected[name]=row['after']
actual=inv(dest);assert actual==expected and len(actual)==m['candidateFiles']==845 and canon(actual)==m['candidateManifestSHA256']
print(json.dumps({'files':len(actual),'before':canon(old),'after':canon(actual),'updates':m['updates'],'exact':True},indent=2))
