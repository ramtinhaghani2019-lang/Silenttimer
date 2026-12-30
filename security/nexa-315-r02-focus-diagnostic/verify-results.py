#!/usr/bin/env python3
"""Keep strict original nine full-class methods, even on failure; no pass by diagnostic."""
import json,shutil,sys,xml.etree.ElementTree as ET
from pathlib import Path
src=Path(sys.argv[1]);proof=Path(sys.argv[2]);reports=list(src.rglob('TEST-*.xml'));assert len(reports)==1,reports
shutil.copyfile(reports[0],proof/'actual-focus.xml')
expected={
'NexaResumeExpiryTest':{'actualExpiredAssetsHistoryReturnsOnlyAfterPin','actualExpiredReceiptModalRetiredAndCancelDoesNotReopen'},
'NexaReceiptExactUiTest':{'actualReceiptPurchaseAndPartialSaleExactRialAmountsAfterReview'},
'NexaReceiptBackupSafetyTest':{'actualStaleReviewedPlanAndStaleWriteCannotEraseNewSale','actualEncryptedAppendRoundTripAndLegacyAbsence','actualMalformedUnknownAndDestructiveRestoreRejectedWithoutWrites'},
'NexaBiometricLifecycleTest':{'actualRepeatedHomeReturnRecreatesUnlockAndDoesNotExitAfterSuccess'},
'R03OrbitLoginUiTest':{'actualUnlockEntryReadOnlyAndSecure','nativeEmptyLoginFitsReducedViewportBothModes'}}
want={('com.example.silenttimer.'+c,n) for c,names in expected.items() for n in names}
suite=ET.parse(reports[0]).getroot();found=[];bad=[]
for t in suite.iter('testcase'):
 key=(t.get('classname'),t.get('name'));found.append(key)
 if any(t.find(tag) is not None for tag in ('failure','error','skipped')):bad.append(key)
(proof/'result.json').write_text(json.dumps({'tests':suite.get('tests'),'failures':suite.get('failures'),'errors':suite.get('errors'),'skips':suite.get('skipped'),'missing':sorted(want-set(found)),'unexpected':sorted(set(found)-want),'bad':bad},indent=2)+'\n')
assert suite.get('tests')=='9' and len(found)==len(want)==9 and set(found)==want and not bad and all(suite.get(k)=='0' for k in ('failures','errors','skipped')),suite.attrib
