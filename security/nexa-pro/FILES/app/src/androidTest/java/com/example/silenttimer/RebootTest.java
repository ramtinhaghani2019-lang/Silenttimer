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
        long now=System.currentTimeMillis(),due=now+120_000L;
        NexaStore.Reminder first=new NexaStore.Reminder(),done=new NexaStore.Reminder(),
                off=new NexaStore.Reminder(),last=new NexaStore.Reminder();
        first.whenMillis=due; first.offsetsMinutes="0,1";
        done.done=true;done.whenMillis=due;off.active=false;off.whenMillis=due;last.whenMillis=due;
        String fail=ReminderScheduler.occurrenceToken(first.id,"0",due);
        String other=ReminderScheduler.occurrenceToken(first.id,"1",due);
        String later=ReminderScheduler.occurrenceToken(last.id,"0",due);
        List<String> seen=new ArrayList<>();
        Map<String,Long> scheduled=new HashMap<>();
        ReminderScheduler.restoreRows(isolated,Arrays.asList(first,null,done,off,last),
                id->id.equals(first.id)?first:last,token->false,()->now,(id,token,when,repeat)->{
            seen.add(token);
            scheduled.put(token,when); // models a partially successful platform installer
            if(seen.size()==1)throw new IllegalStateException("private synthetic label");
        });
        assertEquals(Arrays.asList(fail,other,later,fail),seen);
        assertEquals(3,scheduled.size());
        assertEquals(Long.valueOf(due),scheduled.get(fail));
        String log=BackgroundReliability.recent(isolated);
        assertTrue(log.contains("schedule.row"));
        assertFalse(log.contains("schedule.row.retry"));
        assertFalse(log.contains("private synthetic label"));
    }

    @Test public void rebootPersistentFailureOnlyRetriesOnce(){
        long now=System.currentTimeMillis(),due=now+60000L;
        NexaStore.Reminder first=new NexaStore.Reminder(),last=new NexaStore.Reminder();
        first.whenMillis=due;last.whenMillis=due;
        List<String> seen=new ArrayList<>();
        ReminderScheduler.restoreRows(isolated,Arrays.asList(first,last),
            id->first,token->false,()->now,(id,token,when,repeat)->{
                seen.add(id);
                if(id.equals(first.id))throw new SecurityException("synthetic private data");
            });
        assertEquals(Arrays.asList(first.id,last.id,first.id),seen);
        String log=BackgroundReliability.recent(isolated);
        assertTrue(log.contains("schedule.row.retry"));
        assertFalse(log.contains("synthetic private data"));
    }

    @Test public void rebootRetrySkipsRemovedDisabledEditedDismissedAndPast(){
        long now=System.currentTimeMillis(),due=now+120_000L;
        for(int scenario=0;scenario<8;scenario++){
            final int mode=scenario;
            NexaStore.Reminder first=new NexaStore.Reminder(),last=new NexaStore.Reminder(),
                    past=new NexaStore.Reminder();
            first.whenMillis=due;last.whenMillis=due;past.whenMillis=now-1;
            NexaStore.Reminder[] current={first};
            Set<String> dismissed=new HashSet<>();
            long[] time={now};
            List<String> seen=new ArrayList<>();
            ReminderScheduler.restoreRows(isolated,Arrays.asList(first,last,past),
                id->current[0],dismissed::contains,()->time[0],(id,token,when,repeat)->{
                    seen.add(id);
                    if(id.equals(first.id))throw new IllegalStateException("synthetic");
                    switch(mode){
                        case 0: current[0]=null;break;
                        case 1: first.active=false;break;
                        case 2: first.done=true;break;
                        case 3: first.whenMillis=due+10000L;break;
                        case 4: first.offsetsMinutes="1";break;
                        case 5: first.repeatMinutes++;break;
                        case 6: dismissed.add(ReminderScheduler.occurrenceToken(first.id,"0",due));break;
                        case 7: time[0]=due;break;
                    }
                });
            assertEquals("scenario "+mode,Arrays.asList(first.id,last.id),seen);
        }
    }

    @Test public void rebootRetryReusesPlatformPendingIntent(){
        String id="reboot-test-"+UUID.randomUUID();
        long due=System.currentTimeMillis()+3600000L;
        String token=ReminderScheduler.occurrenceToken(id,"0",due);
        Intent intent=new Intent(isolated,ReminderAlarmReceiver.class);
        int flags=PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE;
        try{
            ReminderScheduler.scheduleToken(isolated,id,token,due,0);
            PendingIntent original=PendingIntent.getBroadcast(isolated,token.hashCode(),intent,flags);
            assertNotNull(original);
            ReminderScheduler.scheduleToken(isolated,id,token,due,0);
            assertEquals(original,PendingIntent.getBroadcast(isolated,token.hashCode(),intent,flags));
        } finally{
            ReminderScheduler.cancelToken(isolated,token);
        }
        assertNull(PendingIntent.getBroadcast(isolated,token.hashCode(),intent,flags));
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
