"""Exact reverse guard for measured Stage307 title-only presentation correction."""
from pathlib import Path
import hashlib
root=Path(__file__).resolve().parents[1]
base=root/"app/src/main/java/com/example/silenttimer"
def sha(b):return hashlib.sha256(b).hexdigest()
a=(base/"NexaAgendaUi.java").read_bytes()
assert sha(a)=="3b52b32d87d8d2bacb03e3435a1cabfd1cc2d2505e8d3be451a8c3651437a3fb"
needle=b"head.setTextSize(13.5f);"
assert a.count(needle)==1 and b"head.setMaxLines(2);" not in a
assert sha(a.replace(needle,needle+b"head.setMaxLines(2);"))=="0336dd20996b6c4179bc331c31e227b6d131daad1caef624d60b4bf5d9bbda26"
assert b"sub.setMaxLines(2);" in a
assert sha((base/"TodayActivity.java").read_bytes())=="e1e440b8ceaec049be4eab5a59f9b83a859a7a7a7f838479922afb31c10d780b"
assert sha((base/"TimelineActivity.java").read_bytes())=="7b0874ecadac7dc1d67ed1a7e384c101e578dbcfcf9777780db4de54dccb8549"
print("PASS exact reverse guard: only agenda title line cap removed; shared callsites and subtitle unchanged.")
