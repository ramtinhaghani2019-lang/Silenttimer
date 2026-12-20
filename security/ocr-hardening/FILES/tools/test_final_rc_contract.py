from pathlib import Path
base=Path(__file__).resolve().parents[1]
src=base/'app/src/main/java/com/example/silenttimer'
gradle=(base/'app/build.gradle').read_text()
assert 'versionCode 246' in gradle or 'versionCode 247' in gradle or 'versionCode 248' in gradle
assert 'applicationIdSuffix \'.regression\'' in gradle.split('release {')[1]
assert 'signingConfig signingConfigs.debug' in gradle.split('release {')[1]
assert 'PortableBackupSchema.coerce(section,k,v,current.get(k))' in (src/'NexaStore.java').read_text()
assert 'restoreAuthorized(this,raw' in (src/'SettingsActivity.java').read_text()
assert 'if(requireSession&&!SecurityGate.matches(token))return false;' in (src/'NexaStore.java').read_text()
print("PASS: schema enforcement, restore authorization, isolated release identity")
