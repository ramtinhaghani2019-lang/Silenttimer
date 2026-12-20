import hashlib,json,pathlib,sys,zipfile
base=pathlib.Path(__file__).parent
lock=json.loads((base/'baseline-sha256.json').read_text())
evidence=json.loads(pathlib.Path(sys.argv[2]).read_text())
sha=lambda b:hashlib.sha256(b).hexdigest()
report={}
with zipfile.ZipFile(sys.argv[1]) as z:
    libs={p for p in z.namelist() if p.startswith('lib/') and p.endswith('.so')}
    assert libs=={p for p in lock if p.startswith('lib/')},libs
    assert 'assets/nexa_licenses/libpng-1.6.59-LICENSE.txt' in z.namelist()
    for name,expected in lock.items():
        data=z.read(name)
        actual=sha(data)
        if name.endswith('/libpngx.so'):
            abi=name.split('/')[1]
            assert actual==evidence['native'][abi]['libpngx.so']['new_sha256'],name
            assert actual!=expected and b'libpng version 1.6.59' in data and b'libpng version 1.6.48' not in data
            report[name]={'status':'updated','sha256':actual}
        else:
            assert actual==expected,name
            report[name]={'status':'unchanged','sha256':actual}
print(json.dumps(report,indent=2,sort_keys=True))
