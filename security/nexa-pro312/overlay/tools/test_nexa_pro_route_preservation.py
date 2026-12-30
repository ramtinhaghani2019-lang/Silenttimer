"""Build 279 design-phase guard: actual preserved catalog, preset and manifest bytes.
This deliberately does not claim that activities were launched or a device accepted them.
"""
from pathlib import Path
import hashlib, re, xml.etree.ElementTree as ET
p=Path(__file__).resolve().parents[1]/'app/src/main'
j=p/'java/com/example/silenttimer'
# Fixed preimages from the verified Build 278 source. This design phase may not
# silently change routing, device capabilities, saved home layouts or presets.
expected={j/'ModulesCatalog.java':'ded75f5959ef0e733005afa1b5f16bc6483283bf5f5382256bd93f962b2cb555',p/'AndroidManifest.xml':'450b581efdcd86e591005a8410a88fa5bee28c03974e2a7d7740ac86f5492c9b',j/'HomePresets.java':'7ff7ad9b8e127bf46c8d67e44e66f27d0bdb1a1959cbd732d8c922598ed25b42',j/'HomeLayout.java':'76166def3295bda3270e42bab9c802aa932638371094538f9a5256536a2ad29a',j/'R03HomeUi.java':'4cbd6990bde12d844b837229e43744cfac35c346df87ab9cf290b8c720ac9619'}
for f,digest in expected.items():
    from verify_312_reviewed_source import baseline311
    data=baseline311(f.stem,f.read_text()).encode()
    if f.name=='AndroidManifest.xml':
        h=data.decode();entry='        <activity android:name=".AppearanceActivity" android:exported="false" />\n'
        assert h.count(entry)==1
        location_entry='    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />\n'
        assert h.count(location_entry)==1
        data=h.replace(entry,'').replace(location_entry,'').encode()
    if f.name=='HomeLayout.java':
        h=data.decode()
        for changed,original in [["body.setBackgroundColor(host instanceof AppearanceActivity?R03HomeUi.bg(host):0xff102236);","body.setBackgroundColor(0xff102236);"],["check.setText(label);check.setTextColor(host instanceof AppearanceActivity?R03HomeUi.text(host):Color.WHITE);check.setTextSize(14);\n                if(host instanceof AppearanceActivity)check.setMinHeight(UiKit.dp(host,48));","check.setText(label);check.setTextColor(Color.WHITE);check.setTextSize(14);"],["check.setButtonTintList(android.content.res.ColorStateList.valueOf(host instanceof AppearanceActivity?R03HomeUi.accent(host):UiKit.TEAL));","check.setButtonTintList(android.content.res.ColorStateList.valueOf(UiKit.TEAL));"]]:
            assert h.count(changed)==1
            h=h.replace(changed,original)
        start=h.index('        void open(Apply apply){')
        assert hashlib.sha256(h[start:].encode()).hexdigest()=='596db496c3b366235efbc8a7f824d942b41c75efd312c193d974557a3bdd5c54'
        data=(h[:start]+"        void open(Apply apply){\n            new AlertDialog.Builder(host).setTitle(\"ویرایش چیدمان من\").setView(scroll)\n                .setPositiveButton(\"ذخیره\",(d,w)->{draft.save(host);apply.changed(draft);})\n                .setNegativeButton(\"انصراف\",null).show();\n        }\n    }\n}\n").encode()
    if f.name=='HomePresets.java':
        h=data.decode()
        start=h.index('    /** All six layouts')
        assert hashlib.sha256(h[start:].encode()).hexdigest()=='d2009e5624d021a70712690589b0ec9c28632775da1ad30f6564074ce70e360c'
        h=h[:start]+'    static final class Picker {\n        final HorizontalScrollView strip;\n        final Button[] choices=new Button[Mode.values().length];\n        Picker(Context c,HomeLayout.Apply apply){\n            strip=new HorizontalScrollView(c);\n            strip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);\n            strip.setHorizontalScrollBarEnabled(true);\n            strip.setContentDescription("قالب صفحه اصلی");\n            LinearLayout row=new LinearLayout(c);\n            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);\n            strip.addView(row);\n            for(Mode m:Mode.values()){\n                Button b=choices[m.ordinal()]=c instanceof MainActivity?R03HomeUi.button(c,m.title,false):UiKit.secondaryButton(c,m.title);\n                b.setTextSize(13);b.setMinHeight(UiKit.dp(c,48));\n                b.setOnClickListener(v->{\n                    HomeLayout h=select(c,m);\n                    mark(m);\n                    apply.changed(h);\n                });\n                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);\n                lp.setMarginEnd(UiKit.dp(c,6));row.addView(b,lp);\n            }\n            mark(active(c));\n        }\n        void mark(Mode selected){\n            for(Mode mode:Mode.values()){\n                boolean current=mode==selected;\n                Button b=choices[mode.ordinal()];\n                b.setSelected(current);\n                if(b.getContext() instanceof MainActivity)R03HomeUi.preset(b.getContext(),b,current);\n                else b.setTextColor(current?UiKit.GOLD:UiKit.TEXT);\n                String text=(current?"✓ ":"")+mode.title;\n                b.setText(text);\n                b.setContentDescription("قالب "+mode.title+(current?"، فعال":""));\n            }\n            Button chosen=choices[selected.ordinal()];\n            strip.post(()->{\n                if(!chosen.isAttachedToWindow())return;\n                int left=chosen.getLeft(),right=chosen.getRight();\n                int x=strip.getScrollX(),width=strip.getWidth();\n                if(left<x)strip.scrollTo(left,0);\n                else if(right>x+width)strip.scrollTo(right-width,0);\n            });\n        }\n    }\n}\n'
        h=h.replace('import android.widget.Button;\n','import android.widget.Button;\nimport android.widget.HorizontalScrollView;\n')
        data=h.encode()
    if f.name=='R03HomeUi.java':
        h=data.decode();lo=h.index('    private static boolean classicPage(');hi=h.index('    static String faDigits(',lo)
        assert hashlib.sha256(h[lo:hi].encode()).hexdigest()=='578fc0eba8d7c7696b315678797ddba407d4dafafb6bd5fe6a205b84affe0307'
        data=(h[:lo]+'    private static boolean classicPage(Context c){\n        return (c instanceof MainActivity||c instanceof AllowedCallsActivity)&&!R03Appearance.isOrbit(c);\n    }\n    static int bg(Context c){if(classicPage(c))return R03OrbitHomeUi.bg(c);return dark(c)?0xFF181724:0xFFF6F5FB;}\n    static int cardColor(Context c){if(classicPage(c))return R03OrbitHomeUi.panelColor(c);return dark(c)?0xFF252438:0xFFFFFFFF;}\n    static int subColor(Context c){if(classicPage(c))return dark(c)?0xFF183649:0xFFF4E8CC;return dark(c)?0xFF302B47:0xFFEEEBFA;}\n    static int border(Context c){if(classicPage(c))return R03OrbitHomeUi.border(c);return dark(c)?0xFF49435D:0xFFE8E5F0;}\n    static int text(Context c){if(classicPage(c))return R03OrbitHomeUi.titleColor(c);return dark(c)?0xFFF7F6FF:0xFF202036;}\n    static int muted(Context c){if(classicPage(c))return R03OrbitHomeUi.noteColor(c);return dark(c)?0xFFC5BFD9:0xFF68637F;}\n    static int accent(Context c){if(classicPage(c))return R03OrbitHomeUi.actionColor(c);return dark(c)?0xFFBBA8FF:0xFF5541B8;}\n    static final int PRIMARY=0xFF5D48CA;\n'+h[hi:]).encode()
    assert hashlib.sha256(data).hexdigest()==digest,f.name
