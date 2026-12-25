from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
s=get('R03PlannerUi')
assert 'c instanceof RemindersActivity||c instanceof ReminderEditActivity||c instanceof DocsActivity' in s
assert 'setDark(' not in s and 'getSharedPreferences' not in s
u=get('UiKit')
for method in ('screenBackground','card','field','title','primaryButton','secondaryButton','styleField','styledSpinner','dialogPanel','statusBadge'):
    section=u.split(' '+method+'(Context c',1)[1]
    assert 'R03PlannerUi.plannerEnabled(c)' in section[:150],method
assert 'if(R03PlannerUi.plannerEnabled(a)){R03PageUi.applyWindow(a);return;}' in u
for name in ('RemindersActivity','ReminderEditActivity','DocsActivity'):
    a=get(name)
    assert 'UiKit.applyWindow(this)' in a and 'UiKit.screenBackground(this)' in a
    assert 'R03PlannerUi.plannerDialog(this)' in a
    assert 'R03HomeUi.setDark' not in a
assert 'ReminderScheduler.scheduleReminder(this,r)' in get('ReminderEditActivity')
assert 'DocumentReminderController.apply(' in get('DocsActivity')
assert 'matches==1?searchDocumentId:null' in get('DocsActivity')
assert 'focusId.equals(x.id)' in get('DocsActivity')
for name in ('AlertEditor','RepeatIntervalPicker','PersianDatePickerHelper'):
    assert 'R03PlannerUi.plannerDialog(' in get(name)
print('PASS: scoped planner appearance, legacy fallback, linked reminder and document search contracts')
