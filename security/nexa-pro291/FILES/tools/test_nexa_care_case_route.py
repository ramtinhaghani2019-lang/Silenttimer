"""Exact existing forms and read-only identity focus for case/home care."""
from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]
src=p/'app/src/main/java/com/example/silenttimer'
get=lambda s:(src/(s+'.java')).read_text()
case=get('CaseActivity');home=get('HomeCareActivity');today=get('TodayActivity');timeline=get('TimelineActivity')
assert 'EXTRA_FOCUS_CASE_ID="nexa.focus_case_id"' in case
assert 'EXTRA_FOCUS_HOME_ID="nexa.focus_home_id"' in home
assert 'if(matched!=1){focusedCaseId=null;pendingCaseScroll=false;}' in case
assert 'if(matched!=1){focusedHomeId=null;pendingHomeScroll=false;}' in home
assert 'card.setSelected(true)' in case and 'c.setSelected(true)' in home
assert 'requestRectangleOnScreen' in case and 'requestRectangleOnScreen' in home
assert 'HorizontalScrollView' not in case and 'nexa_case_filter_' in case
assert 'onResume(){super.onResume();render();}' in home
for body in (today,timeline):
 assert 'CaseOverviewPolicy.shownDate(x.whenMillis,x.recurrence,now)' in body
 assert 'CaseActivity.EXTRA_FOCUS_CASE_ID' in body and 'HomeCareActivity.EXTRA_FOCUS_HOME_ID' in body
assert sha256(case[case.index('    private EditText field('):case.index('    private void render()')].encode()).hexdigest()=='e2db0d9c92965dc79fd9913b2bbf9db1d2597de6396ecc36caf5b30f6055f953'
assert sha256(home[home.index('    private EditText field('):home.index('    private void render()')].encode()).hexdigest()=='ffb7605d883ffcda6e7ee434d1c20ccf885f372b145e93097b6eacc26be358d2'
print('PASS: unchanged forms and explicit actions; unique read-only case/home focus and consistent projected date')
