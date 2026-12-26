"""Home-only premium scope, no changes to original data bindings or destinations."""
from pathlib import Path
import re,hashlib
r=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
m=(r/'MainActivity.java').read_text();p=(r/'R03LuxuryHomeUi.java').read_text()
assert 'R03LuxuryHomeUi.masthead(this)' in m and 'root.addView(masthead' in m
assert m.count('R03LuxuryHomeUi.balanceCard(this,')==6
assert 'R03LuxuryHomeUi.quickAction(this)' in m and 'R03LuxuryHomeUi.bottomNav(this)' in m
assert 'R03LuxuryHomeUi.miniShortcut(this,kind,title)' in m
assert 'R03HomeUi.bottomNav(c)' in p and 'new LayerDrawable' in p
assert 'setOnClickListener' not in p and 'getSharedPreferences' not in p and 'NexaStore' not in p and 'AppPrefs' not in p
# Exact source spans for all existing event and dataset logic from the fully green 280.
for first,last,digest in [('private void chosenHome(', 'private void addMini(', 'a6435f39ff23dacb8695aee33ba4a6b704d90b8f1e6b7c756f0827e04a349a2f'), ('private void addQuick(', 'private void confirmStopTimer(', '30cc005f9ed406667661e64507e82b953b8267ace65d62837fbea794bff1d050'), ('private void confirmStopTimer(', 'private void refresh()', 'e6e2dbf043225294355aad1468573f655fd5b31351043bd0960d8c661f1a5e9f'), ('private void refresh()', None, '7a003f9ba2befb161f0e90a5841f3a015ded2b28014c62eb97e54c0b097df717')]:
    a=m.index(first); b=m.index(last,a) if last else len(m); assert hashlib.sha256(m[a:b].encode()).hexdigest()==digest,first
# Refresh reads/writes and callback sections are deliberately outside the visual builder.
for call in ('PersonalFinanceStore.load(this)','NexaStore.ledgerEntries(this)','NexaStore.ledgerBalance(this,p.id)','AppPrefs.getEndAt(this)','SilentTimerService.ACTION_START','SilentTimerService.ACTION_STOP','HomeSchedule.load(this)','HomePresets.Picker(this,this::chosenHome)','R03HomeUi.setDark(this,!R03HomeUi.dark(this))','HomeLayout.Editor(this).open','startActivity(new Intent(this,VoiceQuickAddActivity.class))','startActivity(new Intent(this,SearchActivity.class))','startActivity(new Intent(this,RemindersActivity.class))'):
    assert call in m,call
# Verify foreground/background endpoint contrasts (including golden quick-action label).
def lum(x):
 rgb=[int(x[i:i+2],16)/255 for i in (0,2,4)]
 return sum(a*b for a,b in zip([v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in rgb],[.2126,.7152,.0722]))
def cr(a,b):
 v=sorted([lum(a),lum(b)]);return (v[1]+.05)/(v[0]+.05)
pairs=[(fg,bg) for fg in ('FFF8E8','F3D7A5','E2DAF6','FFFFFF') for bg in ('211B39','30234F','40336B','48365F','382D51')]+[('211B39','FFE6B9'),('211B39','E5BD79')]
assert all(cr(a,b)>=4.5 for a,b in pairs)
print('PASS: premium home-only layout and existing data/actions; %d new contrast endpoints min %.2f'%(len(pairs),min(cr(*x) for x in pairs)))
