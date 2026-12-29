import json,sys
from pathlib import Path
p=Path(sys.argv[1])
part=sys.argv[2]
report=json.loads((p/(part+".json")).read_text())
assert report["version"]==311 and report["screenshots"]==0 and report["secureDraws"]==0
assert not list(p.rglob("*.png"))
modes={"orbit-dark","orbit-light","classic-dark","classic-light"}
groups={
 "finance-docs":{"PersonalFinanceActivity","LedgerActivity","BillsActivity","DocsActivity","SharedEntitiesActivity","CaseActivity"},
 "planning-life":{"RemindersActivity","AnnualOccasionsActivity","NexaListActivity","TimelineActivity","MedicineActivity","GarageActivity","HomeCareActivity"},
 "tools":{"SilentHubActivity","EmergencyActivity","SearchActivity","HistoryActivity","SettingsActivity"}
}
keys=["controls","under48dp","smallWithTouchDelegate","missingAccessibleLabel","textViews","ellipsized","clipped","contrastChecked","contrastBelowThreshold","contrastUnknown"]
if part in groups:
    assert report["syntheticBuiltInProfilesPrepared"]==(part=="tools")
    expected={(s,m,t) for s in groups[part] for m in modes for t in (("missing-default","existing-nondefault") if s=="SettingsActivity" else ("ordinary",))}
    rows=report["routes"]
    assert report["expectedEntrances"]==report["completedEntrances"]==len(expected)==len(rows)
    assert {(r["route"],r["mode"],r["scenario"]) for r in rows}==expected
    for r in rows:
        assert r["completed"] and r["actualTitleAndRole"] and r["returnedToSameDirectoryQueryAndCategory"]
        assert r["widthDp"]>0 and r["fontScale"]>0
        if r["route"] in {"PersonalFinanceActivity","SettingsActivity"}: assert r["secure"]
        if r["route"]=="SettingsActivity": assert r["actualSettingsUnlock"] and r["selectedDurationMatchesScenario"]
        if r["scenario"]=="missing-default":
            assert r["route"]=="SettingsActivity" and not r["domainReadOnly"] and r["defaultMaterialization"] and r["onlyEffectivePreferenceChange"]=="alarm_ring_duration_ms" and not r["stages"]
        else:
            assert r["domainReadOnly"] and len(r["stages"])==1 and all(k in r["stages"][0] for k in keys)
            if r["scenario"]=="existing-nondefault": assert r["existingNondefaultPreserved"]
    summary={}
    for s in sorted(groups[part]):
        stages=[t for r in rows if r["route"]==s for t in r["stages"]]
        summary[s]={k:sum(t[k] for t in stages) for k in keys}
        summary[s]["horizontalBounds"]=sum(f["issue"]=="child_horizontal_bounds_exceeded" for t in stages for f in t["findings"])
        summary[s]["distinctFindingPaths"]=len({(f["path"],f["class"],f["issue"]) for t in stages for f in t["findings"]})
    if part=="tools": summary["settingsDurationAudit"]={"absentDefaultMaterializations":sum(r.get("defaultMaterialization",False) for r in rows),"existingNondefaultPreserved":sum(r.get("existingNondefaultPreserved",False) for r in rows),"exactOneMeasuredHierarchyPerMode":True}
    print("PASS complete actual route evidence, including explicit Settings default materialization (not no-write). Visual measurements are observations, not compliance.",len(rows))
    for route in sorted(groups[part]):
        item=summary[route]
        assert all(item[k]==0 for k in ("under48dp","missingAccessibleLabel","ellipsized","clipped","contrastBelowThreshold","horizontalBounds")), (route,item)
    print("PASS strict scoped measured target sizes/labels/known contrast/bounds; unknown gradients separate.")
    print(json.dumps(summary))
else:
    assert part=="user-flows"
    ids={"personal_finance","bills","ledger","assets","reminder","todo","shopping","occasion","medicine","docs","case","homecare","vehicle","voice"}
    rows=report["quickRoutes"]
    assert report["expectedEntrances"]==report["completedEntrances"]==len(rows)==56
    assert {(r["id"],r["mode"]) for r in rows}=={(i,m) for i in ids for m in modes}
    for r in rows:
        assert r["completed"] and r["sameQuery"] and r["domainReadOnly"]
        assert r["formRoleMatchesLabel"]
        if r["id"]=="shopping": assert r["actualFormTitle"]=="ساخت لیست و ثبت اولین قلم" and r["emptyListCombinedItemForm"]
        if r["id"]=="voice": assert r["secureActivity"]
    nav=report["primaryNavFlows"];today=report["todayFlows"];finance=report["financeFlows"]
    assert len(nav)==4 and {r["mode"] for r in nav}==modes
    for r in nav: assert not r["homeLaunchTested"] and r["domainReadOnly"] and r["completedTabs"]==["بخش‌ها","امروز","ثبت سریع","مالی"] and len(r["measuredTabs"])==4
    assert len(today)==12 and {(r["mode"],r["kind"]) for r in today}=={(m,k) for m in modes for k in ("reminder","todo","bill")}
    assert all(r["exactSyntheticRecord"] and r["domainReadOnly"] for r in today)
    assert len(finance)==4 and {r["mode"] for r in finance}==modes and all(r["firstRegistrationFromPrimaryFinance"] and r["cancelledNoWrite"] for r in finance)
    summary={"quickActualForms":56,"quickFormRoleMismatches":sum(not r["formRoleMatchesLabel"] for r in rows),"distinctQuickMismatchIDs":sorted({r["id"] for r in rows if not r["formRoleMatchesLabel"]}),"primaryActualChains":len(nav),"todayExactFlows":len(today),"financeCancelFlows":len(finance),"homeLaunchTested":False,"primaryMetrics":{x:{k:sum(s[k] for r in nav for s in r["measuredTabs"] if s["stage"]==x) for k in keys} for x in ("directory","today","quick","finance")}}
    for r in nav:
        for stage in r["measuredTabs"]:
            assert all(stage[k]==0 for k in ("under48dp","missingAccessibleLabel","ellipsized","clipped","contrastBelowThreshold")),stage
            assert not any(f["issue"]=="child_horizontal_bounds_exceeded" for f in stage["findings"])
    assert summary["quickFormRoleMismatches"]==0 and not summary["distinctQuickMismatchIDs"]
    print("PASS primary measured checks and direct shopping item form corrected.")
    print("PASS complete actual form role evidence: zero mismatch across 56 launches.")
    print(json.dumps(summary,ensure_ascii=False))
(p/"audit-summary.json").write_text(json.dumps(summary,indent=2,ensure_ascii=False))
