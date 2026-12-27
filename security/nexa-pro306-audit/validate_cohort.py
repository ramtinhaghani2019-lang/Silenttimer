import json,sys
from pathlib import Path
p=Path(sys.argv[1]);r=json.loads((p/"legacy-cohort-audit.json").read_text())
assert r["version"]==305 and r["sourceCount"]==31 and r["sourceLegacyBirthdays"]==12 and r["sourceLegacyAnniversaries"]==3 and r["expectedEligibleMissing"]==23
device=(p/"device-config.txt").read_text()
assert "disposable GitHub Actions emulator: emulator-5554" in device and "profile: cohort" in device and device.strip().endswith("34")
assert r["syntheticOnly"] and r["screenshots"]==0 and r["secureDraws"]==0 and not list(p.rglob("*.png"))
for k in ["actualPreviewCancelNoWrite","actualSecondConfirmation","only23PausedAdded","existingAndOtherDomainsPreserved","sourceFileUnchanged","noReminderPendingIntents","actual15LegacyRowsNoConversion","actualOriginalRecoveredReminderRoute","completed"]: assert r[k]
print("AUDIT COMPLETE: synthetic 31 old rows, 23 paused-only additions, 15 actual legacy rows and exact original editor route; no real user file or device.")
