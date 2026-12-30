from pathlib import Path
from xml.etree import ElementTree as ET
base=Path(__file__).resolve().parents[1]
root=base/'app/src/main'
ns='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(root/'AndroidManifest.xml').getroot();app=manifest.find('application')
def check(v,label):
 assert v,label;print('PASS '+label)
def src(n):return (root/'java/com/example/silenttimer'/f'{n}.java').read_text()
def rules(r):
 return [(x.tag,x.attrib) for x in r]
perms={p.attrib[ns+'name'] for p in manifest.findall('uses-permission')}
expected_permissions={
    'android.permission.ACCESS_COARSE_LOCATION',
    'android.permission.ACCESS_NETWORK_STATE',
    'android.permission.ACCESS_NOTIFICATION_POLICY',
    'android.permission.FOREGROUND_SERVICE',
    'android.permission.FOREGROUND_SERVICE_SPECIAL_USE',
    'android.permission.INTERNET',
    'android.permission.POST_NOTIFICATIONS',
    'android.permission.READ_CONTACTS',
    'android.permission.READ_PHONE_STATE',
    'android.permission.RECEIVE_BOOT_COMPLETED',
    'android.permission.RECEIVE_SMS',
    'android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
    'android.permission.SCHEDULE_EXACT_ALARM',
    'android.permission.SYSTEM_ALERT_WINDOW',
    'android.permission.USE_BIOMETRIC',
    'android.permission.USE_EXACT_ALARM',
    'android.permission.USE_FULL_SCREEN_INTENT',
    'android.permission.VIBRATE',
    'android.permission.WAKE_LOCK',
}
check(perms==expected_permissions,'exact 18 prior permissions plus explicitly requested foreground approximate location; no fine or background location')
check(app.get(ns+'fullBackupContent')=='@xml/nexa_backup_rules' and app.get(ns+'dataExtractionRules')=='@xml/nexa_data_extraction_rules','both generations of Android backup rules')
allow=[('include',{'domain':'sharedpref','path':'nexa_assets_ui.xml'})]
check(rules(ET.parse(root/'res/xml/nexa_backup_rules.xml').getroot())==allow,'legacy OS backup allowlist')
data=ET.parse(root/'res/xml/nexa_data_extraction_rules.xml').getroot()
check(rules(data.find('cloud-backup'))==allow and data.find('cloud-backup').get('disableIfNoEncryptionCapabilities')=='true','cloud allowlist/encryption')
check(rules(data.find('device-transfer'))==allow,'device transfer allowlist')
check(app.get(ns+'usesCleartextTraffic')=='false','cleartext disabled')
receivers={r.get(ns+'name'):r for r in app.findall('receiver')}
check(receivers['.NexaWidgetProvider'].get(ns+'exported')=='false','widget private receiver')
check(receivers['.SmsEmergencyReceiver'].get(ns+'permission')=='android.permission.BROADCAST_SMS','SMS receiver protected permission')
check('PortableBackupPolicy.portable(0' in src('NexaStore') and 'PortableBackupPolicy.preserveLocal(i,snapshot,target)' in src('NexaStore'),'local credential/runtime preservation')
check('AES/GCM/NoPadding' in src('PortableBackupUtil') and 'updateAAD(AAD)' in src('PortableBackupUtil'),'authenticated backup encryption')
from verify_311_reviewed_source import baseline310
check('PortableBackupUtil.exportEncrypted' in baseline310('SettingsActivity',src('SettingsActivity')) and 'confirmGeneralRestore' in src('SettingsActivity'),'encrypted user export and explicit legacy restore')
check('PortableBackupUtil.seal(plain,pendingVaultPassword)' in src('SettingsActivity') and 'String plain=NexaStore.exportJson(this)' in src('SettingsActivity'),'exact serialized snapshot encrypted even for preservation-only annual export')
check('getCanonicalFile()' in src('AttachmentStore') and 'isOwnedPath(c,path)' in src('AttachmentStore'),'private media mutation boundary')
check('Log.e(TAG, component, error)' not in src('BackgroundReliability'),'diagnostic exception content redacted')
check('NotificationPrivacy.publicVersion' in src('NexaNotificationEngine') and 'NotificationPrivacy.publicVersion' in src('ReminderScheduler'),'redacted lock notification variants')
from verify_312_reviewed_source import baseline311
check('FLAG_SECURE' in baseline311('NexaApplication',src('NexaApplication')),'historical screenshot private screens; exact current policy separately checked')
