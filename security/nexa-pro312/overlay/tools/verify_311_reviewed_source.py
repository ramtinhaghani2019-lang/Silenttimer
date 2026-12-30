"""Exact 311 source changes normalized only for historical guards; verify full pre/post hashes."""
import hashlib,json
from pathlib import Path
records=json.loads((Path(__file__).parent/'311_reviewed_normalizations.json').read_text())
from verify_312_reviewed_source import baseline311
def baseline310(name,text):
    text=baseline311(name,text)
    if name not in records: return text
    r=records[name]
    digest=lambda s:hashlib.sha256(s.encode()).hexdigest()
    assert digest(text)==r['after'],name+' reviewed311 post-image changed'
    prior=text.splitlines(True)
    for start,end,new,old in reversed(r['reverse']):
        assert prior[start:end]==new,name
        prior[start:end]=old
    result=''.join(prior)
    assert digest(result)==r['before'],name+' accepted310 pre-image changed'
    return result
