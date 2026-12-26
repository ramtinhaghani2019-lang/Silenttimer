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
    @Test public void seedOnBuild278()throws Exception{
        Context c=ctx();assertEquals(278,BuildConfig.VERSION_CODE);
        new HomeLayout("day,-finance,timer,links,attention","-today,docs,lists").save(c);
        assertTrue(NexaStore.setPin(c,"2468"));assertTrue(NexaStore.setRecoveryCode(c,"SYNTHETIC-RECOVERY-CODE"));
        NexaStore.VaultEntry e=new NexaStore.VaultEntry();e.id="phase_c_upgrade_vault";e.title="synthetic fixture";e.type="آزمایشی";e.usernameEncrypted=VaultCrypto.encryptStrict("fixture-user");e.secretEncrypted=VaultCrypto.encryptStrict("fixture-secret");e.noteEncrypted=VaultCrypto.encryptStrict("یادداشت");
        assertTrue(NexaStore.replaceVault(c,Collections.singletonList(e)));
        NexaStore.Reminder r=new NexaStore.Reminder();r.id="phase_c_upgrade_reminder";r.title="یادآوری آزمایشی";NexaStore.saveReminders(c,Collections.singletonList(r));
        assertTrue(c.getSharedPreferences("nexa_annual_occasions",0).edit().putString("phase_c_upgrade_marker","annual-fixture").commit());
        assertTrue(c.getSharedPreferences("silent_timer_prefs",0).edit().putInt("minutes",45).commit());
        assertTrue(AuthAttemptLimiter.reserveAt(c,AuthAttemptLimiter.Channel.EMAIL_SEND,1234,1));
        File f=new File(AttachmentStore.moduleDir(c,"phase_c_fixture"),"fixture.img");try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[]{1,2,3,4});}
        assertEquals(4,f.length());
        SecurityGate.unlock();
        // Seed only synthetic existing Pro data on the previously verified 278 app.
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
        try(FileOutputStream out=new FileOutputStream(new File(c.getFilesDir(),"synthetic-272.transfer"))){
            out.write(PortableBackupUtil.exportEncrypted(c,"synthetic-transfer-272").getBytes("UTF-8"));
        }
    }
    @Test public void readAfterBuild279()throws Exception{
        Context c=ctx();assertEquals(279,BuildConfig.VERSION_CODE);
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

    }
}
