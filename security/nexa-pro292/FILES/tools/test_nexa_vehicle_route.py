from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
v=(p/'VehicleActivity.java').read_text()
t=(p/'TodayActivity.java').read_text()
l=(p/'TimelineActivity.java').read_text()
assert 'count==1&&owner' in v and 'uniqueVehicle(this,vehicleId)==null' in v
assert 'fallbackGarage();return;' in v
assert 'row.setSelected(true)' in v and 'requestRectangleOnScreen' in v
assert t.count('VehicleActivity.serviceIntent(')==2
assert 'VehicleActivity.serviceIntent(this,x.vehicleId,x.id)' in l
assert sha256(v[v.index('    private void updateKm('):v.index('    private void render(){')].encode()).hexdigest()=='005fd6947846eb93662de44bf8f22dad3c36831d4cd4d766526d1f2013643758'
print('PASS: exact existing garage record actions and read-only identity focus')
