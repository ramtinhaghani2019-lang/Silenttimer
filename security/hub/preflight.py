"""Report all preimages; the guarded installer separately enforces a match."""
import hashlib
import json
from pathlib import Path
import sys
root = Path(sys.argv[1])
manifest = json.loads((Path(__file__).parent / "manifest.json").read_text())
results = []
for item in manifest:
    p = root / item["path"]
    actual = hashlib.sha256(p.read_bytes()).hexdigest() if p.is_file() else None
    results.append({"path":item["path"],"expected":item["before"],"actual":actual,"match":actual == item["before"] and (item["before"] is not None or not p.exists())})
print(json.dumps(results, indent=2))
