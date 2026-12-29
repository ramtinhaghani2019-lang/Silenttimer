package com.example.silenttimer;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Real Activity save path, with synthetic-only stale record and unscheduled alarm token. */
public class AnnualOccasionUiWriteSafetyTest {
    private static Button save(View v){
        if(v instanceof Button&&((Button)v).getText().toString().contains("ذخیره مناسبت"))return (Button)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button b=save(g.getChildAt(i));if(b!=null)return b;}}
        return null;
    }
    @Test public void actualStaleEditorDoesNotFinishWriteHistoryOrCancelAlarm()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences annual=c.getSharedPreferences("nexa_annual_occasions",0),store=c.getSharedPreferences("nexa_store",0);
        String previous=annual.getString("items",null),history=store.getString("history",null);
        boolean unlocked=SecurityGate.isUnlocked();SecurityGate.unlock();
        String id="synthetic-ui-"+UUID.randomUUID();
        OccasionStore.Occasion e=new OccasionStore.Occasion();e.id=id;e.title="synthetic original";e.active=false;
        String old="["+e.json().toString()+"]";e.title="synthetic newer";String newer="["+e.json().toString()+"]";
        Intent alarm=new Intent(c,OccasionAlarmReceiver.class).setAction(OccasionScheduler.token(id,0));
        int code=OccasionScheduler.token(id,0).hashCode();
        PendingIntent sentinel=PendingIntent.getBroadcast(c,code,alarm,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Activity page=null;
        try{
            assertTrue(annual.edit().putString("items",old).commit());
            page=inst.startActivitySync(new Intent(c,OccasionEditActivity.class).putExtra("id",id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            inst.waitForIdleSync();final Activity activity=page;
            assertTrue(annual.edit().putString("items",newer).commit());
            inst.runOnMainSync(()->{Button b=save(activity.findViewById(android.R.id.content));assertNotNull(b);assertTrue(b.performClick());assertFalse(activity.isFinishing());});
            inst.waitForIdleSync();
            assertEquals(newer,annual.getString("items",null));assertEquals(history,store.getString("history",null));
            assertNotNull("no scheduler cancellation on failed edit",PendingIntent.getBroadcast(c,code,alarm,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_NO_CREATE));
        }finally{
            if(page!=null){final Activity activity=page;inst.runOnMainSync(activity::finish);inst.waitForIdleSync();}
            sentinel.cancel();SharedPreferences.Editor restore=annual.edit();if(previous==null)restore.remove("items");else restore.putString("items",previous);assertTrue(restore.commit());
            if(!unlocked)SecurityGate.lock();
        }
    }
}
