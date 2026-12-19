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
check(len(perms)==18,'all 18 existing permissions retained for this candidate')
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
check('PortableBackupUtil.exportEncrypted' in src('SettingsActivity') and 'confirmGeneralRestore' in src('SettingsActivity'),'encrypted user export and explicit legacy restore')
check('getCanonicalFile()' in src('AttachmentStore') and 'isOwnedPath(c,path)' in src('AttachmentStore'),'private media mutation boundary')
check('Log.e(TAG, component, error)' not in src('BackgroundReliability'),'diagnostic exception content redacted')
check('NotificationPrivacy.publicVersion' in src('NexaNotificationEngine') and 'NotificationPrivacy.publicVersion' in src('ReminderScheduler'),'redacted lock notification variants')
check('FLAG_SECURE' in src('NexaApplication'),'screenshot private screens')
