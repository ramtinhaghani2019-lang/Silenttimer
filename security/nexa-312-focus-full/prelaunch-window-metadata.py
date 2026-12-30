#!/usr/bin/env python3
"""Read-only, bounded prelaunch diagnostic: only selected window IDs/types, never raw dump text."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

COMP=re.compile(r"((?:android|com\.[A-Za-z0-9_.]+)/(?:[A-Za-z0-9_.$]+))")
WIN=re.compile(r"Window\{([0-9a-fA-F]+)\s+u[0-9]+\s+([^}]+)\}")
OWNER=re.compile(r"mOwnerUid=([0-9]+)")
TYPE=re.compile(r"\bty=([A-Za-z0-9_-]+)")
KEYS=("mCurrentFocus=","mFocusedApp=","mFocusedWindow=","mInputMethodTarget=","mInputMethodWindow=","mObscuringWindow=")

def query(*args):
    try:
        p=subprocess.run(["adb","shell",*args],capture_output=True,text=True,errors="replace",timeout=4,check=False)
        return ("ok",p.stdout[:300000]) if p.returncode==0 else ("failed","")
    except (subprocess.TimeoutExpired,OSError):
        return ("unavailable","")

def value(pattern,string):
    m=pattern.search(string)
    return m.group(1) if m else None

def parse(raw):
    selected,counts,owners,types=[],{}, {}, {}
    current=None
    for line in raw.splitlines()[:8192]:
        line=line.strip()
        if line.startswith("Window #"):
            current=value(WIN,line)
        if current:
            owner,typ=value(OWNER,line),value(TYPE,line)
            if owner:owners[current]=owner
            if typ:types[current]=typ
        for key in KEYS:
            if not line.startswith(key):continue
            counts[key]=counts.get(key,0)+1
            if len(selected)>=24:continue
            w=WIN.search(line)
            selected.append({"field":key,"id":w.group(1) if w else None,
                             "component":value(COMP,w.group(2) if w else line),
                             "unknownTitleHash":hashlib.sha256(w.group(2).encode()).hexdigest()[:20] if w else None,
                             "nullValue":line.endswith("=null")})
    for item in selected:
        item["ownerUid"]=owners.get(item["id"]);item["type"]=types.get(item["id"])
    return {"fieldCounts":counts,"selected":selected}

if __name__=="__main__":
    a=argparse.ArgumentParser();a.add_argument("--out",required=True);args=a.parse_args()
    state,raw=query("dumpsys","-t","3","window")
    proof={"status":state,"metadata":parse(raw),"diagnosticOnly":True}
    Path(args.out).write_text(json.dumps(proof,indent=2)+"\n")
    print(json.dumps(proof))
