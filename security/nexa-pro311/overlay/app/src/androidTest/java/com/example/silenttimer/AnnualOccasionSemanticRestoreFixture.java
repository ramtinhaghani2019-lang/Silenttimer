package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import org.junit.*;
import java.io.File;
import java.util.*;
import static org.junit.Assert.*;

/** Shared isolated synthetic fixture for diagnostic and future safety gates. */
public abstract class AnnualOccasionSemanticRestoreFixture {
    private static final String PASS="synthetic-annual-semantic-fixture";
    private static final String[] STORES={"nexa_store","silent_timer_prefs","nexa_annual_occasions"};
    private Context base;
    protected Context c;
    private String prefix;
    private File journalDir;
    private boolean wasUnlocked,initialized,journalOwned;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",base.getPackageName());
        wasUnlocked=SecurityGate.isUnlocked();initialized=true;
        prefix="annual_semantic_"+UUID.randomUUID()+"_";
        journalDir=new File(base.getNoBackupFilesDir(),prefix+"journal");
        journalOwned=journalDir.mkdir();assertTrue(journalOwned);
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}
            @Override public File getNoBackupFilesDir(){return journalDir;}
        };
        SecurityGate.unlock();
    }
    @After public void cleanup(){
        if(!initialized)return;
        if(c!=null&&RestoreJournal.file(c).exists())assertTrue(RestoreJournal.recover(c));
        if(base!=null&&prefix!=null)for(String store:STORES)base.deleteSharedPreferences(prefix+store);
        if(journalOwned&&journalDir!=null&&journalDir.isDirectory()){
            File temporary=new File(journalDir,"nexa_restore_undo_v1.bin.tmp");
            if(temporary.exists())assertTrue(temporary.delete());
            assertTrue(journalDir.delete());
        }
        if(!wasUnlocked)SecurityGate.lock();
    }
    protected SharedPreferences annual(){return c.getSharedPreferences("nexa_annual_occasions",0);}
    protected String annualRaw(){return annual().getString("items",null);}
    protected static OccasionStore.Occasion occurrence(String id,int day){
        OccasionStore.Occasion e=new OccasionStore.Occasion();e.id=id;e.title="synthetic "+id;e.type="birthday";
        e.calendar="gregorian";e.year=2025;e.month=2;e.day=day;e.hour=9;e.minute=0;e.active=false;
        return e;
    }
    protected void seedDestination()throws Exception{
        assertTrue(annual().edit().putString("items",new JSONArray().put(occurrence("destination",12).json()).toString()).putString("marker","annual-before").commit());
        assertTrue(c.getSharedPreferences("nexa_store",0).edit().putString("account_name","nexa-before").commit());
        assertTrue(c.getSharedPreferences("silent_timer_prefs",0).edit().putInt("minutes",37).commit());
    }
    protected List<Map<String,?>> snapshot(){
        List<Map<String,?>> data=new ArrayList<>();
        for(String store:STORES)data.add(new HashMap<>(c.getSharedPreferences(store,0).getAll()));
        return data;
    }
    protected JSONObject payload(int schema,JSONObject annualSection)throws Exception{
        JSONObject root=new JSONObject();
        if(schema!=0)root.put("schema",schema);
        root.put("nexa",new JSONObject().put("account_name","nexa-file"));
        root.put("silent",new JSONObject().put("minutes",42));
        if(annualSection!=null)root.put("annual_occasions",annualSection);
        return root;
    }
    protected static JSONObject section(String raw)throws Exception{return new JSONObject().put("items",raw);}
    protected String malformedRows()throws Exception{
        // Sibling valid and shape-valid invalid day; no assumptions about actual user backups.
        return new JSONArray().put(occurrence("from-valid",14).json()).put(occurrence("from-invalid",30).json()).toString();
    }
    protected PilotTransfer review(JSONObject root,boolean encrypted)throws Exception{
        String raw=root.toString();
        return PilotTransfer.reviewGeneral(c,encrypted?PortableBackupUtil.seal(raw,PASS):raw,encrypted?PASS:null,SecurityGate.token());
    }
    protected static JSONObject findRow(String raw,String id)throws Exception{
        if(raw==null)return null;
        JSONArray array=new JSONArray(raw);
        JSONObject found=null;
        for(int i=0;i<array.length();i++)if(id.equals(array.getJSONObject(i).getString("id"))){
            assertNull("duplicate fixture row "+id,found);found=array.getJSONObject(i);
        }
        return found;
    }
    protected static boolean containsRow(String raw,String id)throws Exception{return findRow(raw,id)!=null;}
    protected void assertActualDirectory(String raw,String shown,String hidden)throws Exception{assertActualDirectory(raw,shown,hidden,false);}
    protected void assertActualDirectory(String raw,String shown,String hidden,boolean warning)throws Exception{
        // Mirror only the synthetic annual raw bytes into the disposable regression Activity store.
        // Transfer itself was already performed through the isolated ContextWrapper real import.
        // No scheduler permission/request, no UI edit, no user backup read.
        SharedPreferences uiStore=base.getSharedPreferences("nexa_annual_occasions",0);
        String previous=uiStore.getString("items",null);
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Activity page=null;
        try{
            assertTrue(uiStore.edit().putString("items",raw).commit());
            page=inst.startActivitySync(new Intent(base,AnnualOccasionsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            inst.waitForIdleSync();
            final Activity activity=page;
            inst.runOnMainSync(()->{
                View root=activity.findViewById(android.R.id.content);
                View valid=root.findViewWithTag("nexa_occasion_row_"+shown);
                assertNotNull("valid occurrence is rendered",valid);assertTrue(valid.isShown());
                assertNull("invalid row is absent from actual screen",root.findViewWithTag("nexa_occasion_row_"+hidden));
                View retained=root.findViewWithTag("nexa_occasion_retained_warning");
                if(warning){assertNotNull("retained warning present",retained);assertTrue(retained.isShown());}
                else assertNull(retained);
            });
            assertEquals("opening the directory does not rewrite raw backup rows",raw,uiStore.getString("items",null));
        }finally{
            if(page!=null){final Activity activity=page;inst.runOnMainSync(activity::finish);inst.waitForIdleSync();}
            SharedPreferences.Editor restore=uiStore.edit();
            if(previous==null)restore.remove("items");else restore.putString("items",previous);
            assertTrue(restore.commit());
        }
    }

}
