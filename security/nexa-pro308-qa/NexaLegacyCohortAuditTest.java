package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static org.junit.Assert.*;

/** Synthetic legacy shape only; no user's file, no screenshot/draw, no permission or scheduling.
 * App's real comparison/confirmation/annual destination UI. The test supplies an owned URI
 * as the document picker result, so OS picker chrome, external file access and enrollment are not tested. */
public class NexaLegacyCohortAuditTest {
    private static final String PKG="com.example.silenttimer.regression";
    private Context base;private Instrumentation inst;private SharedPreferences store,annual;
    private final JSONObject evidence=new JSONObject();
    private List<Map<String,?>> snapshot(){
        List<Map<String,?>> out=new ArrayList<>();
        for(int i=0;i<5;i++)out.add(new HashMap<>(NexaStore.portableStore(base,i).getAll()));
        return out;
    }
    private void exact(List<Map<String,?>> expected){
        List<Map<String,?>> actual=snapshot();assertEquals(expected.size(),actual.size());
        for(int i=0;i<expected.size();i++){
            Set<String> keys=new HashSet<>(expected.get(i).keySet());keys.addAll(actual.get(i).keySet());List<String> changed=new ArrayList<>();
            for(String k:keys)if(expected.get(i).containsKey(k)!=actual.get(i).containsKey(k)||!java.util.Objects.equals(expected.get(i).get(k),actual.get(i).get(k)))changed.add(k);
            assertTrue("Unexpected keys changed in isolated domain "+i+": "+changed,changed.isEmpty());
        }
        assertEquals(0,NexaStore.marketRefreshMode(base));assertEquals(0L,NexaStore.marketLastAttempt(base));assertFalse(AppPrefs.isMonitoringEnabled(base));
    }
    private NexaStore.Reminder row(int i){
        NexaStore.Reminder r=new NexaStore.Reminder();r.id=i>=29?"cohort-duplicate":"cohort-"+i;
        r.category=i<12?"تولد":"قرار";r.title=i<12?"تولد ساختگی "+i:i<15?"سالگرد ساختگی "+i:"یادآور ساختگی "+i;
        r.whenMillis=1800000000000L+i*86400000L;r.active=i!=0&&i!=1&&i!=12&&i!=15;r.done=false;r.recurrence="none";r.offsetsMinutes="0";
        if(i==27)r.whenMillis=0;if(i==28)r.sourceKey="service:synthetic-cohort";return r;
    }
    private static JSONArray rows(List<JSONObject> source){JSONArray a=new JSONArray();for(JSONObject x:source)a.put(x);return a;}
    private byte[] read(Uri uri)throws Exception{
        try(InputStream in=base.getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            assertNotNull(in);byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toByteArray();
        }
    }
    private void noAlarms(List<NexaStore.Reminder> all){
        for(NexaStore.Reminder r:all)for(String rule:AlertRules.split(r.offsetsMinutes)){
            Intent i=new Intent(base,ReminderAlarmReceiver.class);
            String scoped=ReminderScheduler.occurrenceToken(r.id,rule,r.whenMillis);
            assertNull(PendingIntent.getBroadcast(base,scoped.hashCode(),i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE));
            assertNull(PendingIntent.getBroadcast(base,(r.id+":"+rule).hashCode(),i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE));
        }
    }
    private void awaitFocus(Activity a){
        long end=SystemClock.elapsedRealtime()+9000;
        while(SystemClock.elapsedRealtime()<end){boolean[] ok={false};inst.runOnMainSync(()->ok[0]=!a.isFinishing()&&a.hasWindowFocus()&&a.findViewById(android.R.id.content).getWidth()>0);if(ok[0]){inst.waitForIdleSync();return;}SystemClock.sleep(80);}
        fail("Actual activity never resumed: "+a.getClass().getSimpleName());
    }
    private void finish(Activity a){if(a!=null){inst.runOnMainSync(()->{if(!a.isFinishing())a.finish();});inst.waitForIdleSync();}}
    private static View find(View v,String desc){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;
        if(desc.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View q=find(g.getChildAt(i),desc);if(q!=null)return q;}}
        return null;
    }
    private void revealClick(View v){
        assertNotNull(v);inst.runOnMainSync(()->v.requestRectangleOnScreen(new android.graphics.Rect(0,0,v.getWidth(),v.getHeight()),true));inst.waitForIdleSync();
        inst.runOnMainSync(()->{android.graphics.Rect r=new android.graphics.Rect();assertTrue(v.isShown()&&v.isEnabled()&&v.isClickable()&&v.getGlobalVisibleRect(r)&&r.width()>0&&r.height()>0);assertTrue(v.performClick());});inst.waitForIdleSync();
    }
    private AlertDialog waitDialog(Activity a,int which,String expected)throws Exception{
        java.lang.reflect.Field field=SettingsActivity.class.getDeclaredField("transferDialog");field.setAccessible(true);
        long end=SystemClock.elapsedRealtime()+12000;
        while(SystemClock.elapsedRealtime()<end){AlertDialog[] result={null};inst.runOnMainSync(()->{try{
            AlertDialog d=(AlertDialog)field.get(a);if(d!=null&&d.isShowing()&&d.getButton(which)!=null&&expected.contentEquals(d.getButton(which).getText())&&d.getButton(which).isEnabled())result[0]=d;
        }catch(IllegalAccessException e){throw new AssertionError(e);}});if(result[0]!=null)return result[0];SystemClock.sleep(80);}
        fail("Expected actual backup dialog action absent: "+expected);return null;
    }
    private void clickDialog(AlertDialog d,int which,String expected){
        inst.runOnMainSync(()->{assertTrue(d.isShowing());View v=d.getButton(which);assertTrue(v instanceof TextView);assertEquals(expected,((TextView)v).getText().toString());
            android.graphics.Rect r=new android.graphics.Rect();assertTrue(v.isShown()&&v.isEnabled()&&v.isClickable()&&v.getGlobalVisibleRect(r)&&r.width()>0&&r.height()>0);assertTrue(v.performClick());});inst.waitForIdleSync();
    }
    private String message(AlertDialog d){
        String[] result={null};inst.runOnMainSync(()->{TextView tv=d.findViewById(android.R.id.message);assertNotNull(tv);result[0]=tv.getText().toString();});return result[0];
    }
    private void inspect(Activity settings)throws Exception{
        View[] v={null};inst.runOnMainSync(()->v[0]=find(settings.findViewById(android.R.id.content),"مقایسه پشتیبان عمومی با اطلاعات فعلی"));revealClick(v[0]);
        AlertDialog prompt=waitDialog(settings,AlertDialog.BUTTON_POSITIVE,"بررسی");clickDialog(prompt,AlertDialog.BUTTON_POSITIVE,"بررسی");
    }
    private AlertDialog preview(Activity settings)throws Exception{
        AlertDialog d=waitDialog(settings,AlertDialog.BUTTON_NEUTRAL,"افزودن یادآورهای غایب");String text=message(d);
        assertTrue(text.contains("یادآور مرتبط با تولد و مناسبت: فایل 15، فعلی 3"));
        assertTrue(text.contains("غایب در مقصد 25، یکسان 3، نیازمند بررسی 1، فقط مقصد 1، مبهم فایل 2، مبهم مقصد 0"));
        assertTrue(text.contains("یادآور عادی غایب و قابل افزودن به حالت متوقف: 23"));
        assertFalse(text.contains("تولد ساختگی"));assertFalse(text.contains("سالگرد ساختگی"));assertFalse(text.contains("cohort-"));
        return d;
    }
    private AlertDialog confirmation(Activity settings)throws Exception{
        AlertDialog d=waitDialog(settings,AlertDialog.BUTTON_POSITIVE,"افزودن به حالت متوقف");
        assertTrue(message(d).contains("فقط 23 یادآور عادی غایب به حالت متوقف اضافه می‌شوند"));return d;
    }
    private static void collectTags(View v,Set<String> ids){
        if(v==null||v.getVisibility()!=View.VISIBLE)return;Object tag=v.getTag();
        if(tag instanceof String&&((String)tag).startsWith("nexa_legacy_occasion_")&&!tag.equals("nexa_legacy_occasion_toggle"))
            assertTrue("Unique actual legacy row tag",ids.add(((String)tag).substring("nexa_legacy_occasion_".length())));
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collectTags(g.getChildAt(i),ids);}
    }
    @Test public void actualCrossScreenLegacyCohort()throws Exception{
        base=ApplicationProvider.getApplicationContext();inst=InstrumentationRegistry.getInstrumentation();assertEquals(PKG,base.getPackageName());
        assertFalse(NexaStore.accountConfigured(base));assertFalse(NexaStore.pinConfigured(base));assertFalse(NexaStore.lockEnabled(base));assertTrue(NexaStore.reminders(base).isEmpty());assertTrue(OccasionStore.all(base).isEmpty());
        store=NexaStore.portableStore(base,0);annual=NexaStore.portableStore(base,2);
        NexaStore.setMarketRefreshMode(base,0);MarketRefreshScheduler.sync(base);assertEquals(0L,NexaStore.marketLastAttempt(base));AppPrefs.setMonitoringEnabled(base,false);
        assertTrue(AppPrefs.prefs(base).edit().putLong("alarm_ring_duration_ms",120_000L).putBoolean("low_battery_alarm_enabled",false).putBoolean("charge_alarm_enabled",false).putBoolean("theft_guard_enabled",false).commit());
        assertTrue(NexaStore.setPin(base,"2468"));SecurityGate.unlock(base);assertTrue(SecurityGate.isUnlocked());final long token=SecurityGate.token();
        List<NexaStore.Reminder> synthetic=new ArrayList<>();List<JSONObject> incoming=new ArrayList<>();for(int i=0;i<31;i++){NexaStore.Reminder r=row(i);synthetic.add(r);incoming.add(r.json());}
        JSONArray source=rows(incoming);assertEquals(31,source.length());assertEquals(15,LegacyOccasionView.count(source.toString()));
        List<JSONObject> current=new ArrayList<>();for(int i:new int[]{0,1,12,15}){JSONObject x=new JSONObject(incoming.get(i).toString());if(i==1)x.put("title","تولد ساختگی تغییر یافته در مقصد");current.add(x);}
        NexaStore.Reminder local=row(16);local.id="cohort-destination-only";local.title="نمونه مستقل مقصد";local.active=false;synthetic.add(local);current.add(local.json());
        String currentRaw=rows(current).toString();assertTrue(store.edit().putString("reminders",currentRaw).commit());assertTrue(annual.edit().putString("items","[]").commit());
        noAlarms(synthetic);List<Map<String,?>> before=snapshot();
        BackupComparison.RecordStats stats=BackupComparison.compareRows(source.toString(),currentRaw);
        assertEquals(31,stats.source);assertEquals(5,stats.current);assertEquals(25,stats.missing);assertEquals(3,stats.identical);assertEquals(1,stats.review);assertEquals(2,stats.ambiguous);assertEquals(1,stats.currentOnly);
        JSONObject root=new JSONObject().put("schema",2).put("nexa",new JSONObject().put("reminders",source.toString())).put("silent",new JSONObject()).put("annual_occasions",new JSONObject().put("items","[]"));
        byte[] raw=root.toString().getBytes(StandardCharsets.UTF_8);Uri uri=null;Instrumentation.ActivityMonitor monitor=null;Activity settings=null,page=null,editor=null;
        try{
            ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,"nexa-cohort-synthetic-"+UUID.randomUUID()+".json");values.put(MediaStore.Downloads.MIME_TYPE,"application/json");
            uri=base.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);assertNotNull(uri);
            try(java.io.OutputStream out=base.getContentResolver().openOutputStream(uri)){assertNotNull(out);out.write(raw);}
            IntentFilter filter=new IntentFilter(Intent.ACTION_OPEN_DOCUMENT);filter.addCategory(Intent.CATEGORY_OPENABLE);filter.addDataType("*/*");
            monitor=inst.addMonitor(filter,new Instrumentation.ActivityResult(Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)),true);
            settings=inst.startActivitySync(new Intent(base,SettingsActivity.class).putExtra(BackupSchedule.OPEN,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(settings);assertTrue((settings.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            inspect(settings);AlertDialog first=preview(settings);exact(before);clickDialog(first,AlertDialog.BUTTON_NEUTRAL,"افزودن یادآورهای غایب");
            AlertDialog cancel=confirmation(settings);exact(before);clickDialog(cancel,AlertDialog.BUTTON_NEGATIVE,"انصراف");awaitFocus(settings);exact(before);assertArrayEquals(raw,read(uri));noAlarms(synthetic);evidence.put("actualPreviewCancelNoWrite",true);
            inspect(settings);AlertDialog second=preview(settings);exact(before);clickDialog(second,AlertDialog.BUTTON_NEUTRAL,"افزودن یادآورهای غایب");
            AlertDialog confirm=confirmation(settings);exact(before);clickDialog(confirm,AlertDialog.BUTTON_POSITIVE,"افزودن به حالت متوقف");awaitFocus(settings);
            assertTrue(SecurityGate.matches(token));assertEquals(2,monitor.getHits());
            List<JSONObject> expected=new ArrayList<>(current);for(int i=0;i<31;i++)if(i!=0&&i!=1&&i!=12&&i!=15&&i<27){JSONObject x=new JSONObject(incoming.get(i).toString());x.put("active",false);expected.add(x);}
            String afterRaw=store.getString("reminders","");assertEquals(28,new JSONArray(afterRaw).length());assertEquals(rows(expected).toString(),afterRaw);
            List<Map<String,?>> expectedState=new ArrayList<>(before);Map<String,Object> changed=new HashMap<>();changed.putAll(before.get(0));changed.put("reminders",afterRaw);expectedState.set(0,changed);exact(expectedState);
            assertArrayEquals(raw,read(uri));assertEquals("[]",annual.getString("items",""));noAlarms(synthetic);
            List<NexaStore.Reminder> recovered=NexaStore.reminders(base);assertEquals(15,LegacyOccasionView.select(recovered,"","all",0).size());assertEquals(12,LegacyOccasionView.select(recovered,"","birthday",0).size());assertEquals(3,LegacyOccasionView.select(recovered,"","anniversary",0).size());
            for(NexaStore.Reminder r:recovered)assertFalse(r.active);assertTrue(OccasionStore.all(base).isEmpty());
            evidence.put("actualSecondConfirmation",true).put("only23PausedAdded",true).put("existingAndOtherDomainsPreserved",true).put("sourceFileUnchanged",true).put("noReminderPendingIntents",true);
            finish(settings);settings=null;
            page=inst.startActivitySync(new Intent(base,AnnualOccasionsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));awaitFocus(page);
            final Activity annualPage=page;View[] toggle={null};inst.runOnMainSync(()->toggle[0]=annualPage.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_toggle"));revealClick(toggle[0]);
            Set<String> visible=new HashSet<>();inst.runOnMainSync(()->collectTags(annualPage.findViewById(android.R.id.content),visible));Set<String> legacyIds=new HashSet<>();for(int i=0;i<15;i++)legacyIds.add("cohort-"+i);assertEquals(legacyIds,visible);
            View[] manage={null};inst.runOnMainSync(()->{View row=annualPage.findViewById(android.R.id.content).findViewWithTag("nexa_legacy_occasion_cohort-2");assertNotNull(row);manage[0]=find(row,"باز کردن یادآور اصلی تولد ساختگی 2");});
            Instrumentation.ActivityMonitor m=inst.addMonitor(ReminderEditActivity.class.getName(),null,false);
            try{revealClick(manage[0]);editor=inst.waitForMonitorWithTimeout(m,9000);assertNotNull(editor);awaitFocus(editor);assertEquals("cohort-2",editor.getIntent().getStringExtra("edit_id"));}finally{inst.removeMonitor(m);}
            finish(editor);editor=null;exact(expectedState);noAlarms(synthetic);assertArrayEquals(raw,read(uri));evidence.put("actual15LegacyRowsNoConversion",true).put("actualOriginalRecoveredReminderRoute",true);
            evidence.put("completed",true);
        }finally{
            if(monitor!=null)inst.removeMonitor(monitor);finish(editor);finish(page);finish(settings);if(uri!=null)assertTrue(base.getContentResolver().delete(uri,null,null)>0);SecurityGate.lock();
            evidence.put("version",BuildConfig.VERSION_CODE).put("sourceCount",31).put("sourceLegacyBirthdays",12).put("sourceLegacyAnniversaries",3).put("expectedEligibleMissing",23).put("syntheticOnly",true).put("screenshots",0).put("secureDraws",0)
                .put("limitations","Real app comparison and confirmation; document result supplied by instrumentation using owned synthetic file. No OS picker chrome, no real backup or phone, no scheduler or permission action.");
            try(FileOutputStream out=new FileOutputStream(new File(base.getCacheDir(),"legacy-cohort-audit.json"))){out.write(evidence.toString(2).getBytes(StandardCharsets.UTF_8));}
        }
    }
}
