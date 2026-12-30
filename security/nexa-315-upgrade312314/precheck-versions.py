#!/usr/bin/env python3
"""Fail before emulator if an exact upgrade fixture lost any permitted prior/version/branch guard."""
from pathlib import Path
import sys,re,json
root=Path(sys.argv[1]);prior312=Path(sys.argv[2]);prior314=Path(sys.argv[3]);f=root/'tools/release_remediation_upgrade'
all_prior={297,298,299,300,302,304,305,307,308,309,310,311,312,314};archive=all_prior-{297,298};annual={310,311,312,314};receipt={312,314}
def nums(s,var):return set(map(int,re.findall(r'\b'+var+r'==(\d+)',s)))
def conditions(s,var):return [nums(x,var) for x in re.findall(r'if\(([^\n{]*?)\)\s*\{',s) if re.search(r'\b'+var+r'==\d+',x)]
def assertset(s,var):
 m=re.findall(r'assertTrue\(('+var+r'==\d+(?:\|\|'+var+r'==\d+)*)\);',s);assert len(m)==1,(var,m);assert nums(m[0],var)==all_prior
rr=(f/'ReleaseRemediationUpgradeFixture.java').read_text();tr=(f/'TransferFixture.java').read_text();an=(f/'AnnualOccasionUpgrade311Fixture.java').read_text();script=(root/'tools/run_release_remediation_upgrade.sh').read_text();pilot=(root/'tools/test_pilot_upgrade.sh').read_text()
assertset(rr,'expected');assertset(rr,'prior');assertset(tr,'prior')
assert set(map(frozenset,conditions(rr,'expected')))==set(map(frozenset,[archive,annual,receipt]));assert set(map(frozenset,conditions(rr,'prior')))==set(map(frozenset,[archive,receipt]));
assert 'boolean hasArchive=prior!=297&&prior!=298;' in tr and tr.count('if(hasArchive)')==2
assert 'boolean hasReceiptExport=prior==312||prior==314;' in tr and tr.count('if(hasReceiptExport)')==3
assert 'if(prior==311){' in tr and 'if(prior==311)assertEquals("legacy 311 export must retain new receipt ledger byte-for-byte"' in tr
assert 'assertFalse(nexa.has(ReceiptLotCodec.KEY))' in tr and 'assertEquals("exact source receipt backup",priorReceipt,nexa.getString(ReceiptLotCodec.KEY))' in tr
for label in ['restored receipt byte-for-byte','re-exported receipt byte-for-byte','review must not write receipt','exact source backup ','restored ','re-exported ']:assert label in tr
assert set(map(int,re.findall(r'"(\d+)"\.equals\(prior\)',an)))==annual
for text in [rr,tr,an]:assert 'assertEquals(315,BuildConfig.VERSION_CODE)' in text and 'nexaExpectedPrior' in text
for text in [script,pilot]:
 matches=re.findall(r'case "\$expected" in ([\d|]+)\)',text);assert len(matches)==1 and set(map(int,matches[0].split('|')))==all_prior
assert script.count('"$expected" == "310" || "$expected" == "311" || "$expected" == "312" || "$expected" == "314"')==2
for method in ['ReleaseRemediationUpgradeFixture#seedOnPriorBuild','ReleaseRemediationUpgradeFixture#readAfterBuild315','AnnualOccasionUpgrade311Fixture#actualPriorRawPreservedAfterInPlaceUpgrade','TransferFixture#readPreviousExport']:
 assert script.count('adb shell am instrument -w -e nexaExpectedPrior "$expected" -e class com.example.silenttimer.'+method)==1,method
assert "versionCode='315'" in script and 'versionCode=315 ' in pilot
for base,code,name in [(root,315,'5.4.293'),(prior312,312,'5.4.290'),(prior314,314,'5.4.292')]:
 text=(base/'app/build.gradle').read_text();assert re.findall(r'^\s*versionCode\s+(\d+)\s*$',text,re.M)==[str(code)];assert re.findall(r'^\s*versionName\s+"([^\"]+)"\s*$',text,re.M)==[name]
print(json.dumps({'allPrior':sorted(all_prior),'archive':sorted(archive),'annual':sorted(annual),'receiptPresent':sorted(receipt),'legacyReceiptAbsentRetained':[311],'explicitPriorBoundMethods':4,'targetVersion':315,'priorVersions':[312,314],'exact':True},indent=2))
