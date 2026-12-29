from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
a=(p/'AnnualOccasionsActivity.java').read_text()
s=(p/'SearchActivity.java').read_text()
t=(p/'TodayActivity.java').read_text()
l=(p/'TimelineActivity.java').read_text()
assert 'focusedOccasionId' in a and 'if(matches!=1)' in a and 'card.setSelected(true)' in a
assert 'renderLegacy(query,now)' in a and 'requestRectangleOnScreen' in a
assert 'AnnualOccasionsActivity.EXTRA_FOCUS_OCCASION_ID' in s and 'AnnualOccasionsActivity.EXTRA_FOCUS_OCCASION_ID' in t and 'AnnualOccasionsActivity.EXTRA_FOCUS_OCCASION_ID' in l
assert 'AnnualOccasionDates.next(e,todayStart-1)' in l and '!"occasion".equals(e.kind)' in l
assert 'VehicleActivity.serviceIntent(this,s.vehicleId,s.id)' in s and 'HomeCareActivity.EXTRA_FOCUS_HOME_ID' in s and 'CaseActivity.EXTRA_FOCUS_CASE_ID' in s
assert 'NexaListActivity.EXTRA_FOCUS_TODO_ID' in s and 'BillsActivity.EXTRA_FOCUS_BILL_ID' in s
assert 'HorizontalScrollView' not in a and 'HorizontalScrollView' not in s
assert 'private boolean authorized(){return !NexaStore.lockEnabled(this)||SecurityGate.isUnlocked();}' in s
from verify_311_reviewed_source import baseline310
old=baseline310('AnnualOccasionsActivity',a)
assert sha256(old[old.index('    private void open(OccasionStore.Occasion e)'):].encode()).hexdigest()=='5bf7cb1d33655ec5e197940035b07c11a2b0ddc1a5ed60660c2e322eba8b3ba8'
print('PASS: existing annual actions exact, unique read-only occasion focus, real search/agenda routes and visible filters')
