"""Reviewed annual persistence scope: all prior normalized text remains exact."""
from pathlib import Path
from hashlib import sha256
from verify_311_reviewed_source import baseline310,records
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
assert set(records)=={'OccasionStore','PortableBackupSchema','OccasionEditActivity','AnnualOccasionsActivity','SettingsActivity','BackupComparison'}
for n in records: baseline310(n,get(n))
schema=get('PortableBackupSchema');store=get('OccasionStore');codec=get('OccasionRawCodec')
assert 'section==2&&"items".equals(key))return OccasionRawCodec.validatePortable(value)' in schema
assert 'for(Row row:rows(raw))if(!ids.add(row.data().id))throw invalid()' in codec
assert 'next.add(rows.get(i).raw)' in store and 'rows.get(target).mergeKnown(fresh)' in store
assert 'synchronized(NexaStore.class)' in store and 'expected.equals(hash(row.raw))' in store
assert 'if(!NexaStore.commitChanges' in store and store.index('if(!NexaStore.commitChanges')<store.index('replacement.reviewedHash=nextHash')
assert 'new Occasion(d.id)' in store and 'new Occasion()' not in store
edit=get('OccasionEditActivity');save=edit[edit.index('private void save()'):]
assert save.index('OccasionStore.add(this,e)')<save.index('OccasionScheduler.schedule(this,e)')<save.index('NexaStore.addHistory')
assert 'return;' in save[save.index('OccasionStore.update(this,e)'):save.index('OccasionScheduler.schedule(this,e)')]
annual=get('AnnualOccasionsActivity')
assert 'nexa_occasion_retained_warning' in annual
assert annual.index('if(!OccasionStore.delete(this,e))')<annual.index('OccasionScheduler.cancel(this,e)')
assert 'if(!OccasionStore.update(this,changed))' in annual
settings=get('SettingsActivity');export=settings[settings.index('String plain=NexaStore.exportJson(this)'):settings.index('}else if(r==REQ_IMPORT)',settings.index('String plain=NexaStore.exportJson(this)'))]
assert export.index('OccasionRawCodec.portableValid')<export.index('PortableBackupUtil.seal(plain')<export.index('writeBackup')
assert export.index('if(restorable)')<export.index('exportFinished(BackupHealth.GENERAL)')<export.index('}else{')<export.index('فایل رمزگذاری‌شدهٔ حفظ داده')
comparison=get('BackupComparison')
assert 'annualRestoreBlocked=source.has("items")&&!OccasionRawCodec.portableValid(incomingAnnual)' in comparison
assert 'if(!annualRestoreBlocked)throw invalidAnnual' in comparison and 'rawAnnualCount(incomingAnnual)' in comparison
print('PASS: shared strict annual validation, raw row and unknown-token preservation, reviewed writes before scheduler/history, exact prior normalization')
