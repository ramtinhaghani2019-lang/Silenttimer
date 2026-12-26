"""Presentation-only scope guard; native activity checks run separately."""
from pathlib import Path
import hashlib
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda s:(src/(s+'.java')).read_text()
sha=lambda s:hashlib.sha256(s.encode()).hexdigest()
e=get('EmergencyActivity');s=get('SmartSilentActivity');h=get('SilentHubActivity');u=get('R03OrbitFocusUi')
for page in (e,s,h):
 assert 'R03OrbitHomeUi.applyWindow(this)' in page and 'R03OrbitHomeUi.bg(this)' in page
assert sha(e[e.index('save.setOnClickListener(v->{'):e.index('card.addView(save);')])=='9c84404e152b141de978fa922b11ef2f862bed3312ebce0a6a4d3188681898af'
assert sha(e[e.index('private void dial('):])=='c51a2a8541e0b915ff000234b2c337339df84b8f56953fdb866b3cbbf86d66f5'
assert sha(s[s.index('private void chooseClock()'):])=='1f64e6ac4ab679a10f52e647ddd96a50b53edb937c3571884c498f50ec21c780'
assert 'Intent.ACTION_CALL' not in e
for marker in ('SmartSilentActivity.class','ProfilesActivity.class','AllowedCallsActivity.class','SettingsActivity.class','NexaStore.schedules(this)','NexaStore.profiles(this).size()','NexaStore.smsEnabled(this)'):
 assert marker in h,marker
for marker in ('NexaStore.','AppPrefs.','getSharedPreferences','startActivity','startService','requestPermissions'):
 assert marker not in u,marker
assert 'new String[]{"پروفایل‌ها","زمان‌بندی فعال","کل زمان‌بندی‌ها"}' in h
assert 'new String[]{"کارت اضطراری","مخاطب اول","مخاطب دوم"}' in e
print('PASS: 3 Orbit/classic pages, exact timer and emergency action tails, no data operation in helper')
