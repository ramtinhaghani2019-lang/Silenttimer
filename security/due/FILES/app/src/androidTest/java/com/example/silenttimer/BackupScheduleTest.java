package com.example.silenttimer;
import android.app.job.*;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import java.util.UUID;
import org.junit.*;
import static org.junit.Assert.*;
import static com.example.silenttimer.BackupSchedule.*;

public class BackupScheduleTest {
    private Context c,base;
    private String prefix;
    private final long t=1741234567890L;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        prefix="schedule_"+UUID.randomUUID()+"_";
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return base.getSharedPreferences(prefix+n,mode);
            }
        };
    }
    @After public void cleanup(){base.deleteSharedPreferences(prefix+STORE);}
    @Test public void scheduleDefaults(){
        assertFalse(enabled(c));
        saved(c,0,t);
        assertFalse(stale(t,0,t+7*DAY-1));
        assertTrue(stale(t,0,t+7*DAY));
        assertFalse(anyDue(c,t+30*DAY));
    }
    @Test public void scheduleInitialDeadline(){
        set(c,1,7,t);
        set(c,1,7,t+DAY);
        assertFalse(due(c,1,t+7*DAY-1));
        assertTrue(due(c,1,t+7*DAY));
        assertEquals(0,last(c,1));
    }
    @Test public void scheduleIndependent(){
        set(c,0,1,t);set(c,2,30,t);
        saved(c,0,t);saved(c,2,t);
        assertTrue(due(c,0,t+DAY));assertFalse(due(c,2,t+DAY));
        saved(c,0,t+30*DAY);
        assertTrue(anyDue(c,t+30*DAY));
        set(c,2,0,t+30*DAY);
        assertFalse(anyDue(c,t+30*DAY));
        assertEquals(t,last(c,2));
    }
    @Test public void scheduleClock(){
        assertFalse(window(0,t,8));assertTrue(window(0,t,9));
        assertFalse(window(t,t+DAY-1,12));assertTrue(window(t,t+DAY,20));
        assertFalse(window(0,t,21));assertFalse(window(t+1,t,12));
        assertFalse(stale(t,1,t-1));
    }
    @Test(expected=IllegalArgumentException.class) public void scheduleInvalid(){set(c,2,-1,t);}
    @Test public void scheduleLocalOnly(){
        saved(c,2,t);
        assertFalse(NexaStore.exportJson(c).contains(Long.toString(t)));
    }
    @Test public void scheduleAndroid(){
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        try{
            set(c,0,7,System.currentTimeMillis());assertTrue(sync(c));
            JobInfo j=jobs.getPendingJob(ID);
            assertNotNull(j);assertTrue(j.isPersisted());assertTrue(j.isPeriodic());
            assertEquals(BackupReminderJob.class.getName(),j.getService().getClassName());
        }finally{set(c,0,0,t);sync(c);}
        assertNull(jobs.getPendingJob(ID));
    }
}
