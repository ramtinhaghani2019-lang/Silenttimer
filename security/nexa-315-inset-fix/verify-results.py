#!/usr/bin/env python3
"""Strict three-method XML gate, preserving original failure messages and metadata."""
import json,sys,shutil
import xml.etree.ElementTree as ET
from pathlib import Path
source=Path(sys.argv[1]);proof=Path(sys.argv[2]);proof.mkdir(parents=True,exist_ok=True)
want={('com.example.silenttimer.R03OrbitFocusUiTest',n) for n in ('actualEmergencyReadOnly','actualSmartSilentReadOnly','actualSilentHubReadOnly')}
found=[];bad=[];suites=[];reports=sorted(source.rglob('TEST-*.xml'))
for x in reports:
 shutil.copyfile(x,proof/x.name);suite=ET.parse(x).getroot();suites.append({k:suite.get(k) for k in ('tests','failures','errors','skipped')})
 for t in suite.iter('testcase'):
  key=t.get('classname'),t.get('name');found.append(key)
  if any(t.find(tag) is not None for tag in ('failure','error','skipped')):bad.append(key)
result={'reports':len(reports),'suites':suites,'actual':len(found),'expected':3,'unique':len(set(found)),'missing':sorted(want-set(found)),'unexpected':sorted(set(found)-want),'failed_or_skipped':bad};(proof/'gate.json').write_text(json.dumps(result,indent=2)+'\n');print(json.dumps(result))
assert len(reports)==1 and len(found)==3 and set(found)==want and not bad
assert suites[0]['tests']=='3' and all(suites[0][k]=='0' for k in ('failures','errors','skipped'))
