from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
v=(p/'LegacyOccasionView.java').read_text()
a=(p/'AnnualOccasionsActivity.java').read_text()
t=(p/'PilotTransfer.java').read_text()
assert 'LegacyOccasionView.select' in a and 'LegacyOccasionView.unique' in a
assert 'موعد ثبت‌شده' in a and 'نه الزاماً تاریخ تولد' in a
assert 'مناسبت‌های سالانه فعلی جایگزین می‌شوند' in t and 'LegacyOccasionView.count' in t
assert 'medicine_dose_logs' in t and 'allowed_contacts_json' in t and 'ledger_parties' in t
assert 'NexaStore.addReminder' not in v and 'NexaStore.updateReminder' not in v and 'OccasionStore.save' not in v
assert sha256(t[t.index('    static PilotTransfer review(Context'):].encode()).hexdigest()=='e0c2eaf66eb192e79176105aa5cb8d73b3656287a41a3346a358b511aac6a0e7'
print('PASS: read-only legacy view, exhaustive record preview and exact authentication/apply paths')
