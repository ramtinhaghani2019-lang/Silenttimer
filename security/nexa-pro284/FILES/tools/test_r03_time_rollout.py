from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
names=('HistoryActivity','ProfilesActivity','SilentHubActivity','SmartSilentActivity','WeatherActivity')
helper=get('R03TimeUi')
assert helper.count('c instanceof ')==len(names)
assert all('c instanceof '+n in helper for n in names)
assert 'setDark(' not in helper and 'getSharedPreferences' not in helper
assert 'R03TimeUi.enabled(c)' in get('R03PlannerUi')
for n in names:
 s=get(n)
 if n in ('SilentHubActivity','SmartSilentActivity'):
  assert 'R03OrbitHomeUi.applyWindow(this)' in s and 'R03OrbitHomeUi.bg(this)' in s
 else:
  assert 'UiKit.applyWindow(this)' in s and 'UiKit.screenBackground(this)' in s
 assert 'new AlertDialog.Builder(this)' not in s
assert 'NexaStore.clearHistory(this)' in get('HistoryActivity')
assert 'FocusHistoryPolicy.kind' in get('HistoryActivity')
assert 'ProfilesActivity.this' in get('ProfilesActivity')
assert 'WeeklyScheduler.scheduleNext(this,s)' in get('ProfilesActivity')
assert 'R03OrbitInternalUi.bottomNav(' in get('SmartSilentActivity')
assert 'startTimer()' in get('SmartSilentActivity') and 'stopTimer()' in get('SmartSilentActivity')
assert 'WeatherRepository.fetch(this,q,' in get('WeatherActivity')
assert 'R03TimeUi.enabled(c)?R03TimeUi.metric' in get('NexaArchiveUi')
print('PASS: five scoped time tools; existing timer, profile, history and weather actions')
