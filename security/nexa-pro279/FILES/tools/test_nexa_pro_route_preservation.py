"""Build 279 design-phase guard: actual preserved catalog, preset and manifest bytes.
This deliberately does not claim that activities were launched or a device accepted them.
"""
from pathlib import Path
import hashlib, re, xml.etree.ElementTree as ET
p=Path(__file__).resolve().parents[1]/'app/src/main'
j=p/'java/com/example/silenttimer'
# Fixed preimages from the verified Build 278 source. This design phase may not
# silently change routing, device capabilities, saved home layouts or presets.
expected={j/'ModulesCatalog.java':'ded75f5959ef0e733005afa1b5f16bc6483283bf5f5382256bd93f962b2cb555',p/'AndroidManifest.xml':'450b581efdcd86e591005a8410a88fa5bee28c03974e2a7d7740ac86f5492c9b',j/'HomePresets.java':'7ff7ad9b8e127bf46c8d67e44e66f27d0bdb1a1959cbd732d8c922598ed25b42',j/'HomeLayout.java':'76166def3295bda3270e42bab9c802aa932638371094538f9a5256536a2ad29a',j/'R03HomeUi.java':'d56e81be87ab0c3cc8cbae300a058ca6c4f507f3461ee00c386fa19d23876c39'}
for f,digest in expected.items():
    assert hashlib.sha256(f.read_bytes()).hexdigest()==digest,f.name
catalog=(j/'ModulesCatalog.java').read_text()
routes=re.findall(r'new Item\([^\n]*?,(\w+Activity)\.class\)',catalog)
assert len(routes)==len(set(routes))==23,routes
ns='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(p/'AndroidManifest.xml')
registered={a.get(ns+'name').rsplit('.',1)[-1] for a in manifest.findall('application/activity')}
assert set(routes)<=registered
assert all((j/(a+'.java')).is_file() for a in routes)
assert re.findall(r'^        ([A-Z]+)\("',(j/'HomePresets.java').read_text(),re.M)==['CUSTOM','PERSONAL','MONEY','WORK','HEALTH','MINIMAL']
print('PASS: 23 actual registered catalog destinations; unchanged manifest, home presets/layout, bottom navigation')
