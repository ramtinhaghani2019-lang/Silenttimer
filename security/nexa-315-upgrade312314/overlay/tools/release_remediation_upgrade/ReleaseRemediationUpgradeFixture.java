package com.example.silenttimer;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Collections;

/** Isolated emulator only, copied to androidTest in the dedicated upgrade job. */
@RunWith(AndroidJUnit4.class)
public class ReleaseRemediationUpgradeFixture {
    private Context ctx(){return ApplicationProvider.getApplicationContext();}
    @Test public void seedOnPriorBuild()throws Exception{
        Context c=ctx();
        int expected=Integer.parseInt(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("nexaExpectedPrior","0"));
        assertTrue(expected==297||expected==298||expected==299||expected==300||expected==302||expected==304||expected==305||expected==307||expected==308||expected==309||expected==310||expected==311||expected==312||expected==314);assertEquals(expected,BuildConfig.VERSION_CODE);
        new HomeLayout("day,-finance,timer,links,attention","-today,docs,lists").save(c);
        assertTrue(NexaStore.setPin(c,"2468"));assertTrue(NexaStore.setRecoveryCode(c,"SYNTHETIC-RECOVERY-CODE"));
        NexaStore.VaultEntry e=new NexaStore.VaultEntry();e.id="phase_c_upgrade_vault";e.title="synthetic fixture";e.type="آزمایشی";e.usernameEncrypted=VaultCrypto.encryptStrict("fixture-user");e.secretEncrypted=VaultCrypto.encryptStrict("fixture-secret");e.noteEncrypted=VaultCrypto.encryptStrict("یادداشت");
        assertTrue(NexaStore.replaceVault(c,Collections.singletonList(e)));
        NexaStore.Reminder r=new NexaStore.Reminder();r.id="phase_c_upgrade_reminder";r.title="یادآوری آزمایشی";NexaStore.saveReminders(c,Collections.singletonList(r));
        assertTrue(c.getSharedPreferences("nexa_annual_occasions",0).edit().putString("phase_c_upgrade_marker","annual-fixture").commit());
        // Dormant synthetic battery fixture: do not let an actual battery broadcast rearm this latch.
        AppPrefs.setMonitoringEnabled(c,false);
        assertTrue(c.getSharedPreferences("silent_timer_prefs",0).edit().putInt("minutes",45)
                .putInt("low_battery_threshold",12).putBoolean("low_battery_alarm_latched",true)
                .putBoolean("low_battery_alarm_enabled",false).putBoolean("charge_alarm_enabled",false)
                .putBoolean("theft_guard_enabled",false).commit());
        try(FileOutputStream prior=new FileOutputStream(new File(c.getFilesDir(),"upgrade-prior-version.fixture"))){
            prior.write(String.valueOf(expected).getBytes("UTF-8"));
        }
        assertTrue(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.EMAIL_SEND,1234,1));
        File f=new File(AttachmentStore.moduleDir(c,"phase_c_fixture"),"fixture.img");try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[]{1,2,3,4});}
        assertEquals(4,f.length());
        SecurityGate.unlock();
        // Seed only synthetic existing Pro data on the previously verified prior app.
        long issued=PersianDateUtil.toMillis(1405,10,5,12,0);
        PersonalFinanceStore.update(c,b->{b.addName(true,"upgrade-account","حساب نمونه");b.addName(false,"upgrade-category","دسته نمونه");b.put(new PersonalFinance.Entry("upgrade-entry","upgrade-account","upgrade-category",PersonalFinance.EXPENSE,300001L,issued,"شرح آزمایشی"));b.setBudget(PersonalFinance.month(issued),999999L);});
        NexaStore.DocumentItem doc=new NexaStore.DocumentItem();doc.id="upgrade-document";doc.title="مدرک نمونه";doc.issueDate=issued;doc.expiryDate=issued+86400000L;NexaStore.addDocument(c,doc);
        assertTrue(c.getSharedPreferences(R03HomeUi.STORE,0).edit().putBoolean(R03HomeUi.MODE,true).commit());
        File image=new File(AttachmentStore.moduleDir(c,"shopping"),"synthetic.img");
        try(FileOutputStream stream=new FileOutputStream(image)){
            android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(40,40,android.graphics.Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(android.graphics.Color.BLUE);
            assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream));
        }
        NexaStore.ShoppingReceipt receipt=new NexaStore.ShoppingReceipt();
        receipt.localPath=image.getPath();receipt.sha256=ReceiptMedia.digest(image);
        NexaStore.saveShoppingReceipts(c,Collections.singletonList(receipt));
        try(FileOutputStream stream=new FileOutputStream(new File(c.getFilesDir(),"synthetic-photo.transfer"))){
            assertEquals(1,ReceiptMedia.exportPhotos(c,stream,"synthetic-images-transfer",SecurityGate.token()));
        }
        try(FileOutputStream file=new FileOutputStream(new File(c.getFilesDir(),"synthetic-vault.transfer"))){
            file.write(VaultBackupUtil.exportVault(c,"synthetic-vault-transfer").getBytes("UTF-8"));
        }
        NexaStore.Medicine medication=new NexaStore.Medicine();medication.id="upgrade-medicine";medication.name="synthetic medication";medication.dose="fixture-dose";medication.doctor="fixture-clinician";medication.firstDoseMillis=issued;medication.nextDoseMillis=issued+8L*3600000L;medication.intervalHours=8;medication.active=false;
        NexaStore.saveMedicines(c,Collections.singletonList(medication));
        NexaStore.MedicineDoseLog dose=new NexaStore.MedicineDoseLog();dose.id="upgrade-med-log";dose.medicineId=medication.id;dose.scheduledAt=issued;dose.takenAt=issued;dose.status="taken_on_time";
        NexaStore.saveMedicineDoseLogs(c,Collections.singletonList(dose));
        for(String key:new String[]{"medicines","medicine_dose_logs"}){
            String value=c.getSharedPreferences("nexa_store",0).getString(key,null);assertNotNull(value);
            try(FileOutputStream stream=new FileOutputStream(new File(c.getFilesDir(),"upgrade-"+key+".fixture"))){stream.write(value.getBytes("UTF-8"));}
        }
        // Builds 299, 300, 302, 304 and 305 know this independent archive; verify it survives update and backup merge.
        if(expected==299||expected==300||expected==302||expected==304||expected==305||expected==307||expected==308||expected==309||expected==310||expected==311||expected==312||expected==314){
            long at=issued-2L*3600000L;
            org.json.JSONObject row=new org.json.JSONObject().put("id","upgrade-299-archive").put("medicineId","upgrade-299-archive-parent")
                .put("name","synthetic prior history").put("dose","fixture-dose").put("firstDose",at-3600000L)
                .put("scheduledAt",at).put("takenAt",0).put("status","skipped");
            String archive=new org.json.JSONArray().put(row).toString();
            assertTrue(c.getSharedPreferences("nexa_store",0).edit().putString("medicine_history_archive_v1",archive).commit());
            try(FileOutputStream stream=new FileOutputStream(new File(c.getFilesDir(),"upgrade-archive.fixture"))){stream.write(archive.getBytes("UTF-8"));}
        }
        NexaStore.LedgerParty lp=new NexaStore.LedgerParty();lp.id="upgrade-ledger-party";lp.name="synthetic ledger";NexaStore.saveLedgerParties(c,Collections.singletonList(lp));
        NexaStore.LedgerEntry le=new NexaStore.LedgerEntry();le.id="upgrade-ledger-entry";le.partyId=lp.id;le.amount=1234567L;le.kind="DEBT";le.dateMillis=issued;le.note="synthetic ledger amount";NexaStore.saveLedgerEntries(c,Collections.singletonList(le));
        for(String key:new String[]{"ledger_parties","ledger_entries"}){String data=c.getSharedPreferences("nexa_store",0).getString(key,null);assertNotNull(data);try(FileOutputStream file=new FileOutputStream(new File(c.getFilesDir(),"upgrade-"+key+".fixture"))){file.write(data.getBytes("UTF-8"));}}
        if(expected==312||expected==314){
            String raw="{\"v\":1,\"lots\":[{\"group\":\"synthetic\",\"label\":\"receipt\",\"note\":\"fixture\",\"purchase\":{\"id\":\"upgrade-buy\",\"qty\":\"2.5\",\"principalRial\":\"1000\",\"feeRial\":\"3\",\"nominalRate\":\"400\",\"actual\":\"1700000000000\",\"entered\":\"1700000001000\"},\"sales\":[{\"id\":\"upgrade-sale\",\"qty\":\"1.25\",\"grossRial\":\"700\",\"feeRial\":\"2\",\"nominalRate\":\"560\",\"actual\":\"1700000002000\",\"entered\":\"1700000003000\"}],\"marks\":[]}]}";
            Class<?> codec=Class.forName("com.example.silenttimer.ReceiptLotCodec");java.lang.reflect.Method validate=codec.getDeclaredMethod("validate",Object.class);validate.setAccessible(true);assertEquals(raw,validate.invoke(null,raw));
            assertTrue(c.getSharedPreferences("nexa_store",0).edit().putString("receipt_unit_lots_v1",raw).commit());
            try(FileOutputStream file=new FileOutputStream(new File(c.getFilesDir(),"upgrade-receipt-unit.fixture"))){file.write(raw.getBytes("UTF-8"));}
        }
        try(FileOutputStream out=new FileOutputStream(new File(c.getFilesDir(),"synthetic-272.transfer"))){
            out.write(PortableBackupUtil.exportEncrypted(c,"synthetic-transfer-272").getBytes("UTF-8"));
        }
        if(expected==310||expected==311||expected==312||expected==314){
            String annualRaw="[{\"id\":\"upgrade-valid\",\"calendar\":\"gregorian\",\"year\":2025,\"month\":2,\"day\":14,\"future\":1.2300e+4},{\"id\":\"upgrade-invalid\",\"calendar\":\"gregorian\",\"year\":2025,\"month\":2,\"day\":30}]";
            assertTrue(c.getSharedPreferences("nexa_annual_occasions",0).edit().putString("items",annualRaw).commit());
            try(FileOutputStream file=new FileOutputStream(new File(c.getFilesDir(),"upgrade-annual-raw.fixture"))){file.write(annualRaw.getBytes("UTF-8"));}
        }
    }
    @Test public void readAfterBuild315()throws Exception{
        Context c=ctx();assertEquals(315,BuildConfig.VERSION_CODE);
        assertEquals("day,-finance,timer,links,attention",HomeLayout.load(c).cards.encode());
        assertTrue(HomeLayout.load(c).links.encode().startsWith("-today,docs,lists,"));
        assertEquals(HomePresets.Mode.CUSTOM,HomePresets.active(c));
        assertTrue(NexaStore.verifyPin(c,"2468"));assertTrue(NexaStore.verifyRecoveryCode(c,"SYNTHETIC-RECOVERY-CODE"));assertEquals("annual-fixture",c.getSharedPreferences("nexa_annual_occasions",0).getString("phase_c_upgrade_marker",""));
        assertEquals(45,c.getSharedPreferences("silent_timer_prefs",0).getInt("minutes",0));assertEquals("یادآوری آزمایشی",NexaStore.reminder(c,"phase_c_upgrade_reminder").title);
        NexaStore.VaultEntry e=NexaStore.readVaultStrict(c).get(0);assertEquals("phase_c_upgrade_vault",e.id);assertEquals("fixture-secret",VaultCrypto.decryptStrict(e.secretEncrypted));assertEquals("fixture-user",VaultCrypto.decryptStrict(e.usernameEncrypted));assertEquals("یادداشت",VaultCrypto.decryptStrict(e.noteEncrypted));
        assertEquals(1,c.getSharedPreferences("nexa_auth_attempts_v1",0).getInt("EMAIL_SENDcount",0));
        assertEquals(4,new File(AttachmentStore.moduleDir(c,"phase_c_fixture"),"fixture.img").length());
        PersonalFinance.Book book=PersonalFinanceStore.load(c);
        assertEquals(1,book.entries.size());PersonalFinance.Entry entry=book.entries.get(0);assertEquals("upgrade-entry",entry.id);assertEquals(300001L,entry.rial);assertEquals("حساب نمونه",PersonalFinance.Book.label(book.accounts,entry.account));assertEquals("دسته نمونه",PersonalFinance.Book.label(book.categories,entry.category));assertEquals(Long.valueOf(999999L),book.budgets.get(PersonalFinance.month(entry.when)));
        assertEquals(1,NexaStore.documents(c).size());assertEquals("upgrade-document",NexaStore.documents(c).get(0).id);assertEquals("مدرک نمونه",NexaStore.documents(c).get(0).title);assertTrue(R03HomeUi.dark(c));
        for(String key:new String[]{"medicines","medicine_dose_logs"}){
            String before=new String(java.nio.file.Files.readAllBytes(new File(c.getFilesDir(),"upgrade-"+key+".fixture").toPath()),"UTF-8");
            assertEquals(before,c.getSharedPreferences("nexa_store",0).getString(key,null));
        }
        int prior=Integer.parseInt(new String(java.nio.file.Files.readAllBytes(new File(c.getFilesDir(),"upgrade-prior-version.fixture").toPath()),"UTF-8"));
        assertEquals("exact requested prior build",String.valueOf(prior),androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("nexaExpectedPrior",""));
        assertTrue(prior==297||prior==298||prior==299||prior==300||prior==302||prior==304||prior==305||prior==307||prior==308||prior==309||prior==310||prior==311||prior==312||prior==314);
        if(prior==299||prior==300||prior==302||prior==304||prior==305||prior==307||prior==308||prior==309||prior==310||prior==311||prior==312||prior==314){
            String expectedArchive=new String(java.nio.file.Files.readAllBytes(new File(c.getFilesDir(),"upgrade-archive.fixture").toPath()),"UTF-8");
            assertEquals(expectedArchive,c.getSharedPreferences("nexa_store",0).getString("medicine_history_archive_v1",null));
        }else assertFalse(c.getSharedPreferences("nexa_store",0).contains("medicine_history_archive_v1"));
        for(String key:new String[]{"ledger_parties","ledger_entries"}){String raw=new String(java.nio.file.Files.readAllBytes(new File(c.getFilesDir(),"upgrade-"+key+".fixture").toPath()),"UTF-8");assertEquals(raw,c.getSharedPreferences("nexa_store",0).getString(key,null));}
        assertEquals(1234567L,NexaStore.ledgerEntries(c).get(0).amount);assertEquals("upgrade-ledger-party",NexaStore.ledgerParties(c).get(0).id);
        if(prior==312||prior==314){String raw=new String(java.nio.file.Files.readAllBytes(new File(c.getFilesDir(),"upgrade-receipt-unit.fixture").toPath()),"UTF-8");assertEquals(raw,c.getSharedPreferences("nexa_store",0).getString("receipt_unit_lots_v1",null));}
        assertFalse("Synthetic dormant monitoring must remain disabled",AppPrefs.isMonitoringEnabled(c));
        assertFalse(AppPrefs.isChargeAlarmEnabled(c));assertFalse(AppPrefs.isTheftGuardEnabled(c));assertFalse(AppPrefs.isLowBatteryAlarmEnabled(c));
        assertEquals(12,AppPrefs.getLowBatteryThreshold(c));assertTrue("Dormant low-battery latch preserved",AppPrefs.isLowBatteryAlarmLatched(c));
        assertEquals(1,NexaStore.medicineDoseLogs(c).size());assertEquals("upgrade-med-log",NexaStore.medicineDoseLogs(c).get(0).id);
        assertEquals("fixture-clinician",NexaStore.medicine(c,"upgrade-medicine").doctor);assertFalse(NexaStore.medicine(c,"upgrade-medicine").active);

    }
}
