from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
v=(p/'BackupComparison.java').read_text()
a=(p/'SettingsActivity.java').read_text()
r=(p/'ReminderRecoveryPlan.java').read_text()
assert 'compareRows' in v and 'LegacyOccasionView.count' in v and 'PersonalFinanceStore.decode' in v
assert 'NexaStore.commitChanges' not in v and '.getAll()' not in v
assert 'مقایسه پشتیبان عمومی با اطلاعات فعلی' in a and 'افزودن به حالت متوقف' in a
assert 'SecurityGate.matches(token)' in r and 'Objects.equals(before,p.getString("reminders",null))' in r
assert 'copy.put("active",false)' in r and 'Collections.singletonMap("reminders",raw)' in r
assert 'ReminderScheduler.' not in r and 'NexaStore.addReminder' not in r
assert sha256(a[a.index('    private void confirmGeneralRestore('):a.index('    private void askVaultPassword(')].encode()).hexdigest()=='00f4f13196ec6a7538b4b57f38c96087ed030229882da703eff503eee6fa8e29'
print('PASS: read-only comparison, reviewed single-key missing ordinary reminder recovery and exact full-restore guard')
