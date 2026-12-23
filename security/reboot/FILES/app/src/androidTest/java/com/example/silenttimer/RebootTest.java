package com.example.silenttimer;
import android.content.*;
import android.app.*;
import androidx.test.core.app.ApplicationProvider;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;

public class RebootTest {
    private final Context base=ApplicationProvider.getApplicationContext();
    private final String store="reboot-test-"+UUID.randomUUID();
    private final Context isolated=new ContextWrapper(base){
        @Override public Context getApplicationContext(){return this;}
        @Override public SharedPreferences getSharedPreferences(String name,int mode){
            return base.getSharedPreferences(store,mode);
        }
        @Override public Object getSystemService(String key){
            if(Context.NOTIFICATION_SERVICE.equals(key))throw new SecurityException("synthetic");
            return super.getSystemService(key);
        }
    };
    @After public void cleanup(){base.deleteSharedPreferences(store);}
    @Test public void rebootRows(){
        NexaStore.Reminder first=new NexaStore.Reminder(),done=new NexaStore.Reminder(),
                off=new NexaStore.Reminder(),last=new NexaStore.Reminder();
        done.done=true;off.active=false;
        List<NexaStore.Reminder> seen=new ArrayList<>();
        ReminderScheduler.restoreRows(isolated,Arrays.asList(first,null,done,off,last),r->{
            seen.add(r);
            if(r==first)throw new IllegalStateException("private synthetic label");
        });
        assertEquals(Arrays.asList(first,last),seen);
        String log=BackgroundReliability.recent(isolated);
        assertTrue(log.contains("schedule.row"));
        assertFalse(log.contains("private synthetic label"));
    }
    @Test public void rebootMidnight(){
        Calendar t=Calendar.getInstance();
        t.set(2026,Calendar.DECEMBER,31,20,45,0);
        long[] range=TodayNotificationManager.dayRange(t.getTimeInMillis());
        assertTrue(range[0]<=t.getTimeInMillis()&&range[1]>t.getTimeInMillis());
        t.setTimeInMillis(range[1]);
        assertEquals(2027,t.get(Calendar.YEAR));
        assertEquals(1,t.get(Calendar.DAY_OF_YEAR));
        assertEquals(0,t.get(Calendar.HOUR_OF_DAY));
    }
    @Test public void rebootSummaryWithoutNotification(){
        Intent intent=new Intent(isolated,TodaySummaryReceiver.class);
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_NO_CREATE;
        PendingIntent old=PendingIntent.getBroadcast(isolated,9311,intent,flags);
        if(old!=null)old.cancel();
        try{
            TodayNotificationManager.refresh(isolated);
            assertNotNull(PendingIntent.getBroadcast(isolated,9311,intent,flags));
            String log=BackgroundReliability.recent(isolated);
            assertTrue(log.contains("today.summary"));
            assertFalse(log.contains("today.midnight"));
        }finally{
            PendingIntent pi=PendingIntent.getBroadcast(isolated,9311,intent,flags);
            if(pi!=null){((AlarmManager)base.getSystemService(Context.ALARM_SERVICE)).cancel(pi);pi.cancel();}
            if(old!=null)TodayNotificationManager.refresh(base);
        }
    }
}
