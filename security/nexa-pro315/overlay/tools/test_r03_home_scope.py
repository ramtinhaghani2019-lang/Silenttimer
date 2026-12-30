"""Static source/palette contract; not an Android build or device test."""
from pathlib import Path
import re
r=Path(__file__).resolve().parents[1]
j=r/'app/src/main/java/com/example/silenttimer'
from verify_315_reviewed_source import baseline312
m=baseline312('MainActivity',(j/'MainActivity.java').read_text())
u=(j/'R03HomeUi.java').read_text()
p=(j/'HomePresets.java').read_text()
assert 'nexa_r03_home_appearance' in u and 'putBoolean(MODE,value)' in u
child=(j/'AppearanceActivity.java').read_text()
assert 'R03HomeUi.setDark(this,!R03HomeUi.dark(this))' not in m
assert 'if(toneChanged)R03HomeUi.setDark(this,dark[0])' in child
assert 'renderedAppearance!=R03Appearance.signature(this)' in m
assert 'homeSections=null; sectionViews.clear(); shownMode=null;' in m
assert 'replacement.scrollTo(0,oldY)' in m
assert 'screen.addView(quickAdd,1,quickParams)' not in m
assert 'ADD("ثبت سریع","quick",QuickAddActivity.class)' in (j/'NexaPrimaryNav.java').read_text()
assert 'AppPrefs.getEndAt(this)' in m and 'SilentTimerService.ACTION_STOP' in m and 'SilentTimerService.ACTION_START' in m
assert 'NexaStore.ledgerEntries(this)' in m and 'NexaStore.ledgerBalance(this,p.id)' in m 
assert 'attachHomeContent(screen,sc,bottom,bp)' in m and 'R03OrbitHomeUi.bottomNav(this)' in m and 'NexaPrimaryNav.render(c,NexaPrimaryNav.Tab.HOME)' in (j/'R03OrbitHomeUi.java').read_text()
assert all(x in u for x in ('MainActivity.class','LedgerActivity.class','TodayActivity.class','ModulesActivity.class','SettingsActivity.class','QuickAddActivity.class','TimelineActivity.class','SearchActivity.class','HistoryActivity.class'))
assert len(re.findall(r'new Item\(', (j/'ModulesCatalog.java').read_text()))==23
assert 'PersonalFinanceActivity.class' in (j/'ModulesCatalog.java').read_text() and 'PersonalFinanceActivity.class' in u
assert 'PersonalFinanceStore.load(this)' in m and 'PersonalFinance.month(now)' in m and 'expenseToday' in m
assert 'مانده بودجهٔ ماه' in m and 'تعیین نشده' in m
assert len(re.findall(r'^        [A-Z]+\("',p,re.M))==6
assert 'HomeLayout.STORE' not in u and 'NexaStore.' not in u and 'AppPrefs.' not in u
def lum(x):
    rgb=[int(x[i:i+2],16)/255 for i in (0,2,4)]
    return sum(a*b for a,b in zip([v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in rgb],[.2126,.7152,.0722]))
def cr(a,b):
    v=sorted([lum(a),lum(b)])
    return (v[1]+.05)/(v[0]+.05)
pairs=[('202036','F6F5FB'),('68637F','FFFFFF'),('5541B8','FFFFFF'),('08735E','FFFFFF'),('AA385A','FFFFFF'),('FFFFFF','5D48CA'),('F7F6FF','181724'),('C5BFD9','252438'),('BBA8FF','252438'),('97E0C3','252438'),('FF98B8','252438'),('FFFFFF','4935A0'),('E4DDFA','4935A0')]
for a,b in pairs: assert cr(a,b)>=4.5,(a,b,cr(a,b))
print('PASS: R03 source scope, preserved destinations/data bindings, 13 WCAG contrast pairs (min %.2f).'%min(cr(*x) for x in pairs))
