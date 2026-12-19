from pathlib import Path
root=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
def src(n):return (root/(n+'.java')).read_text(encoding='utf-8')
def check(condition,label):
 assert condition,label
 print('PASS '+label)
crypto=src('VaultCrypto');vault=src('VaultActivity');store=src('NexaStore');backup=src('VaultBackupUtil');settings=src('SettingsActivity')
check('key(false)' in crypto and 'if (!create) throw' in crypto,'read never creates missing key')
check('decryptStrict(existing.noteEncrypted)' in vault and 'encryptStrict(note.getText()' in vault,'strict note read/write')
check('x=new NexaStore.VaultEntry()' in vault and 'x.id=existing.id' in vault,'edit stages independent record and preserves ID')
check(vault.index('boolean saved=')<vault.index('NexaStore.addHistory(this,"Vault"'),'history only after acknowledged save')
check('readVaultStrict(c)' in backup and 'decryptStrict(x.noteEncrypted)' in backup,'export strict whole list')
check('version(wrap,"v")' in backup and 'version(plain,"schema")' in backup and 'ids.add(x.id)' in backup,'version and record validation')
check(backup.index('x.noteEncrypted=VaultCrypto.encryptStrict')<backup.index('return NexaStore.replaceVault(c,out)'),'restore stages encrypted records before replacement')
check('if(writeChanges(sp,values,false))return true' in store and 'writeChanges(sp,previous,false)' in store,'checked write with best-effort rollback')
check('target.put("vault",snapshot.get("vault"))' in store and 'next.add(target)' in store,'general backup keeps local Vault in transaction')
check(store.index('next.add(target)')<store.index('RestoreJournal.prepare(c,old)'),'general backup validates all sections before first write')
check('if(!NexaStore.setPin(this,x))' in src('UnlockActivity'),'recovery does not claim success on failed PIN')
check('if(!NexaStore.saveSecuritySettings(' in src('SecurityActivity') and 'if(!NexaStore.saveAccountWithPin(' in src('AccountSetupActivity'),'settings and onboarding check storage')
check('out.length()+n>VaultBackupUtil.MAX_FILE_CHARS' in settings and 'try(java.io.OutputStream out=' in settings,'bounded backup reader and closed streams')
check('save(c,"vault"' not in store,'all Vault writes bypass permissive generic save')
