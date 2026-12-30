#!/usr/bin/env python3
import json,sys
from pathlib import Path
r=json.loads(Path(sys.argv[1]).read_text());rows=json.loads(Path(sys.argv[2]).read_text())["artifacts"]
assert r["id"]==52721323483 and r["head_sha"]=="13734466019e84e4a556bba8583192a582f75b59" and r["status"]=="completed"
expected={
"Nexa-FA312-Source":(18228182065,8300120,"sha256:cab3c4f611c42a837b0b4f3d3c227bd7c26a5091fa49b2eeb19dd4928f872d93"),
"Nexa-FA312-Native":(18227923116,14413194,"sha256:08ca971a4815c29af4fd784cdddfe232944990ff0e03a42ba7550cc5ad7e0567"),
"Nexa-FA312-Pilot-Unsigned":(18228832015,20760178,"sha256:6266b4f39374ba8c5d60b0c7d9d4fe67f1400c3474224636cb701e7fe284af22"),
"Nexa-FA312-Upgrade-Baseline-309":(18226974475,8162711,"sha256:eccd044dfe46e50c4db6ab0a7d95abef67e3c8d03d0a63d139f39c5d94de6680"),
"Nexa-FA312-Upgrade-Baseline-311":(18228685828,8246282,"sha256:51591401c00ba6fdbe5e426878ece9cf2e65e2e0fc2dde7cfb1525a2c34540fa")}
for n,(i,s,d) in expected.items():
    hits=[x for x in rows if x["name"]==n]
    assert len(hits)==1 and hits[0]["id"]==i and hits[0]["size_in_bytes"]==s and hits[0]["digest"]==d and not hits[0]["expired"],n
print(json.dumps({"run":r["id"],"commit":r["head_sha"],"artifacts":expected}))
