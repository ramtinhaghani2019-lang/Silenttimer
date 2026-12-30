#!/usr/bin/env python3
"""Preserve the release/source exactly; add only reviewed test metadata on affected jobs."""
import hashlib,json,sys
from pathlib import Path
base=Path(__file__).resolve().parent;source=Path(sys.argv[1]);mode=sys.argv[2]
m=json.loads((base/'manifest.json').read_text());sha=lambda b:hashlib.sha256(b).hexdigest()
def inventory():
 rows={}
 for p in source.rglob('*'):
  assert not p.is_symlink()
  if p.is_file():rows[p.relative_to(source).as_posix()]=sha(p.read_bytes())
 return rows
def canon(rows):return sha((json.dumps(rows,indent=2,sort_keys=True)+'\n').encode())
before=inventory();assert len(before)==m['count'] and canon(before)==m['before']
entry=m['modes'][mode];expected=dict(before)
for path,row in entry['changes'].items():
 assert path.startswith('app/src/androidTest/java/com/example/silenttimer/')
 p=source/path;data=(base/p.name).read_bytes()
 assert before.get(path)==row['before'] and sha(data)==row['after']
 if row['before'] is None:assert not p.exists()
 else:assert sha(p.read_bytes())==row['before']
 p.write_bytes(data);expected[path]=row['after']
after=inventory();assert after==expected and len(after)==entry['count'] and canon(after)==entry['after']
print(json.dumps({'mode':mode,'before':m['before'],'after':entry['after'],'files':len(after),'productUnchanged':True,'testOnly':sorted(entry['changes'])}))
