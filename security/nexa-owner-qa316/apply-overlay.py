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
assert sha(base.read_bytes())=="59ddca573712451e4487b553f62fcff49364a770a9613fac5040a0f0279a7c53"
safe_extract(base,work/"baseline")
old=inv(work/"baseline")
record=sha((json.dumps(old,indent=2,sort_keys=True)+"\n").encode())
assert len(old)==manifest["baseline"]["files"]==848 and record==manifest["baseline"]["canonical"]=="51ec577a1683466a22630f95506231146701d57c88e5bff001641e6b48918824"
for mode in ("qa","restore"):
    dest=work/mode;shutil.copytree(work/"baseline",dest);expected=dict(old)
    key={"qa":"qa316","restore":"secure317"}[mode]
    for name,row in manifest[key]["overlay"].items():
        assert old.get(name)==row["before"],name
        source=payload/(mode+"-overlay")/name
        assert sha(source.read_bytes())==row["after"],name
        target=dest/name;target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(source,target)
        expected[name]=row["after"]
    assert inv(dest)==expected
    assert len(expected)==manifest[key]["files"]
    assert sha((json.dumps(expected,indent=2,sort_keys=True)+"\n").encode())==manifest[key]["canonical"]
    print(json.dumps({"mode":mode,"files":len(expected),"changed":len(manifest[key]["overlay"]),"exact":True}))
assert len(manifest["qa316"]["overlay"])==24 and len(manifest["secure317"]["overlay"])==1
assert set(manifest["secure317"]["overlay"])=={"app/build.gradle"}
