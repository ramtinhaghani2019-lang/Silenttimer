package com.example.silenttimer;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.app.PendingIntent;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import static org.junit.Assert.*;

/** Exercises actual notification row construction, never publishes or schedules a notification. */
public class TodayMedicineStatusTest {
    @Test public void actualRowsNeverLabelSkippedMissingInvalidOrFutureAsTaken()throws Exception{
        Context base=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",base.getPackageName());
        String prefix="today-med-status-"+UUID.randomUUID();
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SharedPreferences store=c.getSharedPreferences("nexa_store",0);
        NexaStore.Medicine med=new NexaStore.Medicine();med.id="synthetic-"+UUID.randomUUID();med.name="synthetic status";
        long now=System.currentTimeMillis(),slot=now-3600000L;med.firstDoseMillis=slot;med.nextDoseMillis=slot+8L*3600000L;med.active=true;
        NexaStore.saveMedicines(c,java.util.Collections.singletonList(med));
        try{
            java.lang.reflect.Method method=TodayNotificationManager.class.getDeclaredMethod("addMedicineRows",Context.class,List.class,NexaStore.Medicine.class,long.class,long.class,long.class);method.setAccessible(true);
            PendingIntent original=alarm(base,med.id);assertNull(original);
            String[] statuses={"skipped","skipped","taken_on_time","taken_now","taken","unknown","taken","taken_now","taken_on_time","taken_now","taken",""};
            long[] times={0,slot,0,0,0,slot,-1,now+60000,slot,slot+120000,slot,slot};
            for(int i=0;i<statuses.length;i++){
                NexaStore.MedicineDoseLog d=new NexaStore.MedicineDoseLog();d.medicineId=med.id;d.scheduledAt=slot;d.status=statuses[i];d.takenAt=times[i];
                NexaStore.saveMedicineDoseLogs(c,java.util.Collections.singletonList(d));Map<String,?> snapshot=new LinkedHashMap<>(store.getAll());
                List<Object> rows=new ArrayList<>();method.invoke(null,c,rows,med,slot,slot+1,now);
                assertEquals(1,rows.size());Object row=rows.get(0);
                java.lang.reflect.Field field=row.getClass().getDeclaredField("text");field.setAccessible(true);String label=(String)field.get(row);
                java.lang.reflect.Field at=row.getClass().getDeclaredField("at");at.setAccessible(true);
                boolean taken=i==8||i==9||i==10;
                assertEquals(statuses[i]+"/"+times[i],taken,label.contains("خوردم"));
                assertEquals(taken,label.contains("✅"));
                if(i==0||i==1)assertTrue(label.contains("مصرف نشد"));
                if(!taken){assertTrue(label.contains("⚪"));assertEquals(slot,at.getLong(row));}
                else assertEquals(times[i],at.getLong(row));
                assertEquals(snapshot,store.getAll());assertNull(alarm(base,med.id));
            }
        }finally{if(alarm(base,med.id)!=null)MedicineScheduler.cancel(base,med.id);base.deleteSharedPreferences(prefix+"nexa_store");}
    }
    private PendingIntent alarm(Context c,String id){return PendingIntent.getBroadcast(c,("med"+id).hashCode(),new Intent(c,MedicineAlarmReceiver.class),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);}
}
