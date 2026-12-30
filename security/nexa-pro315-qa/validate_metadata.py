import json,sys
from pathlib import Path
p=Path(sys.argv[1]);r=json.loads((p/"final-screen-metadata.json").read_text())
modes={"orbit-dark","orbit-light","classic-dark","classic-light"}
roles={"allowed-calls","today","finance","directory","quick"}
assert r["version"]==315 and r["expectedStates"]==r["completedStates"]==40
assert r["screenshots"]==0 and r["secureDraws"]==0 and not list(p.rglob("*.png"))
assert r["homeLaunchExcluded"] and r["inheritedHomeCommit"]=="40a6c847663a0c5b87804305bf1ddabbf217f44d"
assert len(r["states"])==40 and {(x["mode"],x["role"],x["stage"]) for x in r["states"]}=={(m,k,s) for m in modes for k in roles for s in {"top","bottom"}}
assert all(x["headingObserved"] and x["contentWidth"]>0 and x["contentHeight"]>0 and x["edgeReached"] for x in r["states"])
assert all(x["secure"] for x in r["states"] if x["role"]=="finance")
assert len(r["settings"])==4 and {x["mode"] for x in r["settings"]}==modes and all(x["visibleBiometricChecklist"] and x["secure"] and x["readOnly"] for x in r["settings"])
print("PASS 40 actual normal-width route states and 4 visible setup checklists, no capture/draw; unchanged Home inherited.")
