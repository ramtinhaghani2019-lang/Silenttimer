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
m=json.loads((payload/'full-overlay-manifest.json').read_text());assert sha((payload/'full-overlay-manifest.json').read_bytes())=='916090c22a94b59750acd66f14c84f0c4940db76c9368e38d1ddff43230d9427'
if mode=='apply':
 p=payload.parent/'nexa-315-home-weather-ledger';b=p/'overlay-manifest.json';assert sha(b.read_bytes())=='7df3bebb35c5020c287eafa25a00734bb4d2eb2fd0c596f45f113c433a6594f2'
 apply(p,json.loads(b.read_text()));rows=apply(payload,m)
elif mode=='verify':
 rows=inventory(root);assert len(rows)==m['candidateFiles'] and canon(rows)==m['candidateManifestSHA256']
elif mode=='restore314':
 rows=inventory(root);assert canon(rows)=='b7a787d33b6360508a76a45185ca554485f1735f86d7213a840c27c3faf7f77b' and len(rows)==835
 p=payload/'secure314-build.gradle';assert sha(p.read_bytes())=='a4a35116cc190a433a6671a8da52c29471a9e8b7b0fa2bd8482fda864f31248f'
 shutil.copyfile(p,root/'app/build.gradle');rows=inventory(root);assert canon(rows)=='0d59025a858c455bf47ba1c1ddaf2016264413b394ab3bba2088810f23356680' and len(rows)==835
else:raise AssertionError(mode)
print(json.dumps({'mode':mode,'files':len(rows),'manifestSHA256':canon(rows),'exact':True}))
