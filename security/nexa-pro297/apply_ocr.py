#!/usr/bin/env python3
"""Apply only to a disposable extracted source tree. No force/partial mismatch mode."""
import argparse, hashlib, json, pathlib, shutil
parser=argparse.ArgumentParser()
parser.add_argument("target",type=pathlib.Path)
args=parser.parse_args()
base=pathlib.Path(__file__).resolve().parent
target=args.target.resolve()
manifest=json.loads((base/'manifest.json').read_text())
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
if not (target/'settings.gradle').is_file():raise SystemExit("Not a Nexa project root")
# All before/after data checked before modifying any file.
for item in manifest:
    rel=pathlib.PurePosixPath(item['path'])
    if rel.is_absolute() or '..' in rel.parts:raise SystemExit("Unsafe path")
    p=target/rel; replacement=base/'FILES'/rel
    if not p.resolve().is_relative_to(target):raise SystemExit("Path leaves target")
    if not replacement.is_file() or digest(replacement)!=item['after']:raise SystemExit("Patch payload mismatch: "+str(rel))
    if item['before'] is None:
        if p.exists():raise SystemExit("New file already exists: "+str(rel))
    elif not p.is_file() or digest(p)!=item['before']:
        raise SystemExit("Base file mismatch, no files changed: "+str(rel))
for item in manifest:
    rel=pathlib.PurePosixPath(item['path']);p=target/rel
    p.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(base/'FILES'/rel,p)
for item in manifest:
    if digest(target/item['path'])!=item['after']:raise SystemExit("Post-copy verification failed; discard working copy")
print("PASS: applied and verified "+str(len(manifest))+" files")
