import sys,json
from pathlib import Path
p=Path(sys.argv[1]);profile=sys.argv[2];assert profile in {"settings","home"}
r=json.loads((p/f"appearance-{profile}.json").read_text())
assert r["version"]==309 and r["syntheticOnly"] and not r["secureCapture"] and not r["draw"] and not r["permissionGrant"]
expected={"home-start-local-midnight-only","same-home-refresh-after-explicit-apply"} if profile=="home" else {
 "search-open-raw","visual-cancel","visual-default-noop","appearance-false-true","appearance-false-false","appearance-true-true","appearance-true-false",
 "preset-cancel","preset-default-noop","preset-custom","preset-personal","preset-money","preset-work","preset-health","preset-minimal",
 "custom-cancel","custom-noop","schedule-cancel","schedule-noop","custom-explicit-save","schedule-explicit-save","manual-override","stale-visual","parent-draft-preserved","revoked-no-write"
}
checks=r["checks"];assert len(checks)==len(expected) and {x["case"] for x in checks}==expected and all(x["passed"] is True for x in checks)
print(f"PASS exact {profile}: {len(checks)} actual cases, no captures/draw, no permission grants")
