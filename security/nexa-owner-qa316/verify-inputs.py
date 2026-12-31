#!/usr/bin/env python3
import json,sys
from pathlib import Path
r=json.loads(Path(sys.argv[1]).read_text());rows=json.loads(Path(sys.argv[2]).read_text())["artifacts"]
assert r["id"]==52864889674 and r["head_sha"]=="a699df0169fe81e17b1887253ccbc3af33897d47" and r["status"]=="completed" and r["conclusion"]=="failure"
# Original 28/29 is preserved; pinned binaries separately validated in R03 acceptance.
expected={
"Nexa-FA315-Source":(18288306247,8347158,"sha256:6f7997ff04b8f33f2dc6e8a2a3dda90651f354739d91a35443b399bfdf75e135"),
"Nexa-FA315-Native":(18288262711,14413192,"sha256:f6ab7c9184bfdc93420e714fe8beb2d4ce79ce31ee5b4cb222ac65bf4265ac2d"),
"Nexa-FA315-Pilot-Unsigned":(18288885688,20760005,"sha256:ae6c2c9bac591301bf3477fa9549d463843432e4a4e77869f047d0455a9e92ab")}
for n,(i,s,d) in expected.items():
    hits=[x for x in rows if x["name"]==n]
    assert len(hits)==1 and hits[0]["id"]==i and hits[0]["size_in_bytes"]==s and hits[0]["digest"]==d and not hits[0]["expired"],n
print(json.dumps({"run":r["id"],"commit":r["head_sha"],"artifacts":expected}))
