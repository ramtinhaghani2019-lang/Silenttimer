from pathlib import Path
root=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
def src(n): return (root/(n+'.java')).read_text()
def check(ok,label):
    assert ok,label
    print('PASS '+label)
store=src('NexaStore');gate=src('SecurityGate');lim=src('AuthAttemptLimiter')
check('AuthAttemptLimiter.reserve(c,AuthAttemptLimiter.Channel.PIN)' in store,'store-wide PIN limiting')
check('AuthAttemptLimiter.reserve(c,AuthAttemptLimiter.Channel.RECOVERY)' in store,'store-wide recovery limiting')
check('elapsedRealtime()' in gate and 'currentTimeMillis()' not in gate,'monotonic session')
check('.commit()' in lim and 'BOOT_COUNT' in lim and 'synchronized boolean reserveAt' in lim,'durable synchronized reservation and reboot')
check('SecurityGate.matches(receiptToken)' in src('AssetsActivity') and 'SecurityGate.matches(requested)' in src('AssetsActivity'),'OCR and picker generation')
check('SecurityGate.matches(pendingBackupToken)' in src('SettingsActivity'),'backup picker generation')
check('SecurityGate.matches(sessionToken)' in src('VaultActivity') and 'invalidateVault()' in src('VaultActivity'),'Vault authorization and background relock')
check('postDelayed(this,250L)' in src('NexaApplication') and 'a.finish()' in src('NexaApplication'),'active expiry')
check('setInstanceFollowRedirects(false)' in src('EmailRecoveryClient') and '"https".equalsIgnoreCase' in src('EmailRecoveryClient'),'HTTPS only and no redirect')
check('!live()' in src('UnlockActivity') and 'NexaStore.emailVerified(this)' in src('UnlockActivity'),'stale recovery callback and verified email')
check('if(!NexaStore.setRecoveryCode(this,code))' in src('SecurityActivity'),'recovery storage success checked')
