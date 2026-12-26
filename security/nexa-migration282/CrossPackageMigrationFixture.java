package com.example.silenttimer;

import android.content.Context;
import android.os.Bundle;
import android.util.Base64;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Synthetic fixture only, installed on isolated emulators. Never packaged in the app. */
@RunWith(AndroidJUnit4.class)
public class CrossPackageMigrationFixture {
    private static final String SOURCE="com.example.silenttimer.regression", DEST="com.example.silenttimer.pilot";
    private static final String GENERAL="synthetic-general-fixture", MEDIA="synthetic-photos-fixture", VAULT="synthetic-vault-fixture";
    private static final String SRC_PIN="2468", DST_PIN="9753", SRC_RECOVERY="SYNTHETIC-SOURCE-RECOVERY", DST_RECOVERY="SYNTHETIC-DEST-RECOVERY";
    private static final String RECEIPT="migration-receipt", REMINDER="migration-reminder";
    private Context context(String expect,int version){Context c=ApplicationProvider.getApplicationContext();assertEquals(expect,c.getPackageName());assertEquals(version,BuildConfig.VERSION_CODE);return c;}
    private void send(String key,byte[] data){assertTrue(data.length>0&&data.length<20000);Bundle b=new Bundle();b.putString("MIGRATION_"+key,Base64.encodeToString(data,Base64.NO_WRAP));InstrumentationRegistry.getInstrumentation().sendStatus(2,b);}
    private byte[] receive(String key){String s=InstrumentationRegistry.getArguments().getString("migration"+key);assertNotNull(s);byte[] b=Base64.decode(s,Base64.NO_WRAP);assertTrue(b.length>0&&b.length<20000);return b;}
    private String text(byte[] b){return new String(b,StandardCharsets.UTF_8);}
    private void common(Context c)throws Exception{
        PersonalFinance.Book b=PersonalFinanceStore.load(c);assertEquals(1,b.entries.size());PersonalFinance.Entry e=b.entries.get(0);assertEquals("migration-entry",e.id);assertEquals(300001L,e.rial);assertEquals("حساب نمونه",PersonalFinance.Book.label(b.accounts,e.account));assertEquals("دسته نمونه",PersonalFinance.Book.label(b.categories,e.category));assertEquals(Long.valueOf(999999L),b.budgets.get(PersonalFinance.month(e.when)));
        assertEquals("day,-finance,timer,links,attention",HomeLayout.load(c).cards.encode());assertTrue(HomeLayout.load(c).links.encode().startsWith("-today,docs,lists,"));assertEquals(HomePresets.Mode.CUSTOM,HomePresets.active(c));
        assertEquals("یادآوری آزمایشی",NexaStore.reminder(c,REMINDER).title);assertEquals(45,c.getSharedPreferences("silent_timer_prefs",0).getInt("minutes",0));
        assertEquals(1,NexaStore.documents(c).size());assertEquals("migration-document",NexaStore.documents(c).get(0).id);assertEquals("مدرک نمونه",NexaStore.documents(c).get(0).title);
        assertEquals(1,NexaStore.shoppingReceipts(c).size());assertEquals(RECEIPT,NexaStore.shoppingReceipts(c).get(0).id);assertEquals(12000L,NexaStore.shoppingReceipts(c).get(0).amount);
    }
    private void vault(Context c)throws Exception{assertEquals(1,NexaStore.readVaultStrict(c).size());NexaStore.VaultEntry e=NexaStore.readVaultStrict(c).get(0);assertEquals("migration-vault",e.id);assertEquals("fixture-secret",VaultCrypto.decryptStrict(e.secretEncrypted));assertEquals("fixture-user",VaultCrypto.decryptStrict(e.usernameEncrypted));assertEquals("یادداشت",VaultCrypto.decryptStrict(e.noteEncrypted));}
    private String photo(Context c)throws Exception{NexaStore.ShoppingReceipt r=NexaStore.shoppingReceipts(c).get(0);assertTrue(AttachmentStore.isOwnedPath(c,r.localPath));String digest=ReceiptMedia.digest(new File(r.localPath));assertEquals(r.sha256,digest);return digest;}
    @Test public void exportFrom280()throws Exception{
        Context c=context(SOURCE,280);assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());assertTrue(NexaStore.shoppingReceipts(c).isEmpty());assertTrue(NexaStore.setPin(c,SRC_PIN));assertTrue(NexaStore.setRecoveryCode(c,SRC_RECOVERY));
        new HomeLayout("day,-finance,timer,links,attention","-today,docs,lists").save(c);assertTrue(c.getSharedPreferences("silent_timer_prefs",0).edit().putInt("minutes",45).commit());
        long issued=PersianDateUtil.toMillis(1405,10,5,12,0);
        PersonalFinanceStore.update(c,b->{b.addName(true,"migration-account","حساب نمونه");b.addName(false,"migration-category","دسته نمونه");b.put(new PersonalFinance.Entry("migration-entry","migration-account","migration-category",PersonalFinance.EXPENSE,300001L,issued,"شرح آزمایشی"));b.setBudget(PersonalFinance.month(issued),999999L);});
        NexaStore.Reminder r=new NexaStore.Reminder();r.id=REMINDER;r.title="یادآوری آزمایشی";r.whenMillis=issued;r.active=false;NexaStore.saveReminders(c,Collections.singletonList(r));
        NexaStore.DocumentItem doc=new NexaStore.DocumentItem();doc.id="migration-document";doc.title="مدرک نمونه";doc.issueDate=issued;doc.expiryDate=issued+86400000L;NexaStore.addDocument(c,doc);
        NexaStore.VaultEntry v=new NexaStore.VaultEntry();v.id="migration-vault";v.title="synthetic fixture";v.type="آزمایشی";v.usernameEncrypted=VaultCrypto.encryptStrict("fixture-user");v.secretEncrypted=VaultCrypto.encryptStrict("fixture-secret");v.noteEncrypted=VaultCrypto.encryptStrict("یادداشت");assertTrue(NexaStore.replaceVault(c,Collections.singletonList(v)));
        File f=new File(AttachmentStore.moduleDir(c,"shopping"),"fixture.img");try(FileOutputStream out=new FileOutputStream(f)){Bitmap bitmap=Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888);bitmap.eraseColor(Color.BLUE);assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));bitmap.recycle();}
        NexaStore.ShoppingReceipt receipt=new NexaStore.ShoppingReceipt();receipt.id=RECEIPT;receipt.title="رسید نمونه";receipt.amount=12000L;receipt.localPath=f.getPath();receipt.sha256=ReceiptMedia.digest(f);NexaStore.saveShoppingReceipts(c,Collections.singletonList(receipt));
        SecurityGate.unlock();try{
            common(c);vault(c);String digest=photo(c);String general=PortableBackupUtil.exportEncrypted(c,GENERAL);JSONObject plain=new JSONObject(PortableBackupUtil.open(general,GENERAL));JSONObject root=plain.getJSONObject("nexa");assertFalse(root.has("pin_secure"));assertFalse(root.has("recovery_code_secure"));assertFalse(root.has("vault"));
            ByteArrayOutputStream photos=new ByteArrayOutputStream();assertEquals(1,ReceiptMedia.exportPhotos(c,photos,MEDIA,SecurityGate.token()));String sealed=VaultBackupUtil.exportVault(c,VAULT);
            common(c);vault(c);assertEquals(digest,photo(c));assertTrue(c.getSharedPreferences("migration_test_only",0).edit().putString("photo_digest",digest).commit());
            send("GENERAL",general.getBytes(StandardCharsets.UTF_8));send("MEDIA",photos.toByteArray());send("VAULT",sealed.getBytes(StandardCharsets.UTF_8));send("DIGEST",digest.getBytes(StandardCharsets.UTF_8));
        }finally{SecurityGate.lock();}
    }
    @Test public void importInto282()throws Exception{
        Context c=context(DEST,282);assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());assertTrue(NexaStore.shoppingReceipts(c).isEmpty());assertTrue(NexaStore.readVaultStrict(c).isEmpty());assertTrue(NexaStore.setPin(c,DST_PIN));assertTrue(NexaStore.setRecoveryCode(c,DST_RECOVERY));
        String general=text(receive("GENERAL")),sealed=text(receive("VAULT")),digest=text(receive("DIGEST"));byte[] media=receive("MEDIA");
        SecurityGate.unlock();try{
            long token=SecurityGate.token();PilotTransfer plan=PilotTransfer.review(c,general,GENERAL,token);assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());assertTrue(NexaStore.shoppingReceipts(c).isEmpty());assertTrue(plan.apply(c));assertFalse(plan.apply(c));common(c);
            assertTrue(NexaStore.readVaultStrict(c).isEmpty());assertFalse(AttachmentStore.isOwnedPath(c,NexaStore.shoppingReceipts(c).get(0).localPath));assertEquals(digest,NexaStore.shoppingReceipts(c).get(0).sha256);
            assertEquals(1,ReceiptMedia.inspect(c,new ByteArrayInputStream(media),MEDIA,token));assertFalse(AttachmentStore.isOwnedPath(c,NexaStore.shoppingReceipts(c).get(0).localPath));assertEquals(1,ReceiptMedia.restore(c,new ByteArrayInputStream(media),MEDIA,token));assertEquals(digest,photo(c));assertEquals(0,ReceiptMedia.restore(c,new ByteArrayInputStream(media),MEDIA,token));
            VaultBackupUtil.Review review=new VaultBackupUtil.Review(c,sealed,VAULT,token);assertEquals(1,review.incoming);assertEquals(0,review.current);assertTrue(review.apply(c,VAULT));assertFalse(review.apply(c,VAULT));vault(c);common(c);assertEquals(digest,photo(c));
            assertTrue(NexaStore.verifyPin(c,DST_PIN));assertTrue(NexaStore.verifyRecoveryCode(c,DST_RECOVERY));assertTrue(c.getSharedPreferences("migration_test_only",0).edit().putString("photo_digest",digest).commit());
        }finally{SecurityGate.lock();}
    }
    @Test public void verifySourceStillPresent()throws Exception{Context c=context(SOURCE,280);common(c);assertEquals(c.getSharedPreferences("migration_test_only",0).getString("photo_digest",""),photo(c));vault(c);assertTrue(NexaStore.verifyPin(c,SRC_PIN));assertTrue(NexaStore.verifyRecoveryCode(c,SRC_RECOVERY));}
    @Test public void verifyDestinationAfterRestart()throws Exception{Context c=context(DEST,282);common(c);assertEquals(c.getSharedPreferences("migration_test_only",0).getString("photo_digest",""),photo(c));vault(c);assertTrue(NexaStore.verifyPin(c,DST_PIN));assertTrue(NexaStore.verifyRecoveryCode(c,DST_RECOVERY));}
}
