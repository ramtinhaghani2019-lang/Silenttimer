#!/usr/bin/env python3
"""Replay reviewed exact-source overlays locally for synthetic CI only."""
import hashlib,json,shutil,sys,stat,zipfile
from pathlib import Path,PurePosixPath
base=Path(sys.argv[1]);work=Path(sys.argv[2]);payload=Path(__file__).resolve().parent
def sha(data):return hashlib.sha256(data).hexdigest()
def inv(root):
    out={}
    for f in root.rglob("*"):
        assert not f.is_symlink()
        if f.is_file():out[f.relative_to(root).as_posix()]=sha(f.read_bytes())
    return out
def safe_extract(archive,target):
    assert not target.exists()
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None
        seen=set()
        for x in z.infolist():
            n=PurePosixPath(x.filename)
            assert not n.is_absolute() and ".." not in n.parts and "\\" not in x.filename
            assert not stat.S_ISLNK(x.external_attr>>16) and x.filename not in seen
            seen.add(x.filename)
        z.extractall(target)
manifest=json.loads((payload/"overlay-manifest.json").read_text())
assert sha(base.read_bytes())=="93232034a507c877b859d5f3d79ee9148cbf6f97fa60c7600cc6580c12cfc96e"
safe_extract(base,work/"baseline")
old=inv(work/"baseline")
record=sha((json.dumps(old,indent=2,sort_keys=True)+"\n").encode())
assert len(old)==manifest["baseFiles"]==835 and record==manifest["baseManifestSHA256"]=="b7a787d33b6360508a76a45185ca554485f1735f86d7213a840c27c3faf7f77b"
for mode in ("qa","restore"):
    dest=work/mode;shutil.copytree(work/"baseline",dest);expected=dict(old)
    for name,row in manifest[mode].items():
        assert old.get(name)==row["before"],name
        source=payload/(mode+"-overlay")/name
        assert sha(source.read_bytes())==row["after"],name
        target=dest/name;target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(source,target)
        expected[name]=row["after"]
    assert inv(dest)==expected
    print(json.dumps({"mode":mode,"files":len(expected),"changed":len(manifest[mode]),"exact":True}))
assert len(manifest["qa"])==24 and len(manifest["restore"])==1
assert set(manifest["restore"])=={"app/build.gradle"}
