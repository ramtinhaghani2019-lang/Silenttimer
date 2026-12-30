#!/usr/bin/env python3
"""Verify exact original full315 and two predecessor ZIPs; two test-harness-only overlay files."""
import hashlib,json,sys,stat,zipfile,shutil
from pathlib import Path,PurePosixPath
inputs=Path(sys.argv[1]);root=Path(sys.argv[2]);payload=Path(__file__).parent
sha=lambda x:hashlib.sha256(x).hexdigest()
def canon(m):return sha((json.dumps(m,indent=2,sort_keys=True)+'\n').encode())
def inv(r):return {p.relative_to(r).as_posix():sha(p.read_bytes()) for p in r.rglob('*') if p.is_file()}
expected={'Nexa-FA315-Source.zip':('nexa','30417157878dcca406ea44d0a3908c71e95e603203ab9a6bf0b193e3e0fb246a',843,'ae54f1839cf27bdf451b4cf61a777ae6aad3d6560ab12a38cb35be95bbbf168b'),
'Nexa-FA315-Upgrade-Baseline-312.zip':('previous-312','53af7b65a7a6bf373350fcf79a5a3a592bff4bbd26a491c5abefbd40f1e5766d',835,'b7a787d33b6360508a76a45185ca554485f1735f86d7213a840c27c3faf7f77b'),
'Nexa-FA315-Upgrade-Baseline-314.zip':('previous-314','eb77fab8f31f2b3226e30750bd83d58f58370f24c569e7dd2bfcba183af534b9',835,'0d59025a858c455bf47ba1c1ddaf2016264413b394ab3bba2088810f23356680')}
assert {p.name for p in inputs.iterdir()}==set(expected)
rows={}
for name,(folder,digest,count,manifest) in expected.items():
 p=inputs/name;dest=root/folder;assert not dest.exists() and sha(p.read_bytes())==digest
 with zipfile.ZipFile(p) as z:
  assert z.testzip() is None
  seen=set()
  for x in z.infolist():
   n=PurePosixPath(x.filename);assert not n.is_absolute() and '..' not in n.parts and '\\' not in x.filename and not stat.S_ISLNK(x.external_attr>>16) and x.filename not in seen;seen.add(x.filename)
  z.extractall(dest)
 actual=inv(dest);assert len(actual)==count and canon(actual)==manifest;rows[folder]=actual
assert {n for n in rows['previous-312'] if rows['previous-312'][n]!=rows['previous-314'].get(n)}=={'app/build.gradle'} and set(rows['previous-312'])==set(rows['previous-314'])
assert sha((payload/'overlay-manifest.json').read_bytes())=='5e989f1a1a34a3097414f60c785c4a0985b59dd0724c744b56846bbfa5cf9639'
m=json.loads((payload/'overlay-manifest.json').read_text());old=rows['nexa'];assert len(old)==m['baseFiles']==843 and canon(old)==m['baseManifestSHA256']
expected=dict(old);assert set(m['updates'])=={'tools/run_release_remediation_upgrade.sh','tools/release_remediation_upgrade/AnnualOccasionUpgrade311Fixture.java','tools/release_remediation_upgrade/TransferFixture.java','tools/release_remediation_upgrade/ReleaseRemediationUpgradeFixture.java'}
for n,v in m['updates'].items():
 assert old[n]==v['before'];f=payload/'overlay'/n;assert sha(f.read_bytes())==v['after'];shutil.copyfile(f,root/'nexa'/n);expected[n]=v['after']
actual=inv(root/'nexa');assert actual==expected and len(actual)==m['candidateFiles']==843 and canon(actual)==m['candidateManifestSHA256']
print(json.dumps({'predecessors':{n:{'files':len(rows[n]),'canonical':canon(rows[n])} for n in ['previous-312','previous-314']},'before':canon(old),'after':canon(actual),'onlyChangedPaths':list(m['updates']),'exact':True},indent=2))
