package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.content.ContentValues;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.platform.app.InstrumentationRegistry;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import org.json.JSONObject;
import org.junit.*;
import java.util.UUID;
import static org.junit.Assert.*;

/** Synthetic comparison only. No private backup content or real device data. */
public class BackupComparisonTest {
    private Context base,c;private String prefix;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="compare_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SecurityGate.unlock();
    }
    @After public void cleanup(){SecurityGate.lock();for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})base.deleteSharedPreferences(prefix+name);}
    private JSONObject input()throws Exception{
        JSONObject root=new JSONObject(),n=new JSONObject();
        root.put("schema",2);root.put("nexa",n);root.put("silent",new JSONObject());root.put("annual_occasions",new JSONObject());
        n.put("reminders","[{\"id\":\"a\",\"title\":\"تولد نمونه\"},{\"id\":\"b\",\"title\":\"نمونه ب\"},{\"id\":\"c\",\"title\":\"نمونه ج\"},{\"id\":\"dup\"},{\"id\":\"dup\"},{}]");
        n.put("ledger_entries","[{\"id\":\"l1\",\"amount\":10001}]");
        return root;
    }
    @Test public void exactIdentityCountsUnknownAndDuplicateAreNotGuessed()throws Exception{
        String a="[{\"id\":\"same\",\"x\":1},{\"id\":\"diff\",\"x\":2},{\"id\":\"missing\"},{\"id\":\"dup\"},{\"id\":\"dup\"},{}]";
        String b="[{\"x\":1,\"id\":\"same\"},{\"id\":\"diff\",\"x\":3},{\"id\":\"only\"},{\"id\":\"otherdup\"},{\"id\":\"otherdup\"}]";
        BackupComparison.RecordStats s=BackupComparison.compareRows(a,b);
        assertEquals(6,s.source);assertEquals(5,s.current);assertEquals(1,s.identical);assertEquals(1,s.review);assertEquals(1,s.missing);
        assertEquals(3,s.ambiguous);assertEquals(1,s.currentOnly);assertEquals(2,s.currentAmbiguous);
        assertEquals(s.source,s.identical+s.review+s.missing+s.ambiguous);
    }
    @Test public void plaintextComparisonDoesNotExposeContentOrChangeData()throws Exception{
        SharedPreferences p=c.getSharedPreferences("nexa_store",0),annual=c.getSharedPreferences("nexa_annual_occasions",0);
        String existing="[{\"id\":\"a\",\"title\":\"تولد نمونه\"},{\"id\":\"b\",\"title\":\"عنوان تغییر کرده\"},{\"id\":\"destination-only\"}]";
        p.edit().putString("reminders",existing).commit();annual.edit().putString("items","[{\"id\":\"annual-only\"}]").commit();
        BackupComparison.Result r=BackupComparison.compare(c,input().toString(),null,SecurityGate.token());
        assertTrue(r.detail.contains("فایل قدیمی بدون رمز"));assertTrue(r.detail.contains("یادآور مرتبط با تولد و مناسبت: فایل 1، فعلی 1"));
        assertTrue(r.detail.contains("مناسبت‌های سالانه — فایل 0، مقصد 1"));
        assertFalse(r.detail.contains("عنوان تغییر کرده"));assertFalse(r.detail.contains("تولد نمونه"));assertFalse(r.detail.contains("10001"));
        assertEquals(existing,p.getString("reminders",""));assertEquals("[{\"id\":\"annual-only\"}]",annual.getString("items",""));
    }
    @Test public void explicitRecoveryOnlyAddsMissingOrdinaryPausedRows()throws Exception{
        SharedPreferences p=c.getSharedPreferences("nexa_store",0);
        String existing="[{\"id\":\"existing\",\"title\":\"عنوان فعلی\",\"active\":true,\"when\":1800000000000}]";
        p.edit().putString("reminders",existing).commit();
        NexaStore.Reminder kept=new NexaStore.Reminder();kept.id="existing";kept.title="عنوان فایل";kept.whenMillis=1800000000000L;
        NexaStore.Reminder missing=new NexaStore.Reminder();missing.id="missing";missing.title="تولد نمونه بازیابی";missing.whenMillis=1810000000000L;missing.recurrence="none";
        NexaStore.Reminder linked=new NexaStore.Reminder();linked.id="linked";linked.title="نمونه وابسته";linked.sourceKey="service:synthetic";linked.whenMillis=1810000000000L;
        NexaStore.Reminder dup=new NexaStore.Reminder();dup.id="duplicate";dup.title="نمونه تکراری";dup.whenMillis=1810000000000L;
        org.json.JSONArray rows=new org.json.JSONArray();for(NexaStore.Reminder r:new NexaStore.Reminder[]{kept,missing,linked,dup,dup})rows.put(r.json());
        JSONObject root=new JSONObject();JSONObject n=new JSONObject();root.put("schema",2);root.put("silent",new JSONObject());root.put("nexa",n);n.put("reminders",rows.toString());
        BackupComparison.Result first=BackupComparison.compare(c,root.toString(),null,SecurityGate.token());
        assertEquals(1,first.reminders.count());assertEquals(existing,p.getString("reminders",""));
        String changed=existing.replace("عنوان فعلی","عنوان جدید");
        p.edit().putString("reminders",changed).commit();assertEquals(-1,first.reminders.apply(c));assertEquals(changed,p.getString("reminders",""));
        BackupComparison.Result fresh=BackupComparison.compare(c,root.toString(),null,SecurityGate.token());
        assertEquals(1,fresh.reminders.count());assertEquals(1,fresh.reminders.apply(c));assertEquals(-1,fresh.reminders.apply(c));
        org.json.JSONArray after=new org.json.JSONArray(p.getString("reminders",""));
        assertEquals(2,after.length());assertEquals(new org.json.JSONArray(changed).getJSONObject(0).toString(),after.getJSONObject(0).toString());
        assertEquals("missing",after.getJSONObject(1).getString("id"));assertFalse(after.getJSONObject(1).getBoolean("active"));
        assertEquals(1810000000000L,after.getJSONObject(1).getLong("when"));assertEquals("none",after.getJSONObject(1).getString("recurrence"));
        BackupComparison.Result again=BackupComparison.compare(c,root.toString(),null,SecurityGate.token());
        assertEquals(0,again.reminders.count());again.discard();
    }
    @Test public void recoveryCancelAndExpiredSessionAreReadOnly()throws Exception{
        NexaStore.Reminder missing=new NexaStore.Reminder();missing.id="cancel-missing";missing.title="نمونه لغو";missing.whenMillis=1800000000000L;
        org.json.JSONArray rows=new org.json.JSONArray();rows.put(missing.json());String raw=rows.toString();
        SharedPreferences p=c.getSharedPreferences("nexa_store",0);
        ReminderRecoveryPlan cancelled=ReminderRecoveryPlan.prepare(raw,null,SecurityGate.token(),true);
        assertEquals(1,cancelled.count());cancelled.discard();assertEquals(-1,cancelled.apply(c));assertFalse(p.contains("reminders"));
        ReminderRecoveryPlan expired=ReminderRecoveryPlan.prepare(raw,null,SecurityGate.token(),true);
        SecurityGate.lock();SecurityGate.unlock();assertEquals(-1,expired.apply(c));assertFalse(p.contains("reminders"));
    }
    @Test public void actualBackupCenterPickerAddsOnlyAfterSecondConfirmation()throws Exception{
        assertEquals("com.example.silenttimer.regression",base.getPackageName());
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences store=base.getSharedPreferences("nexa_store",0);
        String previous=store.getString("reminders",null),pin=store.getString("pin",null),secure=store.getString("pin_secure",null);
        Uri uri=null;Activity page=null;Instrumentation.ActivityMonitor monitor=null;
        String existing="[{\"id\":\"ui-existing\",\"title\":\"نمونه موجود\",\"active\":true,\"when\":1800000000000}]";
        try{
            store.edit().putString("reminders",existing).commit();assertTrue(NexaStore.setPin(base,"2468"));SecurityGate.unlock();
            NexaStore.Reminder missing=new NexaStore.Reminder();missing.id="ui-missing";missing.title="تولد نمونه آزمایشی";missing.whenMillis=1810000000000L;
            JSONObject root=new JSONObject(),n=new JSONObject();root.put("schema",2);root.put("nexa",n);root.put("silent",new JSONObject());
            org.json.JSONArray rows=new org.json.JSONArray();rows.put(missing.json());n.put("reminders",rows.toString());
            ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,"nexa-synthetic-"+UUID.randomUUID()+".json");values.put(MediaStore.Downloads.MIME_TYPE,"application/json");
            uri=base.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);assertNotNull(uri);
            try(java.io.OutputStream out=base.getContentResolver().openOutputStream(uri)){assertNotNull(out);out.write(root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            IntentFilter filter=new IntentFilter(Intent.ACTION_OPEN_DOCUMENT);filter.addCategory(Intent.CATEGORY_OPENABLE);filter.addDataType("*/*");
            monitor=inst.addMonitor(filter,new Instrumentation.ActivityResult(Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)),true);
            page=inst.startActivitySync(new Intent(base,SettingsActivity.class).putExtra(BackupSchedule.OPEN,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity activity=page;
            inst.runOnMainSync(()->{View button=find(activity.findViewById(android.R.id.content),"مقایسه پشتیبان عمومی با اطلاعات فعلی");assertNotNull(button);assertTrue(button.performClick());});
            clickDialog(inst,activity,AlertDialog.BUTTON_POSITIVE,"بررسی");
            clickDialog(inst,activity,AlertDialog.BUTTON_NEUTRAL,"افزودن یادآورهای غایب");
            assertEquals(existing,store.getString("reminders",""));
            clickDialog(inst,activity,AlertDialog.BUTTON_POSITIVE,"افزودن به حالت متوقف");
            inst.waitForIdleSync();
            org.json.JSONArray after=new org.json.JSONArray(store.getString("reminders",""));
            assertEquals(2,after.length());assertEquals(new org.json.JSONArray(existing).getJSONObject(0).toString(),after.getJSONObject(0).toString());
            assertEquals("ui-missing",after.getJSONObject(1).getString("id"));assertFalse(after.getJSONObject(1).getBoolean("active"));
        }finally{
            if(monitor!=null)inst.removeMonitor(monitor);
            final Activity done=page;if(done!=null)inst.runOnMainSync(done::finish);inst.waitForIdleSync();
            if(uri!=null)base.getContentResolver().delete(uri,null,null);
            SharedPreferences.Editor restore=store.edit();
            if(previous==null)restore.remove("reminders");else restore.putString("reminders",previous);
            if(pin==null)restore.remove("pin");else restore.putString("pin",pin);
            if(secure==null)restore.remove("pin_secure");else restore.putString("pin_secure",secure);
            assertTrue(restore.commit());
        }
    }
    private void clickDialog(Instrumentation inst,Activity a,int which,String expected)throws Exception{
        java.lang.reflect.Field field=SettingsActivity.class.getDeclaredField("transferDialog");field.setAccessible(true);
        long end=SystemClock.elapsedRealtime()+12000;
        while(SystemClock.elapsedRealtime()<end){
            boolean[] clicked={false};
            inst.runOnMainSync(()->{
                try{
                    AlertDialog d=(AlertDialog)field.get(a);
                    if(d!=null&&d.isShowing()&&d.getButton(which)!=null&&expected.contentEquals(d.getButton(which).getText())){
                        assertTrue(d.getButton(which).performClick());clicked[0]=true;
                    }
                }catch(IllegalAccessException e){throw new AssertionError(e);}
            });
            if(clicked[0]){inst.waitForIdleSync();return;}SystemClock.sleep(120);
        }
        fail("Did not see expected dialog button "+expected);
    }
    private View find(View v,String desc){
        if(v.getContentDescription()!=null&&desc.contentEquals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),desc);if(r!=null)return r;}}
        return null;
    }
    @Test public void encryptedComparisonRejectsWrongPasswordAndExpiredToken()throws Exception{
        String pass="synthetic-comparison-password";String sealed=PortableBackupUtil.seal(input().toString(),pass);
        assertTrue(BackupComparison.compare(c,sealed,pass,SecurityGate.token()).detail.contains("مقایسه فقط خواندنی"));
        try{BackupComparison.compare(c,sealed,"incorrect-synthetic-pass",SecurityGate.token());fail();}catch(Exception expected){}
        long old=SecurityGate.token();SecurityGate.lock();SecurityGate.unlock();
        try{BackupComparison.compare(c,sealed,pass,old);fail();}catch(IllegalStateException expected){}
        assertTrue(NexaStore.reminders(c).isEmpty());
    }
}
