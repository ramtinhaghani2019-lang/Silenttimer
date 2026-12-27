package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import static org.junit.Assert.*;

/** Synthetic historical claims only. Actual history archive is never read as a live dose. */
public class MedicineHistoryArchiveTest {
    private static final String MEDS="medicines",LOGS="medicine_dose_logs",KEY=MedicineHistoryArchive.KEY;
    private static final long H=3600000L;
    private Context base,c;private String prefix;
    private Instrumentation inst;private SharedPreferences store;
    private long first,last,prior;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",base.getPackageName());
        inst=InstrumentationRegistry.getInstrumentation();prefix="history_archive_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        store=c.getSharedPreferences("nexa_store",0);SecurityGate.unlock();
        first=System.currentTimeMillis()-122*H;last=first+120*H;prior=last-24*H;
    }
    @After public void cleanup(){
        SecurityGate.lock();for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})base.deleteSharedPreferences(prefix+name);
    }
    private JSONObject med(String id,String name)throws Exception{
        NexaStore.Medicine m=new NexaStore.Medicine();m.id=id;m.name=name;m.dose="fixture-dose";m.doctor="fixture-clinician";
        m.prescriptionDate=first-H;m.firstDoseMillis=first;m.nextDoseMillis=last+8*H;m.endMillis=0;
        m.intervalHours=8;m.repeatMinutes=5;m.active=true;m.intervalFromActual=true;return m.json();
    }
    private JSONObject log(String id,String parent,long scheduled,long taken,String status)throws Exception{
        NexaStore.MedicineDoseLog l=new NexaStore.MedicineDoseLog();l.id=id;l.medicineId=parent;l.scheduledAt=scheduled;l.takenAt=taken;l.status=status;return l.json();
    }
    private JSONObject historical(String id,String parent,long at,String status)throws Exception{
        return new JSONObject().put("id",id).put("medicineId",parent).put("name","synthetic archive name").put("dose","synthetic dose")
            .put("firstDose",first).put("scheduledAt",at).put("takenAt","skipped".equals(status)?0:at).put("status",status);
    }
    private String rows(JSONObject... a){JSONArray r=new JSONArray();for(JSONObject o:a)r.put(o);return r.toString();}
    private JSONObject old()throws Exception{return log("old","a",last,last,"taken_on_time");}
    private JSONObject fresh()throws Exception{return log("fresh","a",prior,prior,"taken_on_time");}
    private void seed(String meds,String logs,String archive){
        assertTrue(store.edit().putString(MEDS,meds).putString(LOGS,logs).putString(KEY,archive).putString("reminders","[]")
            .putString("history","[]").putString("doctors","[]").putString("local_sentinel","synthetic").commit());
    }
    private MedicineHistoryArchive.Plan review(String meds,String logs)throws Exception{
        return MedicineHistoryArchive.prepare(meds,logs,store.getString(MEDS,null),store.getString(LOGS,null),store.getString(KEY,null),SecurityGate.token(),true);
    }
    private int apply(MedicineHistoryArchive.Plan p){
        int[] result={Integer.MIN_VALUE};inst.runOnMainSync(()->result[0]=p.apply(c));return result[0];
    }
    private Map<String,Object> snapshot(){return new LinkedHashMap<>(store.getAll());}
    private void assertRejected(String m,String l)throws Exception{
        Map<String,Object> before=snapshot();MedicineHistoryArchive.Plan p=review(m,l);assertEquals(0,p.count());assertEquals(-1,apply(p));assertEquals(before,snapshot());
    }
    @Test public void archiveOnlyEvenWhenNewerThanLiveBaseOrSkipped()throws Exception{
        String m=rows(med("a","synthetic-a")),logs=rows(old()),archive=rows(historical("prior","a",prior-8*H,"skipped"));seed(m,logs,archive);
        // This would move the live reconciliation base if incorrectly added to medicine_dose_logs.
        JSONObject later=log("later","a",last+H,last+H,"taken_now"),earlier=fresh();
        Map<String,Object> before=snapshot();MedicineHistoryArchive.Plan p=review(m,rows(old(),later,earlier));
        assertEquals(2,p.count());assertEquals(before,snapshot());
        assertEquals(2,apply(p));assertEquals(-1,apply(p));
        String raw=store.getString(KEY,"");JSONArray a=new JSONArray(raw);assertEquals(3,a.length());
        assertEquals(new JSONArray(archive).getJSONObject(0).toString(),a.getJSONObject(0).toString());
        assertEquals("later",a.getJSONObject(1).getString("id"));assertEquals("fresh",a.getJSONObject(2).getString("id"));
        before.put(KEY,raw);assertEquals(before,snapshot());assertEquals(logs,store.getString(LOGS,""));
        assertEquals(1,NexaStore.medicineDoseLogs(c).size());assertEquals(last,NexaStore.medicineDoseLogs(c).get(0).takenAt);
        assertEquals(last+8*H,NexaStore.medicine(c,"a").nextDoseMillis);
        assertEquals(3,MedicineHistoryArchive.labels(c).size());assertTrue(MedicineHistoryArchive.labels(c).get(0).contains("سابقهٔ تاریخی واردشده"));
        assertRejected(m,rows(old(),later,earlier));
    }
    @Test public void missingChangedDuplicateUnknownFutureAndConflictingEventsRefused()throws Exception{
        JSONObject a=med("a","synthetic-a");String m=rows(a),l=rows(old()),arch=rows(historical("archive","a",prior-8*H,"skipped"));
        seed(m,l,arch);String f=rows(fresh());
        assertRejected("[]",f);assertRejected(rows(med("a","changed")),f);assertRejected(rows(new JSONObject(a.toString()).put("dose","changed")),f);
        assertRejected(rows(a,med("b","synthetic-a")),f);
        assertRejected(m,rows(log("fresh","a",last+90000,last+90000,"taken_on_time")));
        assertRejected(m,rows(log("archive","a",prior,prior,"taken_on_time")));
        assertRejected(m,rows(log("near-archive","a",prior-8*H+90000,0,"skipped")));
        assertRejected(m,rows(fresh(),log("fresh","a",prior-8*H,prior-8*H,"taken_on_time")));
        assertRejected(m,rows(log("invalid","a",prior,prior,"unknown")));
        assertRejected(m,rows(log("invalid","a",prior,prior,"skipped")));
        assertRejected(m,rows(new JSONObject(fresh().toString()).put("scheduledAt",""+prior)));
        assertRejected(m,rows(log("future","a",System.currentTimeMillis()+H,System.currentTimeMillis()+H,"taken_on_time")));
        assertRejected(rows(new JSONObject(a.toString()).put("firstDose",first-8*H)),f);
    }
    @Test public void staleInputsCancellationAndSessionNeverWrite()throws Exception{
        String m=rows(med("a","synthetic-a")),l=rows(old()),f=rows(fresh());seed(m,l,"[]");
        MedicineHistoryArchive.Plan p=review(m,f);assertEquals(1,p.count());
        store.edit().putString(KEY,rows(historical("other","a",prior-8*H,"skipped"))).commit();Map<String,Object> before=snapshot();
        assertEquals(-1,apply(p));assertEquals(before,snapshot());
        seed(m,l,"[]");p=review(m,f);store.edit().putString(LOGS,rows(old(),log("other","a",prior-8*H,0,"skipped"))).commit();before=snapshot();assertEquals(-1,apply(p));assertEquals(before,snapshot());
        seed(m,l,"[]");p=review(m,f);store.edit().putString(MEDS,rows(new JSONObject(med("a","synthetic-a").toString()).put("doctor","changed"))).commit();before=snapshot();assertEquals(-1,apply(p));assertEquals(before,snapshot());
        seed(m,l,"[]");p=review(m,f);p.discard();assertEquals(-1,apply(p));
        p=review(m,f);SecurityGate.lock();SecurityGate.unlock();before=snapshot();assertEquals(-1,apply(p));assertEquals(before,snapshot());
        p=review(m,f);assertEquals(-1,p.apply(c));assertEquals(before,snapshot());
    }
    @Test public void capacityAllOrNoneAndNoPruning()throws Exception{
        String m=rows(med("a","synthetic-a")),l=rows(old());JSONArray archive=new JSONArray();
        for(int i=0;i<MedicineHistoryArchive.CAPACITY-1;i++){
            // Distinct fixture parents, so each event is independently identifiable.
            archive.put(historical("archive-"+i,"parent-"+i,prior,"taken_on_time"));
        }
        String before=archive.toString();seed(m,l,before);
        MedicineHistoryArchive.Plan too=review(m,rows(fresh(),log("second","a",prior-8*H,0,"skipped")));
        assertTrue(too.capacityBlocked);assertEquals(2,too.eligible);assertEquals(0,too.count());assertEquals(-1,apply(too));assertEquals(before,store.getString(KEY,""));
        MedicineHistoryArchive.Plan fit=review(m,rows(fresh()));assertEquals(1,apply(fit));
        JSONArray result=new JSONArray(store.getString(KEY,""));assertEquals(MedicineHistoryArchive.CAPACITY,result.length());
        for(int i=0;i<archive.length();i++)assertEquals(archive.getJSONObject(i).toString(),result.getJSONObject(i).toString());
        assertEquals("fresh",result.getJSONObject(archive.length()).getString("id"));assertEquals(l,store.getString(LOGS,""));
    }
    @Test public void backupPortableMergeOldOrEmptyPreservesAndConflictRejects()throws Exception{
        String m=rows(med("a","synthetic-a")),l=rows(old()),arch=rows(historical("old-archive","a",prior-8*H,"skipped"));seed(m,l,arch);
        JSONObject exported=new JSONObject(NexaStore.exportJson(c)),n=exported.getJSONObject("nexa");assertEquals(arch,n.getString(KEY));
        n.remove(KEY);assertTrue(NexaStore.importJson(c,exported.toString()));assertEquals(arch,store.getString(KEY,""));
        n.put(KEY,"[]");assertTrue(NexaStore.importJson(c,exported.toString()));assertEquals(arch,store.getString(KEY,""));
        JSONObject added=historical("new-archive","a",prior,"taken_on_time");n.put(KEY,rows(added));
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,exported.toString(),null,SecurityGate.token());
        assertTrue(plan.summary.contains("فقط ادغام بدون حذف یا جایگزینی"));assertEquals(arch,store.getString(KEY,""));
        assertTrue(plan.apply(c));String merged=store.getString(KEY,"");assertEquals(2,new JSONArray(merged).length());
        assertEquals(new JSONArray(arch).getJSONObject(0).toString(),new JSONArray(merged).getJSONObject(0).toString());
        assertEquals(l,store.getString(LOGS,""));assertEquals(m,store.getString(MEDS,""));
        assertTrue(NexaStore.importJson(c,exported.toString()));assertEquals(merged,store.getString(KEY,""));
        n.put(KEY,rows(new JSONObject(added.toString()).put("dose","changed")));Map<String,Object> before=snapshot();
        assertFalse(NexaStore.importJson(c,exported.toString()));assertEquals(before,snapshot());
        n.put(KEY,rows(historical("other-id","a",prior+90000,"taken_on_time")));assertFalse(NexaStore.importJson(c,exported.toString()));assertEquals(before,snapshot());
    }
    @Test public void aggregateComparisonHidesClaimsAndIdentifiers()throws Exception{
        String m=rows(med("a","synthetic-a")),l=rows(old());seed(m,l,"[]");Map<String,Object> before=snapshot();
        BackupComparison.Result compared=BackupComparison.compare(c,backup(m,rows(old(),fresh())).toString(),null,SecurityGate.token());
        assertEquals(1,compared.medicineArchive.count());assertTrue(compared.detail.contains("قابل افزودن به آرشیو (نه سابقهٔ فعال)"));
        assertFalse(compared.detail.contains("synthetic-a"));assertFalse(compared.detail.contains("fixture-dose"));assertFalse(compared.detail.contains(String.valueOf(prior)));
        assertEquals(before,snapshot());compared.discard();assertEquals(-1,apply(compared.medicineArchive));assertEquals(before,snapshot());
    }
    private JSONObject backup(String m,String l)throws Exception{
        JSONObject root=new JSONObject(),n=new JSONObject();root.put("schema",2);root.put("nexa",n);root.put("silent",new JSONObject());n.put(MEDS,m);n.put(LOGS,l);return root;
    }
    private PendingIntent alarm(String id){return PendingIntent.getBroadcast(base,("med"+id).hashCode(),new Intent(base,MedicineAlarmReceiver.class),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);}
    /** Actual file picker -> cancel -> confirm -> active history screen and separate archive dialog.
     * A later archived event must not change active next dose or create an alarm. */
    @Test public void actualPickerAndHistoryViewRemainSeparateFromActiveSchedule()throws Exception{
        SharedPreferences ui=base.getSharedPreferences("nexa_store",0);
        String[] keys={MEDS,LOGS,KEY,"reminders","history","doctors","pin","pin_secure"};
        String[] originals=new String[keys.length];for(int i=0;i<keys.length;i++)originals[i]=ui.getString(keys[i],null);
        String id="archive-ui-"+UUID.randomUUID();JSONObject med=med(id,"synthetic-private-name"),
            old=log("ui-old",id,last,last,"taken_on_time"),later=log("ui-later",id,last+H,last+H,"taken_now");
        String m=rows(med),l=rows(old);
        Uri uri=null;Instrumentation.ActivityMonitor monitor=null;Activity settings=null,history=null;
        try{
            assertNull(alarm(id));assertTrue(ui.edit().putString(MEDS,m).putString(LOGS,l).putString(KEY,"[]").putString("reminders","[]").putString("history","[]").putString("doctors","[]").commit());
            assertTrue(NexaStore.setPin(base,"2468"));SecurityGate.unlock();
            // The identical synthetic file and actual destination must produce exactly one eligible row.
            // If eligibility ever regresses, fail here rather than misdiagnose a missing UI control.
            BackupComparison.Result eligible=BackupComparison.compare(base,backup(m,rows(old,later)).toString(),null,SecurityGate.token());
            try{assertEquals("Fixture must have exactly one historical candidate",1,eligible.medicineArchive.count());}
            finally{eligible.discard();}
            assertEquals("[]",ui.getString(KEY,""));
            ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,"nexa-archive-synthetic-"+UUID.randomUUID()+".json");
            values.put(MediaStore.Downloads.MIME_TYPE,"application/json");uri=base.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);assertNotNull(uri);
            try(java.io.OutputStream out=base.getContentResolver().openOutputStream(uri)){assertNotNull(out);out.write(backup(m,rows(old,later)).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            IntentFilter filter=new IntentFilter(Intent.ACTION_OPEN_DOCUMENT);filter.addCategory(Intent.CATEGORY_OPENABLE);filter.addDataType("*/*");
            monitor=inst.addMonitor(filter,new Instrumentation.ActivityResult(Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)),true);
            settings=inst.startActivitySync(new Intent(base,SettingsActivity.class).putExtra(BackupSchedule.OPEN,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity settingsPage=settings;
            Runnable selectFile=()->{View button=find(settingsPage.findViewById(android.R.id.content),"مقایسه پشتیبان عمومی با اطلاعات فعلی");assertNotNull(button);assertTrue(button.performClick());};
            inst.runOnMainSync(selectFile);clickDialog(settings,AlertDialog.BUTTON_POSITIVE,"بررسی");
            clickDialog(settings,0,"افزودن به آرشیو تاریخی دارو");assertEquals("[]",ui.getString(KEY,""));
            clickDialog(settings,AlertDialog.BUTTON_NEGATIVE,"انصراف");assertEquals("[]",ui.getString(KEY,""));assertNull(alarm(id));
            inst.runOnMainSync(selectFile);clickDialog(settings,AlertDialog.BUTTON_POSITIVE,"بررسی");
            clickDialog(settings,0,"افزودن به آرشیو تاریخی دارو");assertEquals("[]",ui.getString(KEY,""));
            clickDialog(settings,AlertDialog.BUTTON_POSITIVE,"افزودن فقط به آرشیو");
            String archived=ui.getString(KEY,"");assertEquals(1,new JSONArray(archived).length());assertEquals("ui-later",new JSONArray(archived).getJSONObject(0).getString("id"));
            assertEquals(m,ui.getString(MEDS,""));assertEquals(l,ui.getString(LOGS,""));assertEquals("[]",ui.getString("history",""));assertEquals("[]",ui.getString("doctors",""));assertNull(alarm(id));
            final Activity s=settings;inst.runOnMainSync(s::finish);inst.waitForIdleSync();settings=null;
            history=inst.startActivitySync(new Intent(base,MedicineActivity.class).putExtra(MedicineActivity.EXTRA_FOCUS_MEDICINE_ID,id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity h=history;
            inst.runOnMainSync(()->{
                View root=h.findViewById(android.R.id.content);View active=root.findViewWithTag("nexa_medicine_row_"+id);assertNotNull(active);assertTrue(active.isSelected());
                View button=find(root,"مشاهده آرشیو تاریخی واردشده دارو");assertNotNull(button);assertTrue(button.performClick());
            });
            inst.waitForIdleSync();
            // Verify the live archive dialog's distinct heading and actual rendered row.
            long deadline=SystemClock.elapsedRealtime()+8000;boolean visible=false;
            while(SystemClock.elapsedRealtime()<deadline){
                android.view.accessibility.AccessibilityNodeInfo node=inst.getUiAutomation().getRootInActiveWindow();
                if(visibleText(node,"سابقهٔ تاریخی، نه برنامهٔ مصرف")&&visibleText(node,"زمان مصرف ثبت‌شده در فایل")){visible=true;break;}
                SystemClock.sleep(120);
            }
            assertTrue("Actual historical archive dialog and row are visible",visible);
            assertEquals(1,MedicineHistoryArchive.labels(base).size());assertTrue(MedicineHistoryArchive.labels(base).get(0).contains("زمان مصرف ثبت‌شده در فایل"));
            assertEquals(m,ui.getString(MEDS,""));assertEquals(l,ui.getString(LOGS,""));assertEquals(archived,ui.getString(KEY,""));
            assertEquals(last+8*H,NexaStore.medicine(base,id).nextDoseMillis);assertEquals(1,NexaStore.medicineDoseLogs(base).size());assertNull(alarm(id));
        }finally{
            if(monitor!=null)inst.removeMonitor(monitor);final Activity s=settings,h=history;
            inst.runOnMainSync(()->{if(h!=null)h.finish();if(s!=null)s.finish();});inst.waitForIdleSync();
            if(alarm(id)!=null)MedicineScheduler.cancel(base,id);
            if(uri!=null)base.getContentResolver().delete(uri,null,null);
            SharedPreferences.Editor restore=ui.edit();for(int i=0;i<keys.length;i++){if(originals[i]==null)restore.remove(keys[i]);else restore.putString(keys[i],originals[i]);}assertTrue(restore.commit());
        }
    }
    private void clickDialog(Activity page,int which,String expected)throws Exception{
        java.lang.reflect.Field field=SettingsActivity.class.getDeclaredField("transferDialog");field.setAccessible(true);
        long end=SystemClock.elapsedRealtime()+12000;
        while(SystemClock.elapsedRealtime()<end){
            boolean[] clicked={false};
            inst.runOnMainSync(()->{try{
                AlertDialog d=(AlertDialog)field.get(page);if(d!=null&&d.isShowing()){
                    View v=which==0?find(d.getWindow().getDecorView(),expected):d.getButton(which);
                    android.graphics.Rect visible=new android.graphics.Rect();
                    if(v!=null&&v.isShown()&&v.isEnabled()&&v.getGlobalVisibleRect(visible)&&visible.height()>0
                        &&(which!=0||visible.height()>=UiKit.dp(base,48))&&(which==0||expected.contentEquals(((TextView)v).getText()))){
                        if(which==0){
                            View decor=d.getWindow().getDecorView();
                            android.widget.ScrollView scroll=decor.findViewWithTag("nexa_backup_compare_scroll");
                            TextView report=decor.findViewWithTag("nexa_backup_compare_text");
                            assertNotNull("Full comparison is in the actual dialog",report);
                            assertNotNull("Comparison has its own scroll region",scroll);
                            assertTrue(report.getText().toString().contains("1 قابل افزودن به آرشیو (نه سابقهٔ فعال)"));
                            assertTrue(report.getText().toString().contains("هیچ داده یا زمان‌بندی تغییر نکرد."));
                            assertTrue(scroll.canScrollVertically(1));
                            scroll.scrollTo(0,report.getHeight());
                            assertTrue(scroll.canScrollVertically(-1));
                            assertTrue("Archive action remains fully visible after reading the report",
                                v.getGlobalVisibleRect(visible)&&visible.height()>=UiKit.dp(base,48));
                        }
                        assertTrue(v.performClick());clicked[0]=true;
                    }
                }
            }catch(IllegalAccessException e){throw new AssertionError(e);}});
            if(clicked[0]){inst.waitForIdleSync();return;}SystemClock.sleep(120);
        }
        fail("Missing confirmation control: "+expected);
    }
    private boolean visibleText(android.view.accessibility.AccessibilityNodeInfo node,String value){
        if(node==null)return false;CharSequence t=node.getText();
        if(t!=null&&node.isVisibleToUser()&&t.toString().contains(value))return true;
        for(int i=0;i<node.getChildCount();i++)if(visibleText(node.getChild(i),value))return true;
        return false;
    }
    private View find(View v,String value){
        if(v==null)return null;CharSequence d=v.getContentDescription();if(d!=null&&value.contentEquals(d))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),value);if(r!=null)return r;}}
        return null;
    }
}
