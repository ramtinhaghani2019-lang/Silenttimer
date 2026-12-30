"""Exact post-image check and reverse of only reviewed 315 display changes for historic scope guards."""
import hashlib,json
from pathlib import Path
records=json.loads((Path(__file__).parent/'315_reviewed_normalizations.json').read_text())
def baseline312(name,text):
 r=records.get(name)
 if r is None:return text
 assert hashlib.sha256(text.encode()).hexdigest()==r['after'],name+' reviewed315 post-image changed'
 lines=text.splitlines(True)
 for start,end,post,pre in reversed(r['hunks']):
  assert lines[start:end]==post
  lines[start:end]=pre
 text=''.join(lines)
 assert hashlib.sha256(text.encode()).hexdigest()==r['before'],name+' exact312 reverse mismatch'
 return text
