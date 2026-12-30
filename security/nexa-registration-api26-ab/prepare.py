#!/usr/bin/env python3
"""Replay exact 312 or exact R02 315; append only identical failure metadata test instrumentation."""
import hashlib,json,shutil,sys,stat,subprocess,zipfile
from pathlib import Path,PurePosixPath
payload=Path(__file__).resolve().parent
repo=payload.parent.parent
m=json.loads((payload/"manifest.json").read_text())
variant=sys.argv[1];assert variant in ("312","315")
base=Path(sys.argv[2]);dest=Path(sys.argv[3])
def sha(b):return hashlib.sha256(b).hexdigest()
def inv(root):
    out={}
    for f in root.rglob("*"):
        assert not f.is_symlink()
        if f.is_file():out[f.relative_to(root).as_posix()]=sha(f.read_bytes())
    return out
def manifest_hash(rows):return sha((json.dumps(rows,indent=2,sort_keys=True)+"\n").encode())
assert sha(base.read_bytes())==m["source"]["innerSHA256"]
assert not dest.exists()
if variant=="315":
    subprocess.run([sys.executable,str(repo/"security/nexa-315-home-weather-ledger/apply-overlay.py"),str(base),str(dest)],check=True)
else:
    with zipfile.ZipFile(base) as z:
        assert z.testzip() is None
        seen=set()
        for x in z.infolist():
            n=PurePosixPath(x.filename);assert not n.is_absolute() and ".." not in n.parts and "\\" not in x.filename
            assert not stat.S_ISLNK(x.external_attr>>16) and x.filename not in seen;seen.add(x.filename)
        z.extractall(dest)
v=m["variants"][variant];before=inv(dest)
assert len(before)==v["beforeFiles"] and manifest_hash(before)==v["beforeSHA256"]
expected=dict(before)
for name,row in m["updates"].items():
    assert before.get(name)==row["before"],name
    path=dest/name
    if row["before"] is None:
        assert path.name=="RegistrationWindowDiagnostic.java"
        shutil.copyfile(payload/path.name,path)
    else:
        text=path.read_bytes().decode("utf-8")
        old='        throw new AssertionError("Expected visible dialog control: "+text);'
        assert text.count(old)==1
        text=text.replace(old,'        RegistrationWindowDiagnostic.report(inst,page,text,desc);\n'+old)
        if path.name=="NexaLedgerRegistrationTest.java":
            old='        assertNotNull("Expected current actionable dialog control: "+text,target);'
            assert text.count(old)==1
            text=text.replace(old,'        if(target==null)RegistrationWindowDiagnostic.report(inst,page,text,desc);\n'+old)
        else:assert path.name=="FinanceRegistrationFlowTest.java"
        path.write_bytes(text.encode("utf-8"))
    assert sha(path.read_bytes())==row["after"],name
    expected[name]=row["after"]
actual=inv(dest)
assert actual==expected and len(actual)==v["afterFiles"] and manifest_hash(actual)==v["afterSHA256"]
print(json.dumps({"variant":variant,"before":v["beforeSHA256"],"after":manifest_hash(actual),"files":len(actual),"updates":m["updates"],"productUnchanged":True},indent=2))
