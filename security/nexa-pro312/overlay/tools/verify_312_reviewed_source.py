"""Exact 312 reviewed product source pre/post hashes and reverse-only spans for historical guards."""
import hashlib,json
from pathlib import Path
records=json.loads((Path(__file__).parent/'312_reviewed_normalizations.json').read_text())
def baseline311(name,text):
    if name not in records: return text
    r=records[name]
    digest=lambda s:hashlib.sha256(s.encode()).hexdigest()
    assert digest(text)==r['after'],name+' reviewed312 post-image changed'
    prior=text.splitlines(True)
    for start,end,new,old in reversed(r['reverse']):
        assert prior[start:end]==new,name
        prior[start:end]=old
    result=''.join(prior)
    assert digest(result)==r['before'],name+' accepted311 pre-image changed'
    return result
