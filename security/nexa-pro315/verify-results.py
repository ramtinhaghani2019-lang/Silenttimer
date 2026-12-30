#!/usr/bin/env python3
"""Require all exact expected Android test methods once and no errors/failures/skips."""
import json,sys,shutil
import xml.etree.ElementTree as ET
from pathlib import Path
source=Path(sys.argv[1]);proof=Path(sys.argv[2]);api=sys.argv[3];assert api in ("26","35");proof.mkdir(parents=True,exist_ok=True)
expected=json.loads((Path(__file__).resolve().parent/"expected-tests.json").read_text())[api]
count={"26":30,"35":31}[api]
want={(cls,name) for cls,names in expected.items() for name in names}
found=[];bad=[];suites=[]
reports=sorted(source.rglob("TEST-*.xml"))
for xml in reports:
    shutil.copyfile(xml,proof/xml.name)
    tree=ET.parse(xml)
    suite=tree.getroot();suites.append({k:suite.get(k) for k in ("tests","failures","errors","skipped")})
    for t in tree.iter("testcase"):
        key=(t.get("classname"),t.get("name"));found.append(key)
        if any(t.find(tag) is not None for tag in ("failure","error","skipped")):bad.append(key)
result={"reports":len(reports),"suites":suites,"expected":len(want),"actual":len(found),"unique":len(set(found)),"missing":sorted(want-set(found)),"unexpected":sorted(set(found)-want),"failed_or_skipped":bad}
(proof/"test-gate.json").write_text(json.dumps(result,indent=2)+"\n");print(json.dumps(result))
assert len(reports)==1 and len(want)==count and len(found)==count and set(found)==want and not bad
assert suites[0]["tests"]==str(count) and all(suites[0][k]=="0" for k in ("failures","errors","skipped")),suites
