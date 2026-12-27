"""Exact regular-file inventory against accepted Build307 and reviewed Stage308 overlay."""
import sys,json,hashlib
from pathlib import Path
base=Path(__file__).resolve().parent
root=Path(sys.argv[1]).resolve();mode=sys.argv[2]
assert mode in ("baseline","candidate")
expected=json.loads((base/"base-307-manifest.json").read_text())
assert len(expected)==769
if mode=="candidate":
    for x in json.loads((base/"manifest.json").read_text()):
        assert expected.get(x["path"])==x["before"]
        expected[x["path"]]=x["after"]
    assert len(expected)==770
actual={}
for f in root.rglob("*"):
    assert not f.is_symlink(),"symlink in reviewed source"
    if f.is_file(): actual[f.relative_to(root).as_posix()]=hashlib.sha256(f.read_bytes()).hexdigest()
assert expected.keys()==actual.keys(),("inventory difference",sorted(expected.keys()-actual.keys()),sorted(actual.keys()-expected.keys()))
changed=[n for n in expected if actual[n]!=expected[n]]
assert not changed,("file hash mismatch",changed)
print(json.dumps({"mode":mode,"files":len(actual),"exact":True},sort_keys=True))
