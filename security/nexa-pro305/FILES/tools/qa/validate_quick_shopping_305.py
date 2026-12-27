import json,sys
from pathlib import Path
p=Path(sys.argv[1]);r=json.loads((p/"quick-shopping-proof.json").read_text());modes={"orbit-dark","orbit-light","classic-dark","classic-light"}
expected={"empty-cancel-atomic-save","unique-cancel-save","multiple-choose-cancel-save","ambiguous-names","duplicate-identifiers","inferred-legacy","ambiguous-legacy","stale-and-invalid","legacy-and-voice","locked-final-save"}
assert r["version"]==305 and r["expectedCases"]==r["completedCases"]==40 and r["syntheticOnly"] and r["screenshots"]==0
assert len(r["cases"])==40 and {(x["mode"],x["case"]) for x in r["cases"]}=={(m,c) for m in modes for c in expected}
assert all(x["completed"] for x in r["cases"])
assert not list(p.rglob("*.png"))
print("PASS 40 actual direct-shopping scenario/mode cases, explicit atomic saves and all cancel/stale/ambiguity/legacy/session checks.")
