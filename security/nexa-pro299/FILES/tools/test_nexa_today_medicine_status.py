from pathlib import Path
from hashlib import sha256
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/example/silenttimer'
s=(src/'TodayNotificationManager.java').read_text()
assert 'if(log!=null){rows.add(medicineStatusRow(log,t,now,m.name));}' in s
begin=s.index('    // Recorded absence, missing time')
end=s.index('    // Keep Today icons',begin)
method=s[begin:end]
assert '"skipped".equals(log.status)' in method and 'مصرف نشد (ثبت شد)' in method
assert 'log.takenAt<=0||log.takenAt>now' in method and 'وضعیت ثبت نامشخص' in method
assert 'boolean recordedTaken="taken_on_time".equals(log.status)||"taken_now".equals(log.status)||"taken".equals(log.status)' in method
assert method.count('💊✅')==1 and method.index('💊✅')>method.index('log.takenAt<=0')
assert 'MedicineScheduler.' not in method and 'NexaStore.' not in method.replace('NexaStore.MedicineDoseLog','')
# Reverse only the exact row label correction and verify the whole previous source byte-for-byte.
s=s[:begin]+s[end:]
old='''if(log!=null){String detail=Math.abs(log.takenAt-log.scheduledAt)>60_000L?"موعد "+time(t)+" • خوردم "+time(log.takenAt):time(t)+" • خوردم";rows.add(new Row(log.takenAt>0?log.takenAt:t,"💊✅ "+detail+"  "+m.name));}else'''
s=s.replace('if(log!=null){rows.add(medicineStatusRow(log,t,now,m.name));}else',old)
assert sha256(s.encode()).hexdigest()=='480c26790da0068736c991cfb37a55d876232db007546d265a48fc6b289481c7'
print('PASS: display-only skipped/unknown/zero/future status correction; exact original timing and notification publication otherwise.')
