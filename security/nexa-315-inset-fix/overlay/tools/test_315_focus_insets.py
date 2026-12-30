"""Restrict actual315 inset repair to three reviewed layout calls and helper."""
import hashlib,json
from pathlib import Path
r=Path(__file__).resolve().parents[1];j=r/'app/src/main/java/com/example/silenttimer';sha=lambda b:hashlib.sha256(b).hexdigest()
checks=json.loads('{"SilentHubActivity": {"before": "cdde36f89d3a8acdc7e1654ee514903b1c357472be1eb4f3b94c822130e4e496", "after": "5b7fdcce01eb207713389dd4cf514f386c7da6f303eaa71cc598a316fc2a00a8", "line": "        R03FocusWindowInsets.protect(this,sc);\\n"}, "EmergencyActivity": {"before": "fc3c13fd0be046704f658a02dde774476e576b9a978ce230e3fdce4ed73a2636", "after": "d6df29d3a105a94f53bfcd156f41bed6c9ba0eceed9bc860107d46a679625231", "line": "        R03FocusWindowInsets.protect(this,sc);\\n"}, "SmartSilentActivity": {"before": "9bb5e9a017ed4667277d491804a040d2048e2e1b6a9dc9ef81acca8de057f8ba", "after": "bb0e4f7a217085c14a0c31e6ec49ef8e6ffe09b56db55244cbf11d7a32c0a390", "line": "        R03FocusWindowInsets.protect(this,screen);\\n"}}')
for name,x in checks.items():
 p=j/(name+'.java');s=p.read_text();assert sha(s.encode())==x['after'];assert s.count(x['line'])==1 and sha(s.replace(x['line'],'').encode())==x['before']
helper=(j/'R03FocusWindowInsets.java').read_text();assert sha(helper.encode())=='34ab81ecc8a85c18fe3417982eec751491f6ab74f604ef56211ea88f5964b337'
assert 'Build.VERSION.SDK_INT < 35 || activity.getApplicationInfo().targetSdkVersion < 35' in helper
assert 'WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()' in helper
assert 'return incoming;' in helper and 'setClipToPadding(true)' in helper
assert 'final int left = outer.getPaddingLeft(), top = outer.getPaddingTop()' in helper
assert all(x not in helper for x in ('SecurityGate','NexaStore','AppPrefs','getSharedPreferences','setStatusBarColor','setNavigationBarColor','requestPermissions','setDecorFitsSystemWindows','WindowInsets.CONSUMED'))
assert sum(p.read_text().count('R03FocusWindowInsets.protect(') for p in j.glob('*.java'))==3
print('PASS exact three layout-only calls reversed to prior hashes; new helper API35 guarded, idempotent and non-consuming')
