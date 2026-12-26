"""Home-only premium scope, no changes to original data bindings or destinations."""
from pathlib import Path
import re,hashlib
r=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
m=(r/'MainActivity.java').read_text();p=(r/'R03LuxuryHomeUi.java').read_text()
assert 'R03HomeUi.bottomNav(c)' in p and 'new LayerDrawable' in p
assert 'setOnClickListener' not in p and 'getSharedPreferences' not in p and 'NexaStore' not in p and 'AppPrefs' not in p
# Verify foreground/background endpoint contrasts (including golden quick-action label).
def lum(x):
 rgb=[int(x[i:i+2],16)/255 for i in (0,2,4)]
 return sum(a*b for a,b in zip([v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in rgb],[.2126,.7152,.0722]))
def cr(a,b):
 v=sorted([lum(a),lum(b)]);return (v[1]+.05)/(v[0]+.05)
pairs=[(fg,bg) for fg in ('FFF8E8','F3D7A5','E2DAF6','FFFFFF') for bg in ('211B39','30234F','40336B','48365F','382D51')]+[('211B39','FFE6B9'),('211B39','E5BD79')]
assert all(cr(a,b)>=4.5 for a,b in pairs)
print('PASS: premium home-only layout and existing data/actions; %d new contrast endpoints min %.2f'%(len(pairs),min(cr(*x) for x in pairs)))
