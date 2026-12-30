#!/usr/bin/env python3
"""Exact immutable standard312 replay with seven approved local updates."""
import hashlib,json,shutil,sys,stat,zipfile
from pathlib import Path,PurePosixPath
base=Path(sys.argv[1]);dest=Path(sys.argv[2]);payload=Path(__file__).resolve().parent
def sha(data):return hashlib.sha256(data).hexdigest()
def inv(root):
    out={}
    for f in root.rglob("*"):
        assert not f.is_symlink()
        if f.is_file():out[f.relative_to(root).as_posix()]=sha(f.read_bytes())
    return out
def manifest_hash(rows):return sha((json.dumps(rows,indent=2,sort_keys=True)+"\n").encode())
m=json.loads((payload/"overlay-manifest.json").read_text())
assert sha(base.read_bytes())=="93232034a507c877b859d5f3d79ee9148cbf6f97fa60c7600cc6580c12cfc96e"
assert not dest.exists()
with zipfile.ZipFile(base) as z:
    assert z.testzip() is None
    seen=set()
    for x in z.infolist():
        n=PurePosixPath(x.filename);assert not n.is_absolute() and ".." not in n.parts and "\\" not in x.filename
        assert not stat.S_ISLNK(x.external_attr>>16) and x.filename not in seen;seen.add(x.filename)
    z.extractall(dest)
old=inv(dest)
assert len(old)==m["baseFiles"]==835 and manifest_hash(old)==m["baseManifestSHA256"]=="b7a787d33b6360508a76a45185ca554485f1735f86d7213a840c27c3faf7f77b"
expected=dict(old);assert len(m["updates"])==7
for name,row in m["updates"].items():
    assert old.get(name)==row["before"],name
    source=payload/"overlay"/name;assert sha(source.read_bytes())==row["after"],name
    target=dest/name;target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(source,target);expected[name]=row["after"]
actual=inv(dest)
assert actual==expected and len(actual)==m["candidateFiles"]==839 and manifest_hash(actual)==m["candidateManifestSHA256"]
print(json.dumps({"files":len(actual),"updates":m["updates"],"manifestSHA256":manifest_hash(actual),"exact":True},indent=2))
