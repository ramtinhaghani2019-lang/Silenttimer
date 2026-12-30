"""Reviewed exact 312 product post-images, isolated capture, typed continuation and dated receipt."""
from pathlib import Path
from verify_312_reviewed_source import baseline311,records
from xml.etree import ElementTree as E
r=Path(__file__).resolve().parents[1]
src=r/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
for n in records:
    p=r/'app/src/main/AndroidManifest.xml' if n=='AndroidManifest' else src/(n+'.java')
    baseline311(n,p.read_text())
g=(r/'app/build.gradle').read_text();assert 'versionCode 312' in g and 'versionName "5.4.290"' in g
assert "if (qaCapture && pilotBuild)" in g and "if (qaCapture && !project.hasProperty('nexaRegressionOnly'))" in g
assert "qaCapture ? 'true' : 'false'" in g
p=get('NexaQaCapturePolicy');assert 'if (allowCapture()) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);' in p
assert 'else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);' in p
assert 'if (allowCapture() && Build.VERSION.SDK_INT >= 33)' in p
assert 'activity.setRecentsScreenshotEnabled(false);' in p
m=E.parse(r/'app/src/main/AndroidManifest.xml').getroot();ns='{http://schemas.android.com/apk/res/android}'
u=[a for a in m.find('application').findall('activity') if a.get(ns+'name')=='.ResumeUnlockActivity'];assert len(u)==1 and u[0].get(ns+'exported')=='false'
q=get('NexaResumeCoordinator');assert 'diagnosticSnapshot' not in q and 'StringBuilder trace' not in q
assert 'policy.consume(attempt,true,token)' in q and 'SecurityGate.matches(token)' in q and 'a.getClass()!=destination' in q
assert 'setVisibility(View.INVISIBLE)' in q and 'a.finish();return true;' in q
s=get('NexaStore');assert 'ReceiptLotCodec.preserve(before,replacement)' in s and 'ReceiptLotCodec.restore(snapshot.get(ReceiptLotCodec.KEY)' in s
assert 'ReceiptLotCodec.knownKeys(decoded.keySet())' in s
print('PASS exact reviewed312 source and secure-default capture / typed fresh-auth continuation / append-only receipt backup guards')
