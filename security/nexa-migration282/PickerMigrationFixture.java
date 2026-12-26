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
public class PickerMigrationFixture {
    private static final String SOURCE="com.example.silenttimer.regression", DEST="com.example.silenttimer.pilot";
    private static final String GENERAL="synthetic-general-fixture", MEDIA="synthetic-photos-fixture", VAULT="synthetic-vault-fixture";
    private static final String SRC_PIN="2468", DST_PIN="9753", SRC_RECOVERY="SYNTHETIC-SOURCE-RECOVERY", DST_RECOVERY="SYNTHETIC-DEST-RECOVERY";
    private static final String RECEIPT="migration-receipt", REMINDER="migration-reminder";
    private Context context(String expect,int version){Context c=ApplicationProvider.getApplicationContext();assertEquals(expect,c.getPackageName());assertEquals(version,BuildConfig.VERSION_CODE);return c;}
    private void common(Context c)throws Exception{
        PersonalFinance.Book b=PersonalFinanceStore.load(c);assertEquals(1,b.entries.size());PersonalFinance.Entry e=b.entries.get(0);assertEquals("migration-entry",e.id);assertEquals(300001L,e.rial);assertEquals("حساب نمونه",PersonalFinance.Book.label(b.accounts,e.account));assertEquals("دسته نمونه",PersonalFinance.Book.label(b.categories,e.category));assertEquals(Long.valueOf(999999L),b.budgets.get(PersonalFinance.month(e.when)));
        assertEquals("day,-finance,timer,links,attention",HomeLayout.load(c).cards.encode());assertTrue(HomeLayout.load(c).links.encode().startsWith("-today,docs,lists,"));assertEquals(HomePresets.Mode.CUSTOM,HomePresets.active(c));
        assertEquals("یادآوری آزمایشی",NexaStore.reminder(c,REMINDER).title);assertEquals(45,c.getSharedPreferences("silent_timer_prefs",0).getInt("minutes",0));
        assertEquals(1,NexaStore.documents(c).size());assertEquals("migration-document",NexaStore.documents(c).get(0).id);assertEquals("مدرک نمونه",NexaStore.documents(c).get(0).title);
        assertEquals(1,NexaStore.shoppingReceipts(c).size());assertEquals(RECEIPT,NexaStore.shoppingReceipts(c).get(0).id);assertEquals(12000L,NexaStore.shoppingReceipts(c).get(0).amount);
    }
    private void vault(Context c)throws Exception{assertEquals(1,NexaStore.readVaultStrict(c).size());NexaStore.VaultEntry e=NexaStore.readVaultStrict(c).get(0);assertEquals("migration-vault",e.id);assertEquals("fixture-secret",VaultCrypto.decryptStrict(e.secretEncrypted));assertEquals("fixture-user",VaultCrypto.decryptStrict(e.usernameEncrypted));assertEquals("یادداشت",VaultCrypto.decryptStrict(e.noteEncrypted));}
    private String photo(Context c)throws Exception{NexaStore.ShoppingReceipt r=NexaStore.shoppingReceipts(c).get(0);assertTrue(AttachmentStore.isOwnedPath(c,r.localPath));String digest=ReceiptMedia.digest(new File(r.localPath));assertEquals(r.sha256,digest);return digest;}
    @Test public void sourcePickerExport()throws Exception {
        Context c=context(SOURCE,280);assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());assertTrue(NexaStore.shoppingReceipts(c).isEmpty());assertTrue(NexaStore.setPin(c,SRC_PIN));assertTrue(NexaStore.setRecoveryCode(c,SRC_RECOVERY));
        new HomeLayout("day,-finance,timer,links,attention","-today,docs,lists").save(c);assertTrue(c.getSharedPreferences("silent_timer_prefs",0).edit().putInt("minutes",45).commit());
        long issued=PersianDateUtil.toMillis(1405,10,5,12,0);
        PersonalFinanceStore.update(c,b->{b.addName(true,"migration-account","حساب نمونه");b.addName(false,"migration-category","دسته نمونه");b.put(new PersonalFinance.Entry("migration-entry","migration-account","migration-category",PersonalFinance.EXPENSE,300001L,issued,"شرح آزمایشی"));b.setBudget(PersonalFinance.month(issued),999999L);});
        NexaStore.Reminder r=new NexaStore.Reminder();r.id=REMINDER;r.title="یادآوری آزمایشی";r.whenMillis=issued;r.active=false;NexaStore.saveReminders(c,Collections.singletonList(r));
        NexaStore.DocumentItem doc=new NexaStore.DocumentItem();doc.id="migration-document";doc.title="مدرک نمونه";doc.issueDate=issued;doc.expiryDate=issued+86400000L;NexaStore.addDocument(c,doc);
        NexaStore.VaultEntry v=new NexaStore.VaultEntry();v.id="migration-vault";v.title="synthetic fixture";v.type="آزمایشی";v.usernameEncrypted=VaultCrypto.encryptStrict("fixture-user");v.secretEncrypted=VaultCrypto.encryptStrict("fixture-secret");v.noteEncrypted=VaultCrypto.encryptStrict("یادداشت");assertTrue(NexaStore.replaceVault(c,Collections.singletonList(v)));
        File f=new File(AttachmentStore.moduleDir(c,"shopping"),"fixture.img");try(FileOutputStream out=new FileOutputStream(f)){Bitmap bitmap=Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888);int[] px=new int[1024*1024];java.util.Random random=new java.util.Random(282);for(int i=0;i<px.length;i++)px[i]=0xff000000|random.nextInt(0x1000000);bitmap.setPixels(px,0,1024,0,0,1024,1024);assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));bitmap.recycle();}
        NexaStore.ShoppingReceipt receipt=new NexaStore.ShoppingReceipt();receipt.id=RECEIPT;receipt.title="رسید نمونه";receipt.amount=12000L;receipt.localPath=f.getPath();receipt.sha256=ReceiptMedia.digest(f);NexaStore.saveShoppingReceipts(c,Collections.singletonList(receipt));
        assertTrue(f.length()>2*1024*1024);assertTrue(c.getSharedPreferences("migration_test_only",0).edit().putString("photo_digest",photo(c)).commit());
        common(c);vault(c);open(c,SRC_PIN);
        clickDesc("بازیابی کامل اطلاعات عمومی");picker();ui().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);waitApp(c);
        common(c);assertEquals(0L,BackupSchedule.last(c,BackupHealth.GENERAL));mark("cancel picker");
        clickDesc("ساخت پشتیبان اطلاعات عمومی");setFields(GENERAL,GENERAL);clickText("ادامه");saveAs("Nexa_QA_General.nexabackup");waitApp(c);
        until(()->BackupSchedule.last(c,BackupHealth.GENERAL)>0,"general export");mark("general export via picker");
        clickDesc("ساخت پشتیبان تصاویر فاکتور خرید");setFields(MEDIA,MEDIA);clickText("انتخاب فایل");saveAs("Nexa_QA_Photos.nexamedia");waitApp(c);
        until(()->BackupSchedule.last(c,BackupHealth.PHOTOS)>0,"media export");mark("multi-MiB media export via picker");
        clickDesc("ساخت پشتیبان صندوق امن");setFields(VAULT);clickText("ادامه");saveAs("Nexa_QA_Vault.nexavault");waitApp(c);
        until(()->BackupSchedule.last(c,BackupHealth.VAULT)>0,"vault export");mark("vault export via picker");
        common(c);vault(c);assertEquals(c.getSharedPreferences("migration_test_only",0).getString("photo_digest",""),photo(c));
    }
    @Test public void destinationPickerImport()throws Exception{
        Context c=context(DEST,282);assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());assertTrue(NexaStore.shoppingReceipts(c).isEmpty());assertTrue(NexaStore.readVaultStrict(c).isEmpty());assertTrue(NexaStore.setPin(c,DST_PIN));assertTrue(NexaStore.setRecoveryCode(c,DST_RECOVERY));
        open(c,DST_PIN);clickDesc("بازیابی کامل اطلاعات عمومی");choose(testFile("generalFile"));waitApp(c);
        setFields(GENERAL);clickText("بررسی فایل");waitText("بررسی قبل از جایگزینی");assertTrue(PersonalFinanceStore.load(c).entries.isEmpty());clickText("تأیید جایگزینی");
        until(()->PersonalFinanceStore.load(c).entries.size()==1,"general restore");common(c);assertTrue(NexaStore.readVaultStrict(c).isEmpty());assertFalse(AttachmentStore.isOwnedPath(c,NexaStore.shoppingReceipts(c).get(0).localPath));mark("general import via picker and explicit review");
        // General import intentionally locks the session. Re-enter settings with normal synthetic PIN verification, not with restored credentials.
        open(c,DST_PIN);clickDesc("بازیابی تصاویر فاکتور خرید");setFields(MEDIA);clickText("انتخاب فایل");choose(testFile("mediaFile"));waitApp(c);
        until(()->AttachmentStore.isOwnedPath(c,NexaStore.shoppingReceipts(c).get(0).localPath),"media restore");
        String digest=photo(c);assertTrue(new File(NexaStore.shoppingReceipts(c).get(0).localPath).length()>2*1024*1024);
        assertEquals(InstrumentationRegistry.getArguments().getString("expectedPhotoDigest"),digest);mark("multi-MiB media restore verified");
        clickDesc("بازیابی صندوق امن");setFields(VAULT);clickText("ادامه");choose(testFile("vaultFile"));waitApp(c);waitText("تأیید انتقال صندوق امن");assertTrue(NexaStore.readVaultStrict(c).isEmpty());clickText("تأیید جایگزینی");
        until(()->NexaStore.readVaultStrict(c).size()==1,"vault restore");vault(c);common(c);assertEquals(digest,photo(c));assertTrue(NexaStore.verifyPin(c,DST_PIN));assertTrue(NexaStore.verifyRecoveryCode(c,DST_RECOVERY));assertTrue(c.getSharedPreferences("migration_test_only",0).edit().putString("photo_digest",digest).commit());mark("vault restore and destination identity verified");
    }
    @Test public void verifySourceStillPresent()throws Exception{Context c=context(SOURCE,280);common(c);String digest=photo(c);assertEquals(c.getSharedPreferences("migration_test_only",0).getString("photo_digest",""),digest);vault(c);assertTrue(NexaStore.verifyPin(c,SRC_PIN));assertTrue(NexaStore.verifyRecoveryCode(c,SRC_RECOVERY));report("SYNTHETIC_PHOTO_SHA256",digest);}
    @Test public void verifyDestinationAfterRestart()throws Exception{Context c=context(DEST,282);common(c);assertEquals(c.getSharedPreferences("migration_test_only",0).getString("photo_digest",""),photo(c));vault(c);assertTrue(NexaStore.verifyPin(c,DST_PIN));assertTrue(NexaStore.verifyRecoveryCode(c,DST_RECOVERY));}
    private android.app.Instrumentation inst(){return InstrumentationRegistry.getInstrumentation();}
    private android.app.UiAutomation ui(){return inst().getUiAutomation();}
    private interface Check{boolean value()throws Exception;}
    private void until(Check check,String stage)throws Exception{
        long end=android.os.SystemClock.elapsedRealtime()+90000;
        while(android.os.SystemClock.elapsedRealtime()<end){if(check.value())return;Thread.sleep(250);}
        fail("Timeout at "+stage);
    }
    private void report(String key,String value){Bundle b=new Bundle();b.putString(key,value);inst().sendStatus(2,b);}
    private void mark(String stage){report("PICKER_STAGE",stage);}
    // Dump only resource IDs, classes, bounds and control state of the disposable system picker.
    // Text values are excluded, including any editable field contents.
    private void pickerEvidence(String stage){
        android.view.accessibility.AccessibilityNodeInfo r=root();
        if(r==null||!str(r.getPackageName()).endsWith(".documentsui"))return;
        StringBuilder b=new StringBuilder(stage);
        for(android.view.accessibility.AccessibilityNodeInfo n:nodes(r)){
            if(!n.isVisibleToUser())continue;
            android.graphics.Rect rect=new android.graphics.Rect();n.getBoundsInScreen(rect);
            b.append("|").append(str(n.getViewIdResourceName())).append(":").append(str(n.getClassName())).append(":").append(rect.toShortString()).append(":click=").append(n.isClickable()).append(":enabled=").append(n.isEnabled());
            if(!n.isEditable())for(String label:new String[]{"Downloads","Save","Open","Show roots","Open navigation drawer"})if(label.equalsIgnoreCase(str(n.getText()))||label.equalsIgnoreCase(str(n.getContentDescription())))b.append(":label=").append(label);
        }
        report("PICKER_UI",b.toString());
    }
    private android.view.accessibility.AccessibilityNodeInfo root(){return ui().getRootInActiveWindow();}
    private String str(CharSequence s){return s==null?"":s.toString();}
    private java.util.ArrayList<android.view.accessibility.AccessibilityNodeInfo> nodes(android.view.accessibility.AccessibilityNodeInfo root){
        java.util.ArrayList<android.view.accessibility.AccessibilityNodeInfo> a=new java.util.ArrayList<>();
        if(root!=null){a.add(root);for(int i=0;i<root.getChildCount();i++)a.addAll(nodes(root.getChild(i)));}return a;
    }
    private android.view.accessibility.AccessibilityNodeInfo find(String value,boolean description){
        for(android.view.accessibility.AccessibilityNodeInfo n:nodes(root())){
            if(n.isVisibleToUser()&&value.equalsIgnoreCase(str(description?n.getContentDescription():n.getText())))return n;
        }return null;
    }
    private boolean activate(android.view.accessibility.AccessibilityNodeInfo n){
        while(n!=null){if(n.isClickable()&&n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))return true;n=n.getParent();}return false;
    }
    private boolean scroll(boolean forward){
        for(android.view.accessibility.AccessibilityNodeInfo n:nodes(root()))if(n.isVisibleToUser()&&n.isScrollable()&&n.performAction(forward?android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD))return true;
        return false;
    }
    private void clickDesc(String value)throws Exception{
        for(int i=0;i<20;i++){android.view.accessibility.AccessibilityNodeInfo n=find(value,true);if(n!=null&&activate(n)){Thread.sleep(350);return;}if(!scroll(true))break;Thread.sleep(350);}
        for(int i=0;i<20;i++){android.view.accessibility.AccessibilityNodeInfo n=find(value,true);if(n!=null&&activate(n)){Thread.sleep(350);return;}if(!scroll(false))break;Thread.sleep(350);}
        fail("Missing clickable backup control: "+value);
    }
    private void waitText(String value)throws Exception{until(()->find(value,false)!=null,"visible label "+value);}
    private void clickText(String value)throws Exception{waitText(value);assertTrue("Clickable label "+value,activate(find(value,false)));Thread.sleep(500);}
    private void setFields(String... values)throws Exception{
        until(()->fields().size()==values.length,"input field count "+values.length);
        java.util.List<android.view.accessibility.AccessibilityNodeInfo> f=fields();
        for(int i=0;i<values.length;i++){Bundle b=new Bundle();b.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,values[i]);assertTrue("Set field "+i,f.get(i).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,b));}
    }
    private java.util.List<android.view.accessibility.AccessibilityNodeInfo> fields(){
        java.util.ArrayList<android.view.accessibility.AccessibilityNodeInfo> list=new java.util.ArrayList<>();
        for(android.view.accessibility.AccessibilityNodeInfo n:nodes(root()))if(n.isVisibleToUser()&&n.isEditable()&&str(n.getClassName()).equals("android.widget.EditText"))list.add(n);return list;
    }
    private void open(Context c,String pin)throws Exception{
        assertTrue(NexaStore.verifyPin(c,pin));SecurityGate.unlock(c);
        android.content.Intent i=new android.content.Intent(c,SettingsActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK|android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
        i.putExtra(BackupSchedule.OPEN,true);
        inst().startActivitySync(i);waitApp(c);
        // onNewIntent may reuse an existing page; if the backup panel is not visible, open its visible row.
        if(find("بازیابی کامل اطلاعات عمومی",true)==null){android.view.accessibility.AccessibilityNodeInfo row=find("باز کردن 🗂 مرکز پشتیبان‌گیری و بازیابی",true);if(row!=null)assertTrue(activate(row));}
        Thread.sleep(500);
    }
    private void waitApp(Context c)throws Exception{until(()->{android.view.accessibility.AccessibilityNodeInfo observed=root();return observed!=null&&c.getPackageName().equals(str(observed.getPackageName()));},"Nexa in foreground");}
    private void picker()throws Exception{until(()->{android.view.accessibility.AccessibilityNodeInfo observed=root();return observed!=null&&str(observed.getPackageName()).endsWith(".documentsui");},"real Android DocumentsUI picker");}
    private boolean docNode(android.view.accessibility.AccessibilityNodeInfo n){
        return n!=null&&n.isVisibleToUser()&&n.isEnabled()&&str(n.getPackageName()).endsWith(".documentsui");
    }
    private boolean tapVisible(android.view.accessibility.AccessibilityNodeInfo n)throws Exception{
        if(!docNode(n))return false;
        android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);if(bounds.isEmpty())return false;
        long time=android.os.SystemClock.uptimeMillis();
        android.view.MotionEvent down=android.view.MotionEvent.obtain(time,time,android.view.MotionEvent.ACTION_DOWN,bounds.centerX(),bounds.centerY(),0);
        down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        try{
            if(!ui().injectInputEvent(down,true))return false;
            Thread.sleep(60);
            android.view.MotionEvent up=android.view.MotionEvent.obtain(time,android.os.SystemClock.uptimeMillis(),android.view.MotionEvent.ACTION_UP,bounds.centerX(),bounds.centerY(),0);
            up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
            try{return ui().injectInputEvent(up,true);}finally{up.recycle();}
        }finally{down.recycle();}
    }
    private android.view.accessibility.AccessibilityNodeInfo documentLabel(String label, boolean inRoots){
        android.view.accessibility.AccessibilityNodeInfo best=null;
        for(android.view.accessibility.AccessibilityNodeInfo n:nodes(root())){
            if(!docNode(n)||!(label.equalsIgnoreCase(str(n.getText()))||label.equalsIgnoreCase(str(n.getContentDescription()))))continue;
            if(inRoots){
                android.view.accessibility.AccessibilityNodeInfo parent=n;
                boolean inList=false;
                while(parent!=null){String id=str(parent.getViewIdResourceName());if(id.endsWith(":id/roots_list")||id.endsWith(":id/roots")||id.endsWith(":id/roots_fragment")||str(parent.getClassName()).endsWith("ListView")||str(parent.getClassName()).endsWith("RecyclerView")){inList=true;break;}parent=parent.getParent();}
                if(!inList)continue;
            }
            // Prefer a clickable row/button over a matching non-interactive title.
            if(n.isClickable())return n;
            if(best==null||(!hasClickableAncestor(best)&&hasClickableAncestor(n)))best=n;
        }return best;
    }
    private boolean hasClickableAncestor(android.view.accessibility.AccessibilityNodeInfo n){while(n!=null){if(n.isClickable())return true;n=n.getParent();}return false;}
    private boolean documentClick(String label,boolean inRoots)throws Exception{
        android.view.accessibility.AccessibilityNodeInfo n=documentLabel(label,inRoots);
        if(n==null)return false;
        if(activate(n))return true;
        return tapVisible(n);
    }
    private void downloads()throws Exception{
        picker();pickerEvidence("picker entry");
        // On some Android versions Downloads is already the active destination.
        // Match the system breadcrumb only when no roots row is visible.
        android.view.accessibility.AccessibilityNodeInfo menu=find("Show roots",true);
        if(menu==null)menu=find("Open navigation drawer",true);
        if(menu==null)menu=find("Show roots",false);
        if(menu!=null){assertTrue("open picker drawer",activate(menu)||tapVisible(menu));Thread.sleep(750);pickerEvidence("drawer opened");
            // Prefer the actual roots-list row, avoiding duplicate toolbar title text.
            if(documentLabel("Downloads",true)!=null){assertTrue("Downloads roots row",documentClick("Downloads",true));}
            else {
                // Older API may not expose roots-list ID. Choose exact label with a clickable ancestor, or tap its current bounds.
                assertTrue("Downloads visible label",documentClick("Downloads",false));
            }
        }else {assertNotNull("Downloads destination shown",documentLabel("Downloads",false));}
        Thread.sleep(700);pickerEvidence("Downloads selected");
    }
    private void saveAs(String filename)throws Exception{
        downloads();setFields(filename);Thread.sleep(300);pickerEvidence("filename entered");
        // API 26 renders the all-caps SAVE button; API 35 uses Save.
        until(()->documentLabel("Save",false)!=null,"visible enabled save action");
        assertTrue("system Save action",documentClick("Save",false));Thread.sleep(500);
    }
    private String testFile(String key){
        String name=InstrumentationRegistry.getArguments().getString(key);
        assertNotNull(name);assertTrue(name.matches("Nexa_QA_(General|Photos|Vault)[.][A-Za-z0-9.]+"));return name;
    }
    private boolean documentActive(){android.view.accessibility.AccessibilityNodeInfo r=root();return r!=null&&str(r.getPackageName()).endsWith(".documentsui");}
    private void choose(String filename)throws Exception{
        downloads();until(()->documentLabel(filename,false)!=null,"file visible in Downloads");
        android.view.accessibility.AccessibilityNodeInfo row=documentLabel(filename,false);assertNotNull(row);
        android.view.accessibility.AccessibilityNodeInfo tile=row;
        // API35 trace identified an enabled clickable item_root card enclosing the exact filename.
        while(tile.getParent()!=null){String here=str(tile.getViewIdResourceName());if(here.endsWith(":id/item_root"))break;android.view.accessibility.AccessibilityNodeInfo up=tile.getParent();String id=str(up.getViewIdResourceName());if(id.endsWith(":id/dir_list")||id.endsWith(":id/file_list"))break;tile=up;}
        android.graphics.Rect bounds=new android.graphics.Rect();tile.getBoundsInScreen(bounds);android.graphics.Rect label=new android.graphics.Rect();row.getBoundsInScreen(label);
        android.view.accessibility.AccessibilityNodeInfo observed=root();assertNotNull(observed);android.graphics.Rect screen=new android.graphics.Rect();observed.getBoundsInScreen(screen);
        String parentId=tile.getParent()==null?"":str(tile.getParent().getViewIdResourceName());
        assertTrue("exact matching tile in observed file list",bounds.contains(label)&&bounds.height()<screen.height()/2&&(str(tile.getViewIdResourceName()).endsWith(":id/item_root")||parentId.endsWith(":id/dir_list")||parentId.endsWith(":id/file_list")));
        // Invoke the exact file card's click, not a generic ancestor; otherwise real touchscreen tap.
        boolean clicked=tile.isClickable()&&tile.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
        if(!clicked)assertTrue("touch exact matching file tile",tapVisible(tile));
        Thread.sleep(1500);pickerEvidence("after exact file-card activation");
        if(documentActive()){
            android.view.accessibility.AccessibilityNodeInfo confirm=documentLabel("Open",false);
            if(confirm!=null){assertTrue("system Open selected file",tapVisible(confirm));Thread.sleep(1500);}
            else if(clicked){
                // If accessibility click returned true without transition, re-read exact filename and use a
                // real touch sourced as a touchscreen. No fabricated result, no other file or provider.
                row=documentLabel(filename,false);assertNotNull("same file remains visible",row);assertTrue(tapVisible(row));Thread.sleep(1500);pickerEvidence("after touchscreen file selection");
                confirm=documentLabel("Open",false);if(documentActive()&&confirm!=null){assertTrue(tapVisible(confirm));Thread.sleep(1000);}
            }
        }
        until(()->!documentActive(),"system picker closes after actual selection");
    }
}
