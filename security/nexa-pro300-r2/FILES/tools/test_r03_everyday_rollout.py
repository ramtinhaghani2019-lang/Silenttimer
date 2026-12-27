"""Static presentation scope and behavior guard; not an Android UI/device test."""
from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
scope=get('R03EverydayUi')
assert 'c instanceof SharedEntitiesActivity || c instanceof BatteryGuardActivity || c instanceof EmergencyActivity' in scope
assert scope.count('instanceof SharedEntitiesActivity')==scope.count('instanceof BatteryGuardActivity')==scope.count('instanceof EmergencyActivity')==1
assert 'R03EverydayUi.enabled(c)' in get('R03PlannerUi')
assert 'UiKit.referenceBottomNav(c,selected)' in scope and 'setOnClickListener' not in scope and 'startActivity' not in scope
assert 'R03PageUi.card(c)' in scope and 'R03HomeUi.text(c)' in scope
for name in ['SharedEntitiesActivity','BatteryGuardActivity','EmergencyActivity']:
 s=get(name)
 for marker in (('R03OrbitHomeUi.applyWindow(this)','R03OrbitHomeUi.bg(this)') if name=='EmergencyActivity' else ('UiKit.applyWindow(this)','UiKit.screenBackground(this)')):
  assert marker in s,(name,marker)
shared=get('SharedEntitiesActivity')
for marker in ('PaymentCardSecrets.masked(this,c.id)','PaymentCardSecrets.copy(this,c.id)','PaymentCardEditor.show(this,existing,saved->render())','NexaStore.upsertSeller(this,s)','NexaStore.removeSeller(this,s.id)','NexaStore.removeBankCard(this,c.id)','رمز دوم و CVV2 را وارد نکنید.', 'R03PlannerUi.plannerDialog(this)','UiKit.dp(this,48)'):
 assert marker in shared,marker
editor=get('PaymentCardEditor')
assert 'activity instanceof SharedEntitiesActivity?R03PlannerUi.plannerDialog(activity):new AlertDialog.Builder(activity)' in editor
for marker in ('PaymentCardSecrets.isValid(raw)','PaymentCardSecrets.save(activity,c.id,raw)','NexaStore.upsertBankCard(activity,c)','setPositiveButton("ذخیره",null)','setNegativeButton("انصراف",null)','رمز دوم، CVV2 و تاریخ انقضا لازم نیست'):
 assert marker in editor,marker
battery=get('BatteryGuardActivity')
for marker in ('AppPrefs.setChargeAlarmThreshold(this,value)','AppPrefs.setTheftGuardEnabled(this,v)','km.isDeviceSecure()','PIN Nexa یا قفل امن گوشی','AppPrefs.selectLowBatteryThreshold(BatteryGuardActivity.this','BatteryAlertManager.onChargerDisconnected(this)','R03HomeUi.panel(this,false)','NexaPrimaryNav.render(this)','R03LifeUi.adapter(this,android.R.layout.simple_spinner_dropdown_item,lows)','val.setTextColor(R03HomeUi.text(this))'):
 assert marker in battery,marker
assert battery.count('R03TimeUi.styledSwitch(this)')==3
assert 'final int[] shown={selectedLow};' in battery
assert 'pos==shown[0])return;' in battery
assert 'final int[] levels=lowThresholdChoices(lv);' in battery
assert 'lowSp.setSelection(selectedLow,false)' in battery
assert 'return new int[]{20,15,10,5,configured};' in battery
prefs=get('AppPrefs')
start=prefs.index('    static synchronized boolean selectLowBatteryThreshold(')
end=prefs.index('    public static void setChargeAlarmLatched(',start)
selection=prefs[start:end]
assert selection.count('.edit()')==1 and selection.count('.apply()')==1
assert 'if(next==getLowBatteryThreshold(c))return false;' in selection
assert '.putInt("low_battery_threshold",next).putBoolean("low_battery_alarm_latched",false).apply()' in selection
emergency=get('EmergencyActivity')
for marker in ('Intent.ACTION_DIAL','تماس بدون تأیید شما برقرار نمی‌شود','اطلاعات حساس پزشکی یا بانکی وارد نکن','if (enabled.isChecked() && p1.isEmpty() && p2.isEmpty())','getText().toString().trim()','NexaStore.setEmergencyEnabled(this,enabled.isChecked())','EmergencyCardManager.refresh(this)','R03OrbitInternalUi.toggle(this)','R03OrbitHomeUi.titleColor(this)'):
 assert marker in emergency,marker
assert 'Intent.ACTION_CALL' not in emergency
assert 'c instanceof EmergencyActivity?R03TimeUi.metric(c,title,value,tone):UiKit.financialMetric(c,title,value,tone)' in get('NexaSafetyUi')
print('PASS: scoped everyday R03 palette and original seller/card, battery, emergency validation/action contracts')
