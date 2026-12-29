"""Apply/recheck the reviewed Build310 overlay after exact green Build309."""
import sys,json,hashlib,shutil
from pathlib import Path,PurePosixPath
stage=Path(__file__).resolve().parent
prior308=stage.parent/'nexa-pro308'
prior309=stage.parent/'nexa-pro309'
root=Path(sys.argv[1]).resolve();mode=sys.argv[2]
assert mode in ('baseline','apply','candidate')
sha=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
expected=json.loads((prior308/'base-307-manifest.json').read_text())
assert len(expected)==769
for prior,count in ((prior308,770),(prior309,775)):
    for x in json.loads((prior/'manifest.json').read_text()):
        assert expected.get(x['path'])==x['before']
        expected[x['path']]=x['after']
    assert len(expected)==count
overlay=json.loads((stage/'manifest.json').read_text())
paths=set()
for x in overlay:
    n=x['path'];p=PurePosixPath(n)
    assert not p.is_absolute() and '..' not in p.parts and n not in paths
    assert expected.get(n)==x['before']
    assert sha(stage/'overlay'/n)==x['after']
    paths.add(n)
assert {f.relative_to(stage/'overlay').as_posix() for f in (stage/'overlay').rglob('*') if f.is_file()}==paths
def verify(want):
    actual={}
    for f in root.rglob('*'):
        assert not f.is_symlink(),str(f)
        if f.is_file(): actual[f.relative_to(root).as_posix()]=sha(f)
    assert actual.keys()==want.keys(),('inventory mismatch',sorted(want.keys()-actual.keys()),sorted(actual.keys()-want.keys()))
    mismatch=[n for n in actual if actual[n]!=want[n]]
    assert not mismatch,('hash mismatch',mismatch)
if mode!='candidate':verify(expected)
if mode=='apply':
    for x in overlay:
        out=root/x['path'];out.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(stage/'overlay'/x['path'],out)
if mode!='baseline':
    for x in overlay:expected[x['path']]=x['after']
    verify(expected)
print(json.dumps({'mode':mode,'files':len(expected),'overlay':len(paths),'exact':True},sort_keys=True))
