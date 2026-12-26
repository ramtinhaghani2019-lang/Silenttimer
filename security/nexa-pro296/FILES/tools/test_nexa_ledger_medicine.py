from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
m=(p/'MedicineActivity.java').read_text()
r=(p/'LedgerRecoveryPlan.java').read_text()
a=(p/'SettingsActivity.java').read_text()
v=(p/'BackupComparison.java').read_text()
assert sha256(m[m.index('    private void medicineDialog('):m.index('    private void render(){')].encode()).hexdigest()=='b12a6ae7f6749dda7da74c64d92205d5b8dea390cf70eb4fb098576dec84f5e3'
assert sha256(m[m.index('    private void addTodayDoses('):].encode()).hexdigest()=='f1522e00a009efe67df579732be040a9206bdd4588ebbbfc129b4525cb10ac8f'
assert 'if(matched!=1){focusedMedicineId=null;pendingMedicineScroll=false;}' in m
assert 'HomeUi.compactGridNeedsStack(this)' in m
for name in ['SearchActivity','TodayActivity','TimelineActivity']:
 assert 'MedicineActivity.EXTRA_FOCUS_MEDICINE_ID' in (p/(name+'.java')).read_text()
assert 'BigInteger.valueOf(n(row,"amount"))' in r and 'samePartyIdentity' in r and 'sameTransaction' in r
assert 'Objects.equals(beforeParties,p.getString("ledger_parties",null))' in r
assert 'Objects.equals(beforeEntries,p.getString("ledger_entries",null))' in r
assert r.count('NexaStore.commitChanges(p,changes)')==1
assert 'changes.put("ledger_parties",raw)' in r and 'changes.put("ledger_entries",raw)' in r
assert 'ReminderScheduler.' not in r and 'PersonalFinanceStore.' not in r
assert 'NexaStore.commitChanges' not in v
assert 'افزودن دفتر حساب' in a and 'افزودن بدون جایگزینی' in a
assert sha256(a[a.index('    private void confirmGeneralRestore('):a.index('    private void askVaultPassword(')].encode()).hexdigest()=='00f4f13196ec6a7538b4b57f38c96087ed030229882da703eff503eee6fa8e29'
print('PASS: exact existing medicine form/dose logic, unique route, reviewed atomic legacy ledger append, unchanged full restore')
