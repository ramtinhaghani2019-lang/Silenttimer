"""Source-level guard for R03 rollout: not a device or Android build test."""
from pathlib import Path
import re
r=Path(__file__).resolve().parents[1]
src=r/'app/src/main/java/com/example/silenttimer'
p=src/'R03PageUi.java'
s=p.read_text()
assert 'c instanceof TodayActivity||c instanceof TimelineActivity||c instanceof ModulesActivity' in s
assert 'UiKit.applyWindow(' not in s and 'R03HomeUi.applyWindow(a)' in s
assert 'R03HomeUi.dark' not in s and 'R03HomeUi.setDark' not in s # read the R03 preference through shared palette
assert 'getSharedPreferences("nexa_ui_sections"' in s
for name,selected in [('TodayActivity',2),('TimelineActivity',-1),('ModulesActivity',3)]:
    a=(src/(name+'.java')).read_text()
    if name=='ModulesActivity':
        assert 'R03OrbitHomeUi.applyWindow(this)' in a and 'R03OrbitHomeUi.bg(this)' in a
        assert 'R03OrbitInternalUi.header(this,' in a
    else:
        assert 'R03PageUi.applyWindow(this)' in a and 'R03PageUi.screenBackground(this)' in a
        assert 'R03PageUi.header(this,' in a
    assert 'NexaPrimaryNav.render(this)' in a
    assert 'UiKit.screenBackground(this)' not in a and 'UiKit.applyWindow(this)' not in a
m=(src/'ModulesActivity.java').read_text()
assert 'startActivity(new Intent(this,item.destination))' in m
assert 'ModuleRecentPolicy.opened(' in m and 'ModulesCatalog.ALL' in (src/'NexaTaskCatalog.java').read_text()
assert len(re.findall(r'new Item\(', (src/'ModulesCatalog.java').read_text()))==23
today=(src/'TodayActivity.java').read_text()
assert all(x in today for x in ('AgendaDuePolicy.bucket','NexaStore.setUnlockNote(this,content)','NexaStore.setUnlockNote(this,"")','captureDraft();','KEY_SCROLL'))
tim=(src/'TimelineActivity.java').read_text()
assert all(x in tim for x in ('NexaStore.reminders(this)','historyDetailLimits','STATE_HISTORY_EXPANDED','new Intent(this,ReminderEditActivity.class)'))
nav=(src/'R03HomeUi.java').read_text()
assert 'bottomNav(Context c){return bottomNav(c,0);}' in nav and 'if(index==selected)return;' in nav
assert all(x in nav for x in ('PersonalFinanceActivity.class','TodayActivity.class','ModulesActivity.class','LedgerActivity.class','TimelineActivity.class','QuickAddActivity.class','HistoryActivity.class'))
agenda=(src/'NexaAgendaUi.java').read_text()
assert 'R03PageUi.enabled(c)?' in agenda and 'UiKit.colorfulCard(c,accentVariant(accents[k]))' in agenda
assert 'R03PageUi.tone(c,accents[k])' in agenda
print('PASS: R03 three-page scope; live destination and data/state contracts preserved; legacy helper fallback and nav selected index checked')