catalog=(j/'ModulesCatalog.java').read_text()
routes=re.findall(r'new Item\([^\n]*?,(\w+Activity)\.class\)',catalog)
assert len(routes)==len(set(routes))==23,routes
ns='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(p/'AndroidManifest.xml')
registered={a.get(ns+'name').rsplit('.',1)[-1] for a in manifest.findall('application/activity')}
assert set(routes)<=registered and 'AppearanceActivity' in registered
assert all((j/(a+'.java')).is_file() for a in routes)
assert re.findall(r'^        ([A-Z]+)\("',(j/'HomePresets.java').read_text(),re.M)==['CUSTOM','PERSONAL','MONEY','WORK','HEALTH','MINIMAL']
# The only permitted nav change is a classic-theme selected-tab background.
nav=(j/'R03HomeUi.java').read_text().split('    static LinearLayout bottomNav(Context c){',1)[1]
nav='    static LinearLayout bottomNav(Context c){'+nav
style='if(i==selected)tab.setBackground(shape(c,classicPage(c)?0xFF18364A:PRIMARY,classicPage(c)?0xFFB79A62:PRIMARY,19));'
assert nav.count(style)==1
nav=nav.replace(style,'if(i==selected)tab.setBackground(shape(c,PRIMARY,PRIMARY,19));')
assert hashlib.sha256(nav.encode()).hexdigest()=='c47e96f386d2804e74f14dd5e335c8343d679578aaa627d07ab01b583414bce4'
print('PASS: 23 actual registered catalog destinations; manifest unchanged apart from explicitly requested foreground coarse location and appearance route, home presets/layout and bottom navigation preserved')
