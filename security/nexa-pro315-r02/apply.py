#!/usr/bin/env python3
import hashlib,json,sys,shutil
from pathlib import Path
root=Path(sys.argv[1]);mode=sys.argv[2];payload=Path(__file__).resolve().parent
def sha(b):return hashlib.sha256(b).hexdigest()
def inventory(root):
 out={}
 for p in root.rglob('*'):
  assert not p.is_symlink()
  if p.is_file():out[p.relative_to(root).as_posix()]=sha(p.read_bytes())
 return out
def canon(d):return sha((json.dumps(d,indent=2,sort_keys=True)+'\n').encode())
def apply(p,m):
 old=inventory(root);assert len(old)==m['baseFiles'] and canon(old)==m['baseManifestSHA256']
 expected=dict(old)
 for n,row in m['updates'].items():
  assert old.get(n)==row['before'],n
  f=p/'overlay'/n;assert sha(f.read_bytes())==row['after'],n
  d=root/n;d.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(f,d);expected[n]=row['after']
 now=inventory(root);assert now==expected and len(now)==m['candidateFiles'] and canon(now)==m['candidateManifestSHA256']
 return now
m=json.loads((payload/'overlay-manifest.json').read_text());assert sha((payload/'overlay-manifest.json').read_bytes())=='f94d1b9016b8e782c3b7570dfe8105c010875028faa2f6d613e727a144558dc8'
if mode=='apply':rows=apply(payload,m)
elif mode=='verify':
 rows=inventory(root);assert len(rows)==m['candidateFiles'] and canon(rows)==m['candidateManifestSHA256']
else:raise AssertionError(mode)
print(json.dumps({'mode':mode,'files':len(rows),'manifestSHA256':canon(rows),'exact':True}))
