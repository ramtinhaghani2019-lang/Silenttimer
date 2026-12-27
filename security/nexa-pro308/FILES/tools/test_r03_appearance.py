"""Appearance-only acceptance: selector, preference isolation, native callbacks and contrast."""
from pathlib import Path
import hashlib, collections, json, re
j=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
m=(j/'MainActivity.java').read_text()
a=(j/'R03Appearance.java').read_text()
h=(j/'R03OrbitHomeUi.java').read_text()
r=(j/'R03HomeUi.java').read_text()
c=(j/'AllowedCallsActivity.java').read_text()
assert 'STORE="nexa_r03_visual_style"' in a and 'KEY="style"' in a
assert 'return !"classic".equals(value);' in a
assert a.count('.edit()')==1 and '.putString(KEY,desired)' in a
read=a[a.index('static boolean isOrbit'):a.index('static void choose')]
assert '.edit()' not in read and 'getAll().get(KEY)' in read
# UI selector writes only after explicit Apply; cancel and temporary row selection don't write.
child=(j/'AppearanceActivity.java').read_text()
selector=child[child.index('private void visualDialog()'):child.index('private String names(')]
assert 'orbit[0]=true' in selector and 'orbit[0]=false' in selector and 'dark[0]=true' in selector and 'dark[0]=false' in selector
assert 'setNegativeButton("انصراف",null)' in selector and 'setPositiveButton("اعمال",null)' in selector
assert selector.index('setPositiveButton("اعمال"') < selector.index('R03Appearance.choose(this,orbit[0])') < selector.index('R03HomeUi.setDark(this,dark[0])')
assert 'if(!permit())' in selector and 'if(!current(R03Appearance.STORE,style)||!current(R03HomeUi.STORE,tone))' in selector
assert 'if(styleChanged)R03Appearance.choose' in selector and 'if(toneChanged)R03HomeUi.setDark' in selector
assert m.count('R03Appearance.choose(')==0 and child.count('R03Appearance.choose(')==1
assert 'Button visualStyle=' not in m and 'Button switchTheme=' not in m
assert 'new Intent(this,AppearanceActivity.class)' in (j/'SettingsActivity.java').read_text()
assert all(x in h for x in ('0xFF080C1D:0xFFE9EEFC','0xFF081827:0xFFF7F2E7','0xFF8EEFFF:0xFF00677E','0xFFF0C66F:0xFF785019'))
assert 'private static boolean classicPage(Context c){return !R03Appearance.isOrbit(c);}' in r
assert 'static int bg(Context c){return R03OrbitHomeUi.bg(c);}' in r
def sha(x):return hashlib.sha256(x.encode()).hexdigest()
def span(s,first,last):return s[s.index(first):s.index(last,s.index(first))]
assert sha(span(r,'    static final String STORE=','    private static boolean classicPage('))=='4e505bd84b7319284a3581918039aa846024007760c55a9c38e1272c3ad9a97f'
assert sha(span(r,'    static void destination(','    static LinearLayout balanceCard('))=='752a1b662e516a14c8d58f454c05835820a47aa986d28d58e1986dd910cd737e'
assert sha(span(c,'    private void openFullScreenPermission()','    private void refreshFullScreenStatus()'))=='117313355e9fd4ca8587628e885028969d8ab3b7c09f1a8d37fd9117ebf48be7'
assert sha(span(c,'    private void pickContact()','    private void showManualDialog()'))=='0826714728cfc9898dafc12c16af63180f89a75cef927e6eb14ec9d4a20559e8'
# Only visible translations in the role flow are changed.
role=span(c,'    private void requestCallScreeningRole()','    private void refreshRoleStatus()')
role=role.replace('اندروید ۱۰','Android 10').replace('تماس هوشمند روی','Call Screening روی')
assert sha(role)=='a67f72e1b4824d69bf50288661caf144f91d96de2e4f7641523807dbfe909937'
pat=r'(?:AppPrefs\.[A-Za-z0-9_]+\(|Settings\.[A-Z0-9_]+|RoleManager\.[A-Z0-9_]+|Manifest\.permission\.[A-Z0-9_]+|ContactsContract\.[A-Za-z0-9_.]+|startActivityForResult\(|startActivity\(|requestPermissions\(|new Intent\(this, [A-Za-z]+\.class\))'
actions=collections.Counter(re.findall(pat,c))
assert sum(actions.values())==32 and len(actions)==22
assert sha(json.dumps(actions,sort_keys=True))=='68d797eb9a0c6dace63769947db9fbab131329ef05e615f3138fb4694afda098'
# Classic navy/gold text and surface contrast, both brightness choices.
def lum(s):
 rgb=[int(s[i:i+2],16)/255 for i in (0,2,4)]
 return sum(a*b for a,b in zip([v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in rgb],[.2126,.7152,.0722]))
def cr(a,b):
 v=sorted([lum(a),lum(b)]);return (v[1]+.05)/(v[0]+.05)
pairs=[(fg,bg) for fg in ('F8F6EF','C1CCD5','F0C66F') for bg in ('081827','10283A','183649')]+[(fg,bg) for fg in ('172B3B','5F5746','785019') for bg in ('F7F2E7','FFFDF7','F4E8CC')]+[('14234C',bg) for bg in ('F7DA96','DBAD59','F0C66F')]+[(fg,bg) for fg in ('F3F6FF','CEE5FF','F0C66F') for bg in ('18364A','081827','142B3F','071827')]
assert all(cr(a,b)>=4.5 for a,b in pairs),[(a,b,cr(a,b)) for a,b in pairs if cr(a,b)<4.5]
print('PASS: explicit UI style choice, read-only default, isolated continuity, 4 palette states, %d classic contrasts min %.2f'%(len(pairs),min(cr(*x) for x in pairs)))
