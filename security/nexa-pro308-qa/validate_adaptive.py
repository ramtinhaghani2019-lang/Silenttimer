import json,sys
from pathlib import Path
p=Path(sys.argv[1])
r=json.loads((p/"adaptive-release-audit.json").read_text())
modes={"orbit-dark","orbit-light","classic-dark","classic-light"}
roles={"directory","today","timeline","quick","finance","allowed-calls","unlock","settings"}
assert r["version"]==308 and r["profile"] in {"narrow","large"}
profile=r["profile"]; expected=(320,1.0,720) if profile=="narrow" else (360,1.5,810)
assert (r["screenWidthDp"],r["fontScale"],r["displayWidthPixels"])==expected and r["densityDpi"]==360 and r["screenHeightDp"]>0 and r["displayHeightPixels"]>0
device=(p/"device-config.txt").read_text()
size="720x1440" if profile=="narrow" else "810x1620"
assert "disposable GitHub Actions emulator: emulator-5554" in device and ("profile: "+profile) in device
assert ("Override size: "+size) in device and "Override density: 360" in device and device.strip().endswith("34")
assert r["expectedEntrances"]==r["completedEntrances"]==32 and r["exactAgendaRoutes"]==8
assert r["screenshots"]==0 and r["secureDraws"]==0 and not list(p.rglob("*.png"))
assert len(r["routes"])==32 and {(x["mode"],x["role"]) for x in r["routes"]}=={(m,k) for m in modes for k in roles}
assert len(r["flows"])==4 and {x["mode"] for x in r["flows"]}==modes and all(x["primaryNavChain"] and x["shoppingSameQuery"] and x["domainUnchanged"] for x in r["flows"])
assert len(r["dialogs"])==12 and {(x["mode"],x["kind"]) for x in r["dialogs"]}=={(m,k) for m in modes for k in {"shopping","finance","initial-permissions"}}
assert all(x["actualTitle"] and x["oneActualNegativeAction"] and x["cancelWidthDp"]>0 and x["cancelHeightDp"]>0 for x in r["dialogs"])
fields=("under48dp","smallWithTouchDelegate","missingAccessibleLabel","ellipsized","clipped","contrastBelowThreshold","horizontalBounds","actionOverlap")
summary={"profile":profile,"runtimeWidthDp":r["screenWidthDp"],"runtimeHeightDp":r["screenHeightDp"],"runtimeFontScale":r["fontScale"],"entrances":32,"actualNegativeActions":12,"routes":[]}
totals={k:0 for k in fields+("controls","textViews","contrastChecked","contrastUnknown")}
for x in r["routes"]:
 assert x["actualWidthDp"]==expected[0] and x["actualFontScale"]==expected[1] and x["contentWidthDp"]>0 and x["contentHeightDp"]>0 and x["rtl"] and x["headingObserved"]
 if x["role"] in {"finance","unlock","settings"}: assert x["secure"]
 if x["role"]=="directory": assert x["reachableCatalogTiles"]==23
 if x["role"] in {"today","timeline"}:
  assert x["syntheticLongRecordReachable"] and x["exactOriginalTodoRoute"] and x["consumedExtraAbsent"] and x["exactUniqueSelectedRow"]
  fit=x["agendaTitleFit"]; assert fit["completeExactText"] and fit["maxLines"]>2 and fit["lineCount"]>0 and fit["layoutHeightPx"]<=fit["availableHeightPx"]+1 and fit["fullyVisibleAfterReveal"] and fit["noEllipsis"]
  assert fit["eventRowHeightDp"]>=76
  if profile=="large": assert fit["lineCount"]>2 and fit["eventRowHeightDp"]>76
  assert x["metrics"]["clipped"]==0 and x["metrics"]["ellipsized"]==0
 if x["role"]=="quick": assert x["reachableQuickChoices"]==14
 if x["role"]=="allowed-calls": assert x["statusControlsReachable"]
 if x["role"]=="unlock": assert x["emptyProtectedField"]
 if x["role"]=="settings": assert x["visibleBiometricChecklist"] and "expandedChecklistMetrics" in x
 for m in [x["metrics"]]+([x["expandedChecklistMetrics"]] if x["role"]=="settings" else []):
  assert m["controls"]>0 and m["textViews"]>0 and m["contrastChecked"]+m["contrastUnknown"]==m["textViews"]
  for k in totals: totals[k]+=m[k]
  summary["routes"].append({"mode":x["mode"],"role":x["role"],"stage":m["stage"],"counts":{k:m[k] for k in fields},"findings":m["findings"]})
summary["totals"]=totals
summary["agendaTitleFits"]=[{"mode":x["mode"],"role":x["role"],**x["agendaTitleFit"],"exactOriginalTodoRoute":x["exactOriginalTodoRoute"],"consumedExtraAbsent":x["consumedExtraAbsent"],"exactUniqueSelectedRow":x["exactUniqueSelectedRow"]} for x in r["routes"] if x["role"] in {"today","timeline"}]
assert len(summary["agendaTitleFits"])==8
summary["smallDialogControls"]=[{"mode":x["mode"],"kind":x["kind"],"widthDp":x["cancelWidthDp"],"heightDp":x["cancelHeightDp"]} for x in r["dialogs"] if min(x["cancelWidthDp"],x["cancelHeightDp"])<47.5]
summary["zeroMeasuredFindings"]=all(totals[k]==0 for k in fields) and not summary["smallDialogControls"]
summary["limitations"]=r["limitations"]+" Unknown gradients not claimed; expanded Settings measurement includes repeated underlying hierarchy."
(p/"adaptive-summary.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding="utf-8")
print("AUDIT COMPLETE",profile,"32 real entries, 8 exact full-wrap agenda routes, 12 actual negatives, full no-write flows. Findings are not a release pass.",json.dumps(totals), "small dialog controls",len(summary["smallDialogControls"]))
