#!/usr/bin/env python3
"""Read only pinned public CI artifacts; never rebuild pair/fixture, publish, or use owner data."""
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import stat
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
M = json.loads((ROOT / "manifest.json").read_text(encoding="utf-8"))
REPO = "repos/ramtinhaghani2019-lang/Silenttimer/actions"

def api(path):
    return json.loads(subprocess.check_output(["gh", "api", path]))

def verify_metadata():
    rows = {}
    for key in ("r05", "r03", "baseline"):
        expected = M[key]
        run = api(f"{REPO}/runs/{expected['run']}")
        assert (run["id"], run["head_sha"], run["status"], run["conclusion"]) == (
            expected["run"], expected["head"], expected["status"], expected["conclusion"]), key
        rows[run["id"]] = api(f"{REPO}/runs/{run['id']}/artifacts?per_page=100")["artifacts"]
        if key == "r03":
            jobs = api(f"{REPO}/runs/{run['id']}/jobs?per_page=100")["jobs"]
            actual = [j for j in jobs if j["id"] == expected["buildJob"]]
            assert len(actual) == 1
            assert (actual[0]["name"], actual[0]["status"], actual[0]["conclusion"]) == ("build-pair", "completed", "success")
        if key == "baseline":
            jobs = api(f"{REPO}/runs/{run['id']}/jobs?per_page=100")["jobs"]
            assert len(jobs) == len(expected["jobs"])
            assert {j["name"]:j["id"] for j in jobs} == expected["jobs"]
            assert all((j["status"],j["conclusion"]) == ("completed","success") for j in jobs)
    for key, expected in M["artifacts"].items():
        hits = [a for a in rows[expected["run"]] if a["name"] == expected["name"]]
        assert len(hits) == 1, key
        a = hits[0]
        assert (a["id"], a["size_in_bytes"], a["digest"], a["expired"]) == (
            expected["id"], expected["size"], "sha256:"+expected["sha"], False), key
    print("Exact run/job/artifact metadata verified; R03/R05 prior run failures retained, predecessor312 diagnostic-only success.")

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def verified_zip(key, dest=None):
    e = M["artifacts"][key]
    # gh handles the artifact endpoint's HTTPS redirect; exact bytes are hashed,
    # and failure/expiration/mismatch is fatal. No alternate download fallback.
    with tempfile.TemporaryDirectory(prefix="nexa-r04-", dir=os.environ.get("RUNNER_TEMP")) as t:
        p = Path(t)/"artifact.zip"
        with p.open("wb") as out:
            subprocess.run(["gh","api",f"{REPO}/artifacts/{e['id']}/zip"],stdout=out,check=True)
        assert p.stat().st_size == e["size"] and sha(p) == e["sha"], key
        with zipfile.ZipFile(p) as z:
            seen = set(); total = 0
            for f in z.infolist():
                n = PurePosixPath(f.filename)
                mode = f.external_attr >> 16
                assert not n.is_absolute() and ".." not in n.parts and "\\" not in f.filename and not f.flag_bits & 1
                assert not stat.S_ISLNK(mode) and (stat.S_IFMT(mode) in (0,stat.S_IFREG,stat.S_IFDIR))
                assert str(n) not in seen; seen.add(str(n))
                total += f.file_size
                assert total <= 512*1024*1024
            assert z.testzip() is None, key
            if dest is not None:
                dest = Path(dest);dest.mkdir(exist_ok=False)
                z.extractall(dest)
        print(f"Artifact {key} {e['id']} SHA256/size/CRC exact")

def main():
    if sys.argv[1:] == ["verify"]:
        verify_metadata()
        for key in ("proof26","proof35"):
            verified_zip(key)
    else:
        assert len(sys.argv) == 3 and sys.argv[1] == "prepare" and sys.argv[2] in ("309","311","312")
        prior = sys.argv[2]
        verify_metadata()
        for key in ("source","native",prior,"pair","fixture"):
            verified_zip(key, M["artifacts"][key]["dest"])
        for path, digest in M["inner"].items():
            assert sha(Path(path)) == digest,path
        print("Exact QA313/secure314 + amended fixture bytes verified; no pair or fixture rebuild.")

if __name__ == "__main__":
    main()
