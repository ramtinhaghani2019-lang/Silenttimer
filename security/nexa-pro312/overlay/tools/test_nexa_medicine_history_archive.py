"""Reviewed archival-only data contract. No claim of Android execution."""
from pathlib import Path
from verify_310_reviewed_source import baseline309
from hashlib import sha256
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/example/silenttimer'
get=lambda name:baseline309(name,(src/(name+'.java')).read_text())
h=lambda s:sha256(s.encode()).hexdigest()
original={
    'MedicineScheduler':'96dcf9453771f230718ed1f4c91730a78734adcad1130246ad3b637db5004849',
    'MedicineActionReceiver':'89e352de7059775d8638f32e322fcb11e5e67e7d0ba9ab182d4567d77313a9ed',
    'MedicineAlarmReceiver':'3f40a7f8f12502aaa0e042dfc8d22363340508721be2096aef4c943bc6de8ff9',
    'MedicineStats':'ddb1bad4ca7386d80fa2c3bed283af96b09234c0158b3ebb90e92a5a28c1b70c',
    'ReminderRecoveryPlan':'ecc86fb3f48085253606af24074f36e4daae0592ad185f75486ba62a4eeb28cd',
    'LedgerRecoveryPlan':'0e8cf239c52fd2d59503e1aa6e310d164ef671c03b9bca1f7bef2533c1873f42',
    'SecurityGate':'aad80f066107512a7456d6e4e67d6b93af06baf1b72e50021ee6cb8fb825a20a',
}
for name,digest in original.items():assert h(get(name))==digest,name
from verify_312_reviewed_source import baseline311
manifest=baseline311('AndroidManifest',(root/'app/src/main/AndroidManifest.xml').read_text())
appearance_entry='        <activity android:name=".AppearanceActivity" android:exported="false" />\n'
assert manifest.count(appearance_entry)==1
location_entry='    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />\n'
assert manifest.count(location_entry)==1
assert h(manifest.replace(appearance_entry,'').replace(location_entry,''))=='450b581efdcd86e591005a8410a88fa5bee28c03974e2a7d7740ac86f5492c9b'
p=get('MedicineHistoryArchive');store=get('NexaStore');m=get('MedicineActivity');schema=get('PortableBackupSchema')
backup=get('BackupComparison');transfer=get('PilotTransfer');settings=get('SettingsActivity')
# Only the explicit archive key is writable; all clinical/live reads are review/staleness inputs.
assert 'KEY="medicine_history_archive_v1"' in p
assert p.count('NexaStore.commitChanges(')==1 and 'NexaStore.commitChanges(p,Collections.singletonMap(KEY,after))' in p
assert 'Objects.equals(beforeMed,p.getString(MEDS,null))' in p and 'Objects.equals(beforeLogs,p.getString(LOGS,null))' in p
assert 'Objects.equals(beforeArchive,p.getString(KEY,null))' in p
assert 'Looper.myLooper()!=Looper.getMainLooper()' in p and 'synchronized(NexaStore.class)' in p
assert 'elapsed-openedAt>=TTL' in p and 'TTL=120000L' in p and 'finally{discard();}' in p
assert 'sameCourse(src,dest,now)' in p and 'ambiguous(sp,src)' in p and 'ambiguous(dp,dest)' in p
assert 'inCourse(row,src,now)' in p and 'inCourse(row,dest,now)' in p
assert 'ai.containsKey(k)' in p and 'di.containsKey(k)' in p and 'unique(si,k)==null' in p
assert 'if(liveEvents.contains(row)||archivedEvents.contains(row))conflict=true' in p
assert 'CAPACITY=4000,MAX_CHARS=2*1024*1024' in p and 'cap?null:merged,cap?0:eligible' in p
assert 'if(added==0&&previous instanceof String)return (String)previous' in p
assert 'Conflicting archive identity' in p and 'Conflicting archive event' in p
for bad in ('MedicineScheduler.','ReminderScheduler.','NexaStore.updateMedicine','NexaStore.addMedicine','NexaStore.saveMedicine','AlarmManager','PendingIntent','TodayNotificationManager.'):
    assert bad not in p,bad
