"""Exact Build310 reviewed source pre/post hashes and reverse-only spans for old guards."""
import hashlib,json
from pathlib import Path
records=json.loads((Path(__file__).parent/'310_reviewed_normalizations.json').read_text())
from verify_311_reviewed_source import baseline310
def baseline309(name,text):
    text=baseline310(name,text)
    if name not in records: return text
    r=records[name]
    digest=lambda s:hashlib.sha256(s.encode()).hexdigest()
    assert digest(text)==r['after'],name+' reviewed310 post-image changed'
    prior=text.splitlines(True)
    for start,end,new,old in reversed(r['reverse']):
        assert prior[start:end]==new,name
        prior[start:end]=old
    result=''.join(prior)
    assert digest(result)==r['before'],name+' accepted309 pre-image changed'
    return result
