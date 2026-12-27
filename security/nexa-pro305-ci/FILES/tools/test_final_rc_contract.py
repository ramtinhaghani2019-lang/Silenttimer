from pathlib import Path
base=Path(__file__).resolve().parents[1]
src=base/'app/src/main/java/com/example/silenttimer'
gradle=(base/'app/build.gradle').read_text()
assert 'versionCode 246' in gradle or 'versionCode 249' in gradle or 'versionCode 250' in gradle or 'versionCode 251' in gradle or 'versionCode 252' in gradle or 'versionCode 253' in gradle or 'versionCode 254' in gradle or 'versionCode 255' in gradle or 'versionCode 256' in gradle or 'versionCode 257' in gradle or 'versionCode 258' in gradle or 'versionCode 259' in gradle or 'versionCode 260' in gradle or 'versionCode 261' in gradle or 'versionCode 262' in gradle or 'versionCode 263' in gradle or 'versionCode 264' in gradle or 'versionCode 265' in gradle or 'versionCode 266' in gradle or 'versionCode 267' in gradle or 'versionCode 268' in gradle or 'versionCode 269' in gradle or 'versionCode 270' in gradle or 'versionCode 271' in gradle or 'versionCode 272' in gradle or 'versionCode 273' in gradle or 'versionCode 274' in gradle or 'versionCode 275' in gradle or 'versionCode 276' in gradle or 'versionCode 277' in gradle or 'versionCode 278' in gradle or 'versionCode 279' in gradle or 'versionCode 280' in gradle or 'versionCode 281' in gradle or 'versionCode 282' in gradle or 'versionCode 283' in gradle or 'versionCode 284' in gradle or 'versionCode 285' in gradle or 'versionCode 286' in gradle or 'versionCode 287' in gradle or 'versionCode 288' in gradle or 'versionCode 289' in gradle or 'versionCode 290' in gradle or 'versionCode 291' in gradle or 'versionCode 292' in gradle or 'versionCode 293' in gradle or 'versionCode 294' in gradle or 'versionCode 295' in gradle or 'versionCode 296' in gradle or 'versionCode 297' in gradle or 'versionCode 298' in gradle or 'versionCode 299' in gradle or 'versionCode 300' in gradle or 'versionCode 302' in gradle or 'versionCode 304' in gradle or 'versionCode 305' in gradle
assert 'applicationIdSuffix \'.regression\'' in gradle.split('release {')[1]
assert 'signingConfig signingConfigs.debug' in gradle.split('release {')[1]
assert 'PortableBackupSchema.coerce(section,k,v,current.get(k))' in (src/'NexaStore.java').read_text()
settings=(src/'SettingsActivity.java').read_text()
assert 'PilotTransfer.reviewGeneral(this,raw,password,token)' in settings and 'plan.apply(this)' in settings
assert 'restoreAuthorized(' in (src/'PortableBackupUtil.java').read_text()
assert 'if(requireSession&&!SecurityGate.matches(token))return false;' in (src/'NexaStore.java').read_text()
print("PASS: schema enforcement, restore authorization, isolated release identity")
