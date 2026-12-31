#!/usr/bin/env python3
import hashlib,json,stat,sys,zipfile
from pathlib import Path
sha=lambda b:hashlib.sha256(b).hexdigest()
root=Path(sys.argv[1]);old=root/"app/build/outputs/apk/release/app-release-unsigned.apk"
assert sha(old.read_bytes())=="22d51ecd453c35e1ccfb3a4e227b80fe627917963e11ab52f0b1e1a4ff3d9e41"
raw=(root/"pilot-native.json").read_bytes()
assert sha(raw)=="2b29b88af933fc64c97fb0ebe15ec6917458e8c11f889bfb9bbb64516220e6e2"
expected={k:v["sha256"] for k,v in json.loads(raw).items()}
assert len(expected)==19
for p in [old]+list(map(Path,sys.argv[2:])):
    with zipfile.ZipFile(p) as z:
        assert z.testzip() is None and len(set(z.namelist()))==len(z.namelist())
        actual={n:sha(z.read(n)) for n in z.namelist() if n.startswith(("lib/","assets/tessdata/")) and not n.endswith("/")}
        assert actual==expected,(p,set(actual)^set(expected),[k for k in actual.keys()&expected.keys() if actual[k]!=expected[k]])
    print(f"PASS exact 19 native/tessdata entries: {p.name}")