assert 'safe.put(MedicineHistoryArchive.KEY' in store
assert 'MedicineHistoryArchive.merge(snapshot.get(MedicineHistoryArchive.KEY),decoded.get(MedicineHistoryArchive.KEY))' in store
assert 'decoded.put(MedicineHistoryArchive.KEY,snapshot.get(MedicineHistoryArchive.KEY))' in store
schema_add='            if(MedicineHistoryArchive.KEY.equals(key))return MedicineHistoryArchive.validate(value);\n'
assert schema.count(schema_add)==1
assert h(schema.replace(schema_add,''))=='4e961c235e00e3e23e1d0723ebbca2054dd5fb9f4403c924fad5c74749879c8f'
assert 'فقط ادغام بدون حذف یا جایگزینی' in transfer and 'آرشیو تاریخی دارو که فقط ادغام می‌شود' in transfer
lo=transfer.index('                int archiveFrom=count(current.get(MedicineHistoryArchive.KEY))')
hi=transfer.index('                int legacyFile=',lo)
transfer_original=(transfer[:lo]+transfer[hi:]).replace('داده‌های عمومی مقصد جایگزین می‌شوند (به‌جز آرشیو تاریخی دارو که فقط ادغام می‌شود). اگر اطلاعاتی داری','تمام داده‌های عمومی مقصد جایگزین می‌شوند. اگر اطلاعاتی داری')
assert h(transfer_original)=='de9e15da867583d3aa3ba02a0ad0447afe691ddb22209324560e545336a699fe'
assert h(get('PortableBackupPolicy'))=='15c993fa3fbe7d62968e82963c41f0f17d021d2e010fd9251149fbcac06d2739' 
# Normalize only exact new backup export/decode snippets. All live store writes, pruning behavior
# and security/rollback paths remain byte-exact to R03.
export='''            // Explicit archive key is portable historical data, never a live dose store.
            safe.put(MedicineHistoryArchive.KEY,safe.containsKey(MedicineHistoryArchive.KEY)?
                MedicineHistoryArchive.validate(safe.get(MedicineHistoryArchive.KEY)):MedicineHistoryArchive.empty());
'''
decode='''            // Old backups and explicit empty archive files never erase existing history.
            if(decoded.containsKey(MedicineHistoryArchive.KEY)){
                decoded.put(MedicineHistoryArchive.KEY,MedicineHistoryArchive.merge(snapshot.get(MedicineHistoryArchive.KEY),decoded.get(MedicineHistoryArchive.KEY)));
            }else if(snapshot.containsKey(MedicineHistoryArchive.KEY)){
                decoded.put(MedicineHistoryArchive.KEY,snapshot.get(MedicineHistoryArchive.KEY));
            }
'''
assert store.count(export)==store.count(decode)==1
assert h(store.replace(export,'').replace(decode,''))=='0bea0208157e853021c8693b0ec1b1aabdb26225dbb09b2716da608d438a98cb'
# Remove only the new independent archive button and read-only viewer from the screen.
old='''        hero.addView(heroActions);
        Button archive=UiKit.secondaryButton(this,"آرشیو تاریخیِ واردشده");
        archive.setContentDescription("مشاهده آرشیو تاریخی واردشده دارو");
        archive.setOnClickListener(v->showMedicineHistoryArchive());hero.addView(archive,UiKit.matchWrap(this,6,0));
        root.addView(hero,UiKit.matchWrap(this,0,11));'''
normalized=m.replace(old,'        hero.addView(heroActions);root.addView(hero,UiKit.matchWrap(this,0,11));')
assert normalized!=m
lo=normalized.index('    /** Historical backup entries are not part')
hi=normalized.index('    private void medicineDialog(NexaStore.Medicine existing)',lo)
view=normalized[lo:hi]
assert 'MedicineHistoryArchive.labels(this)' in view and 'FLAG_SECURE' in view and 'نه اثبات مصرف دارو و نه توصیهٔ درمانی' in view
assert h(normalized[:lo]+normalized[hi:])=='3040c237687c1d7e996edafb02e63509c351359a0a8dd68020844614a3e3f105'
# Exactly scoped references: no scheduler, receiver, stats, Today or other live consumer has this archive class.
references={f.stem for f in src.glob('*.java') if 'MedicineHistoryArchive' in f.read_text()}
assert references=={'MedicineHistoryArchive','NexaStore','PortableBackupSchema','PilotTransfer','BackupComparison','MedicineActivity'},references
assert 'NexaStore.commitChanges' not in backup and 'MedicineHistoryArchive.prepare(' in backup
assert 'medicineArchive.discard()' in backup
assert settings.count('compared.medicineArchive.apply(this)')==1
layout=settings[settings.index('builder.setMessage(null);'):settings.index('android.app.AlertDialog report=builder.create();')]
assert 'reportScroll.addView(reportText' in layout and 'panel.addView(reportScroll' in layout
assert 'reportText.setText(compared.detail+"\\n\\n"+compared.summary)' in layout
assert layout.index('panel.addView(reportScroll')<layout.index('panel.addView(archiveButton')
assert 'getResources().getDisplayMetrics().heightPixels/3' in layout
assert 'قابل افزودن فقط به آرشیو تاریخی: "+compared.medicineArchive.count()' in layout
start=settings.index('if(archiveButton!=null)archiveButton.setOnClickListener')
end=settings.index('report.setOnDismissListener',start)
block=settings[start:end]
assert 'if(!transferActive(token,epoch)||!hubReady())' in block
assert 'if(!transferActive(token,epoch)||!backupAuthorized())return;' in block
assert '.setNegativeButton("انصراف",null).setPositiveButton("افزودن فقط به آرشیو"' in block
assert 'compared.discard()' in block
print('PASS: independent historical archive, only one new data key, byte-exact clinical store and active MED screen after normalization, preserved old backup, union conflict checks, no live archive consumers.')
