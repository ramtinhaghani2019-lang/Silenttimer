#!/usr/bin/env python3
"""Verify and replace just four libpngx binaries; no network or fallback."""
import copy,hashlib,json,pathlib,re,subprocess,sys,tempfile,zipfile
original,new,bin_dir,license_path,out=map(pathlib.Path,sys.argv[1:6])
commit=sys.argv[6]
assert commit=='cd952f49f95bb27154ae77dbb103032d95f6e580'
lock=json.loads((pathlib.Path(__file__).parent/'baseline-sha256.json').read_text())
digest=lambda b:hashlib.sha256(b).hexdigest()
run=lambda *a:subprocess.check_output([str(x) for x in a],text=True)
abis=('arm64-v8a','armeabi-v7a','x86','x86_64')
dest=out/'tesseract4android-4.9.0-nexa-png-1.6.59.aar'
report={'libpng_commit':commit,'original_aar_sha256':digest(original.read_bytes()),'native':{}}
with tempfile.TemporaryDirectory() as t,zipfile.ZipFile(original) as src:
    temp=pathlib.Path(t)
    names=src.namelist()
    assert len(names)==len(set(names))
    replace={}
    for abi in abis:
        old_dir=temp/abi
        old_dir.mkdir()
        result={}
        for lib in ('libpngx.so','libleptonica.so','libtesseract.so','libjpeg.so'):
            old=src.read('jni/'+abi+'/'+lib)
            p=old_dir/lib
            p.write_bytes(old)
            expected=lock['lib/'+abi+'/'+lib]
            raw_hash=digest(old)
            if raw_hash!=expected:
                subprocess.run([str(bin_dir/'llvm-strip'),'--strip-unneeded',str(p)],check=True)
            assert digest(p.read_bytes())==expected, f'Original {abi}/{lib} does not match baseline APK'
            result[lib]={'old_apk_sha256':expected,'original_aar_sha256':raw_hash}
        upgraded=new/abi/'libpngx.so'
        data=upgraded.read_bytes()
        assert b'libpng version 1.6.59' in data and b'libpng version 1.6.48' not in data
        dyn=run(bin_dir/'llvm-readelf','-d',upgraded)
        assert re.search(r'SONAME.*\[libpngx\.so\]',dyn),dyn
        needed=set(re.findall(r'NEEDED.*\[([^\]]+)\]',dyn))
        assert needed <= {'libz.so','libc.so','libm.so','libdl.so','liblog.so'},needed
        segs=run(bin_dir/'llvm-readelf','-lW',upgraded)
        aligns=[int(line.split()[-1],16) for line in segs.splitlines() if line.strip().startswith('LOAD ')]
        assert aligns and min(aligns)>=16384,aligns
        def symbols(path,mode):
            return {line.split()[0] for line in run(bin_dir/'llvm-nm','-D',mode,'--format=posix',path).splitlines() if line.split() and line.split()[0].startswith('png_')}
        required=set.union(*(symbols(old_dir/n,'--undefined-only') for n in ('libleptonica.so','libtesseract.so')))
        exports=symbols(upgraded,'--defined-only')
        assert required and required<=exports, required-exports
        result['libpngx.so'].update(new_sha256=digest(data),needed=sorted(needed),minimum_load_alignment=min(aligns),required_png_exports=len(required))
        report['native'][abi]=result
        replace['jni/'+abi+'/libpngx.so']=data
    assert set(replace)<=set(names)
    report['classes_jar_sha256']=digest(src.read('classes.jar'))
    notice='assets/nexa_licenses/libpng-1.6.59-LICENSE.txt'
    assert notice not in names
    with zipfile.ZipFile(dest,'w') as target:
        for info in src.infolist():
            target.writestr(copy.copy(info),replace.get(info.filename,src.read(info.filename)))
        target.writestr(notice,license_path.read_bytes(),compress_type=zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(dest) as target:
        assert set(target.namelist())==set(names)|{notice}
        for name in names:
            assert target.read(name)==(replace[name] if name in replace else src.read(name)),name
report['generated_aar_sha256']=digest(dest.read_bytes())
report['source_archive_sha256']=digest((out/'libpng-1.6.59-source.tar.gz').read_bytes())
(out/(dest.name+'.sha256')).write_text(report['generated_aar_sha256']+'\n')
(out/'native-build-evidence.json').write_text(json.dumps(report,indent=2,sort_keys=True)+'\n')
print(json.dumps(report,indent=2))
