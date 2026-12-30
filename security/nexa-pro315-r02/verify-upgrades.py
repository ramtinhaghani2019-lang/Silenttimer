#!/usr/bin/env python3
"""Strict independent verification of each actual 312/314 synthetic in-place gate."""
import base64,json,re,sys
from pathlib import Path
root=Path(sys.argv[1]);api=sys.argv[2];assert api in ('26','35')
assert {d.name for d in root.iterdir()}=={'297','298','299','300','302','304','305','307','308','309','310','311','312','314'}
expected_files={'annual-preservation.txt','api.txt','install-new-test.txt','install-new.txt','install-old-test.txt','new-badging.txt','install-old.txt','new-signer.txt','ocr-baseline.txt','old-badging.txt','old-signer.txt','seed.txt','verify.txt','ocr-baseline-values.txt','ocr-candidate-values.txt','ocr-candidate.txt','ocr-parity-diff.txt','ocr-parity-result.txt','partial-restore.txt','pilot.txt','recovery-after-force-stop.txt','recovery-result.txt','result.txt','transfer.txt'}
def cert(s):
 c=re.findall(r'certificate SHA-256 digest: ([0-9a-f]{64})',s);assert len(c)==1;return c[0]
def pass1(s):
 assert len(re.findall(r'^OK \(1 test\)\s*$',s,re.M))==1 and not re.search(r'FAILURES!!!|Error in |INSTRUMENTATION_FAILED|Process crashed|Tests run:.*Failures:',s),s
result={}
for v in ('312','314'):
 d=root/v;assert {f.name for f in d.iterdir()}==expected_files,(v,sorted(f.name for f in d.iterdir()))
 read=lambda n:(d/n).read_text()
 assert read('api.txt').strip()==api
 for n in ['install-old.txt','install-old-test.txt','install-new.txt','install-new-test.txt']:
  assert len(re.findall(r'^Success\s*$',read(n),re.M))==1 and 'Failure' not in read(n),(v,n)
 for n in ['seed.txt','verify.txt','annual-preservation.txt','ocr-baseline.txt','ocr-candidate.txt','partial-restore.txt','recovery-after-force-stop.txt','transfer.txt']:pass1(read(n))
 assert cert(read('old-signer.txt'))==cert(read('new-signer.txt'))
 for n,num in [('old-badging.txt',v),('new-badging.txt','315')]:
  x=read(n);assert f"package: name='com.example.silenttimer.regression' versionCode='{num}'" in x and 'application-debuggable' not in x
 assert read('ocr-parity-diff.txt')=='' and read('ocr-baseline-values.txt')==read('ocr-candidate-values.txt')
 values={};lines=read('ocr-baseline-values.txt').splitlines();assert len(lines)==3
 for line in lines:
  match=re.fullmatch(r'INSTRUMENTATION_STATUS: nexa_ocr_(english|persian|png)=(.+)',line);assert match and match[1] not in values;values[match[1]]=match[2]
 assert set(values)=={'english','persian','png'} and base64.b64decode(values['english'],validate=True)==b'1234567890' and values['png']=='1450x300'
 assert base64.b64decode(values['persian'],validate=True).decode('utf-8').strip()
 assert read('ocr-parity-result.txt').strip()=='PASS synthetic OCR parity across same emulator and PNG decoder smoke test'
 assert read('result.txt').strip()=='PASS in-place install + same signing certificate + synthetic PIN, recovery, Keystore Vault, reminders, preferences, media and limiter preserved'
 assert read('recovery-result.txt').strip()=='PASS durable encrypted rollback after force-stop and new process startup'
 pilot=read('pilot.txt'); pairs=re.findall(r'^com\.example\.silenttimer\.pilot (\d+) cert ([0-9a-f]{64}) APK SHA-256 ([0-9a-f]{64})$',pilot,re.M);assert len(pairs)==2 and pairs[0][0]==v and pairs[1][0]=='315' and pairs[0][1]==pairs[1][1] and pairs[0][2]!=pairs[1][2]
 assert len(re.findall(r'^Success\s*$',pilot,re.M))==2 and re.search(rf'versionCode={v} ',pilot) and 'versionCode=315 ' in pilot and pilot.count('Pilot certificate mismatch')==1 and pilot.count('android.permission.READ_CONTACTS: granted=true')==2
 assert 'PASS pilot coexistence, wrong-key rejection, retained synthetic permission and version upgrade' in pilot
 result[v]={'api':int(api),'files':len(expected_files),'realFixtureMethods':8,'actualSameSigner':True,'actualPilotSameSigner':True,'ocrParity':True,'annualRawPreservation':True,'recovery':True,'transfer':True,'exactReceiptAndLedgerDataInVerifyFixture':True,'exactReceiptAndLedgerRawTransfer':True,'passed':True}
print(json.dumps(result,indent=2))
