#!/usr/bin/env python3
"""Verify immutable actual full315 R02 CI source/native artifacts; change two test-only diagnostic paths."""
import hashlib,io,json,stat,sys,zipfile
from pathlib import Path,PurePosixPath
p=Path(__file__).resolve().parent
m=json.loads((p/'manifest.json').read_text());run=json.loads(Path(sys.argv[1]).read_text());rows=json.loads(Path(sys.argv[2]).read_text())['artifacts']
proof=Path('diagnostic-proof');proof.mkdir(exist_ok=True)
assert run['id']==m['run'] and run['head_sha']==m['head'] and run['status']=='completed'
def sha(b):return hashlib.sha256(b).hexdigest()
def canon(rows):return sha((json.dumps(rows,indent=2,sort_keys=True)+'\n').encode())
paths={'Nexa-FA315-Source':Path('source-outer.zip'),'Nexa-FA315-Native':Path('native-outer.zip')}
for name,expected in m['artifacts'].items():
 found=[v for v in rows if v['name']==name];assert len(found)==1
 a=found[0];assert a['id']==expected['id'] and a['size_in_bytes']==expected['size'] and a['digest']=='sha256:'+expected['sha256'] and not a['expired']
 raw=paths[name].read_bytes();assert len(raw)==expected['size'] and sha(raw)==expected['sha256']
def entries(z):
 assert z.testzip() is None
 seen=set();files={}
 for info in z.infolist():
  q=PurePosixPath(info.filename);assert info.filename not in seen and not q.is_absolute() and '..' not in q.parts and '\\' not in info.filename and not(info.flag_bits&1)
  seen.add(info.filename);typ=stat.S_IFMT(info.external_attr>>16);assert typ in ((0,stat.S_IFDIR) if info.is_dir() else (0,stat.S_IFREG))
  if not info.is_dir():files[info.filename]=sha(z.read(info))
 return files
with zipfile.ZipFile(paths['Nexa-FA315-Source']) as outer:
 assert set(entries(outer))=={'Nexa-FA315-Source.zip'}
 inner=outer.read('Nexa-FA315-Source.zip')
with zipfile.ZipFile(io.BytesIO(inner)) as z:
 original=entries(z);assert len(original)==m['source']['files'] and canon(original)==m['source']['before'];assert not Path('nexa').exists()
 z.extractall('nexa')
s=m['source'];changed=dict(original)
for name,row in s['updates'].items():
 key='app/src/androidTest/java/com/example/silenttimer/'+name;target=Path('nexa')/key;data=(p/name).read_bytes()
 assert original.get(key)==row['before'] and sha(data)==row['after']
 if row['before'] is None:assert not target.exists()
 else:assert sha(target.read_bytes())==row['before']
 target.write_bytes(data);changed[key]=row['after']
actual={f.relative_to('nexa').as_posix():sha(f.read_bytes()) for f in Path('nexa').rglob('*') if f.is_file()};assert actual==changed and len(actual)==s['candidateFiles'] and canon(actual)==s['after']
with zipfile.ZipFile(paths['Nexa-FA315-Native']) as z:
 n=entries(z);native=m['native'];aar='tesseract4android-4.9.0-nexa-png-1.6.59.aar';assert set(n)=={aar,aar+'.sha256','native-build-evidence.json','libpng-1.6.59-source.tar.gz'}
 assert n[aar]==native['aar'] and n['native-build-evidence.json']==native['provenance'] and n['libpng-1.6.59-source.tar.gz']==native['tar']
 assert z.read(aar+'.sha256').decode().strip()==native['aar'];z.extractall('nexa/ocr-native')
(proof/'exact-inputs.json').write_text(json.dumps({'run':m['run'],'head':m['head'],'artifacts':m['artifacts'],'sourceInnerSHA256':sha(inner),'source':s,'native':m['native'],'exact':True},indent=2)+'\n')
