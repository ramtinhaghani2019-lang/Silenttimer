"""Current 315 exact reviewed product guard and direct display contract."""
from pathlib import Path
import hashlib,json
from verify_315_reviewed_source import baseline312
r=Path(__file__).resolve().parents[1]
expected=json.loads((r/'tools/315-product-manifest.json').read_text())
actual={p.relative_to(r).as_posix():hashlib.sha256(p.read_bytes()).hexdigest() for p in (r/'app/src/main').rglob('*') if p.is_file()}
actual['app/build.gradle']=hashlib.sha256((r/'app/build.gradle').read_bytes()).hexdigest()
assert actual==expected
j=r/'app/src/main/java/com/example/silenttimer'
m=(j/'MainActivity.java').read_text(); l=(j/'LedgerActivity.java').read_text()
for n in ('MainActivity','LedgerActivity'):baseline312(n,(j/(n+'.java')).read_text())
assert m.count('R03OrbitHomeUi.balanceCard(this,')==5
assert 'weather.setOnClickListener(v->startActivity(new Intent(this,WeatherActivity.class)))' in m
assert 'weather.setOnClickListener' in m and 'LedgerPrivacyUi.eye(this' in m
assert 'PersonalFinanceActivity.class' in (j/'NexaPrimaryNav.java').read_text()
assert 'مانده بودجهٔ ماه' not in m and 'updateOrbitBudget' not in m
weather=m[m.index('private void refreshHomeWeather('):]
weather=weather[:weather.index('\n    }')]
assert 'WeatherRepository.savedCity(this)' in weather and 'WeatherRepository.cached(this)' in weather
assert all(x not in weather for x in ('requestPermissions','refresh(','fetch(','LocationManager','startActivity'))
assert 'LedgerPrivacyUi.hide()' in m and 'LedgerAmountVisibility.MASK' in m
assert 'LedgerPrivacyUi.eye(this' in l and 'NexaStore.addLedgerEntry(this,x)' in l
assert 'exportLedger(' in l
print('PASS exact all current315 product bytes, reviewed Home cache-only weather/ledger privacy, historical reverse guards')
