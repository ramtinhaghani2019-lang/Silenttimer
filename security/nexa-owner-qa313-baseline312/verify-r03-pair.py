#!/usr/bin/env python3
"""Pin already-built exact R03 pair. Never rebuild, distribute, or modify it."""
import json,sys
from pathlib import Path
r=json.loads(Path(sys.argv[1]).read_text())
rows=json.loads(Path(sys.argv[2]).read_text())["artifacts"]
assert (r["id"],r["head_sha"],r["status"],r["conclusion"])==(52739123115,"b47580788074323e0122e60af6926cc7547e1fcc","completed","failure")
hits=[x for x in rows if x["name"]=="OwnerQa313-Secure314-CI-Unsigned-NotForDelivery"]
assert len(hits)==1
p=hits[0]
assert (p["id"],p["size_in_bytes"],p["digest"],p["expired"])==(18236257663,42984403,"sha256:00e180b29acd0657ab66a18dc486f9725c82bea89972dc22066106bb939941ee",False)
print("Pinned R03 pair artifact 18236257663; previous transition run FAILED; baseline only")
