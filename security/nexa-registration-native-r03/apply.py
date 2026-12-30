#!/usr/bin/env python3
import pathlib,hashlib,json,sys,shutil
r=pathlib.Path(sys.argv[1]);p=pathlib.Path(__file__).parent
sha=lambda v:hashlib.sha256(v).hexdigest()
def inv():
 out={}
 for f in r.rglob('*'):
  assert not f.is_symlink()
  if f.is_file():out[f.relative_to(r).as_posix()]=sha(f.read_bytes())
 return out
canon=lambda m:sha((json.dumps(m,sort_keys=True,indent=2)+'\n').encode())
m=json.loads((p/'manifest.json').read_text());before=inv();assert len(before)==m['baseFiles'] and canon(before)==m['baseManifestSHA256']
expected=dict(before)
for n,row in m['updates'].items():
 assert before.get(n)==row['before']
 src=p/'overlay'/n;assert sha(src.read_bytes())==row['after'];dst=r/n;assert dst.parent.is_dir();shutil.copyfile(src,dst);expected[n]=row['after']
now=inv();assert now==expected and len(now)==m['candidateFiles'] and canon(now)==m['candidateManifestSHA256']
print(json.dumps({'files':len(now),'manifestSHA256':canon(now),'changed':m['updates'],'productUnchanged':True},indent=2))
