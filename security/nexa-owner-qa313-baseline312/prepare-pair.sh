#!/usr/bin/env bash
set -euo pipefail
# Exact previous output is read-only. Substitute ONLY new synthetic fixture in disposable pair directory.
python3 - <<'PY2'
from pathlib import Path
import hashlib,shutil
sha=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
original=Path("r03-pair")
expected={"QA313-unsigned.apk":"e43eca687fee993ec2b7e4107a31fe72a901de1852517b412db58460419d268f","secure314-unsigned.apk":"95707131dda80336be1b442d9b6e60e22fc9e2a49ad6948760eb75c0cbcaf0c6","fixture-test.apk":"9314f860c2b139abdf908821ce1bdfe21d1b4a8a64abc7f735a102b3baccf8fd"}
for n,h in expected.items():assert sha(original/n)==h,n
fixture=Path("fixture-output/fixture-test.apk")
digest=sha(fixture)
assert Path("fixture-output/SHA256SUMS").read_text()==digest+"  fixture-test.apk\n"
pair=Path("pair");pair.mkdir()
for n in ("QA313-unsigned.apk","secure314-unsigned.apk"):shutil.copyfile(original/n,pair/n);assert sha(pair/n)==expected[n]
shutil.copyfile(fixture,pair/"fixture-test.apk");assert sha(pair/"fixture-test.apk")==digest
(pair/"SHA256SUMS").write_text("".join(sha(pair/n)+"  "+n+"\n" for n in expected))
print("R03 candidate pair unchanged; amended fixture only SHA256="+digest)
PY2
