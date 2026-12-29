"""Preserve exact accepted 309 native payload while keeping the pinned reproducible build.
The AAR ZIP wrapper's timestamps may differ; every actual entry and all upstream/source hashes must match."""
import hashlib,json,zipfile,sys
from pathlib import Path
script=Path(__file__).resolve().parent
root=Path(sys.argv[1]) if len(sys.argv)>1 else script.parents[1]/'ocr-native'
expected=json.loads((script/'native-309-content.json').read_text())
sha=lambda b:hashlib.sha256(b).hexdigest()
aar=root/'tesseract4android-4.9.0-nexa-png-1.6.59.aar'
report=json.loads((root/'native-build-evidence.json').read_text())
assert sha((root/'libpng-1.6.59-source.tar.gz').read_bytes())==expected['source_archive_sha256']
for key in ('libpng_commit','source_archive_sha256','original_aar_sha256','classes_jar_sha256','native'):
    assert report[key]==expected[key],key
assert sha(aar.read_bytes())==report['generated_aar_sha256']==(root/(aar.name+'.sha256')).read_text().strip()
with zipfile.ZipFile(aar) as z:
    assert z.testzip() is None
    actual={n:sha(z.read(n)) for n in z.namelist() if not n.endswith('/')}
    assert actual==expected['entries'],('AAR payload mismatch',set(actual)^set(expected['entries']),[n for n in actual.keys()&expected['entries'].keys() if actual[n]!=expected['entries'][n]])
print('PASS exact accepted 309 native payload: %d AAR contents; upstream commit/source and all native provenance equal'%len(actual))
