"""Orbit presentation contract, exact previously verified behavior spans."""
from pathlib import Path
import hashlib
r=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
m=(r/'MainActivity.java').read_text();p=(r/'R03OrbitHomeUi.java').read_text()
assert 'R03OrbitHomeUi.masthead(this)' in m and 'R03OrbitHomeUi.agenda(this)' in m
assert m.count('R03OrbitHomeUi.balanceCard(this,')==6
assert 'R03OrbitHomeUi.personalPair(this,personalGrid,budget,expense)' in m
assert 'screen.addView(quickAdd,1,quickParams)' not in m
assert 'R03OrbitHomeUi.bottomNav(this)' in m and 'NexaPrimaryNav.render(c,NexaPrimaryNav.Tab.HOME)' in p
assert 'R03OrbitHomeUi.miniShortcut(this,kind,title)' in m and 'R03HomeUi.compactGridNeedsStack(c)' in p
assert 'getSharedPreferences' not in p and 'NexaStore' not in p and 'AppPrefs' not in p and 'setOnClickListener' not in p
assert 'orbitReminderCount.setText(translateDigits(upcoming))' in m
assert 'orbitTodoCount.setText(translateDigits(tasks))' in m
assert 'long monthlyExpense=personal.totals(month,null,null).expense' in m
assert 'updateOrbitBudget(monthlyBudget,monthlyExpense)' in m
assert 'monthlyBudget<=0' in m and 'updateOrbitBudget(0,0)' in m
assert 'expense>=cap' in p and 'expense<=0' in p
assert 'کارهای انجام‌نشده' in m and 'یادآور تا ۲۴ ساعت آینده' in m
# old layout/schedule, callbacks and timer behavior remain exact
for first,last,digest in [
 ('private void chosenHome(','private void addMini(','a6435f39ff23dacb8695aee33ba4a6b704d90b8f1e6b7c756f0827e04a349a2f'),
 ('private void addQuick(','private void confirmStopTimer(','30cc005f9ed406667661e64507e82b953b8267ace65d62837fbea794bff1d050'),
 ('private void confirmStopTimer(','private void refresh()','e6e2dbf043225294355aad1468573f655fd5b31351043bd0960d8c661f1a5e9f')]:
    a=m.index(first);b=m.index(last,a);assert hashlib.sha256(m[a:b].encode()).hexdigest()==digest,first
for call in ('PersonalFinanceStore.load(this)','NexaStore.ledgerEntries(this)','NexaStore.ledgerBalance(this,p.id)','AppPrefs.getEndAt(this)','HomeSchedule.load(this)','HomePresets.Picker(this,this::chosenHome)','R03HomeUi.setDark(this,!R03HomeUi.dark(this))','HomeLayout.Editor(this).open','startActivity(new Intent(this,VoiceQuickAddActivity.class))','startActivity(new Intent(this,SearchActivity.class))','startActivity(new Intent(this,RemindersActivity.class))','startActivity(new Intent(this,AnnualOccasionsActivity.class))','startActivity(new Intent(this,TodayActivity.class))','startActivity(new Intent(this,LedgerActivity.class))'):
    assert call in m,call
def lum(x):
 rgb=[int(x[i:i+2],16)/255 for i in (0,2,4)]
 return sum(a*b for a,b in zip([v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in rgb],[.2126,.7152,.0722]))
def cr(a,b):
 v=sorted([lum(a),lum(b)]);return (v[1]+.05)/(v[0]+.05)
pairs=[(fg,bg) for fg in ('F3F6FF','CEE5FF','8EEFFF','FFC1DA') for bg in ('174A8F','5034A6','253B71','343196')]+[('14234C','6DDFFD'),('14234C','B8AAFF'),('14234C','E9EEFC'),('F3F6FF','080C1D'),('59698F','E9EEFC'),('59698F','FFFFFF'),('B3BEDB','151D37'),('00677E','FFFFFF'),('00677E','E9EEFC'),('8EEFFF','151D37'),('FFFFFF','285DC0'),('FFFFFF','6443C0')]
assert all(cr(a,b)>=4.5 for a,b in pairs),[(a,b,cr(a,b)) for a,b in pairs if cr(a,b)<4.5]
print('PASS: Orbit home-only bindings and preserved callbacks; %d contrasts min %.2f'%(len(pairs),min(cr(*x) for x in pairs)))
