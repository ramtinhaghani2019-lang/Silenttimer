package com.example.silenttimer;

import android.content.*;
import android.view.ViewGroup;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.UUID;
import org.junit.*;
import static org.junit.Assert.*;

public class HealthDashboardTest {
    private Context c,base;
    private String prefix;
    private final long t=1741234567890L;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        prefix="dash_"+UUID.randomUUID()+"_";
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return base.getSharedPreferences(prefix+n,mode);
            }
        };
    }
    @After public void cleanup(){base.deleteSharedPreferences(prefix+BackupSchedule.STORE);}
    @Test public void dashboardSecurity(){
        assertEquals(0,HealthDashboard.security(true,true,true,true).attention);
        assertEquals(3,HealthDashboard.security(false,false,false,false).attention);
        assertEquals(1,HealthDashboard.security(true,false,true,true).attention);
    }
    @Test public void dashboardUnknown(){
        HealthDashboard.Group b=HealthDashboard.backups(c,t,false);
        assertEquals(1,b.attention);
        assertTrue(b.details().contains("بدون سابقه"));
        assertFalse(b.details().contains("موعد رسیده"));
        assertTrue(c.getSharedPreferences(BackupSchedule.STORE,0).getAll().isEmpty());
    }
    @Test public void dashboardAge(){
        BackupSchedule.saved(c,0,t);
        assertEquals(0,HealthDashboard.backups(c,t+7*BackupSchedule.DAY-1,true).attention);
        assertEquals(1,HealthDashboard.backups(c,t+7*BackupSchedule.DAY,true).attention);
        assertTrue(HealthDashboard.backups(c,t-1,true).details().contains("ساعت گوشی"));
    }
    @Test public void dashboardBlocked(){
        BackupSchedule.saved(c,0,t);
        BackupSchedule.set(c,2,1,t);
        assertEquals(1,HealthDashboard.backups(c,t,false).attention);
        assertEquals(2,HealthDashboard.backups(c,t+BackupSchedule.DAY,false).attention);
        assertEquals(1,HealthDashboard.backups(c,t+BackupSchedule.DAY,true).attention);
    }
    @Test public void dashboardOptional(){
        HealthDashboard.Group p=HealthDashboard.permissions(false,false,false,false);
        assertEquals(0,p.attention);
        assertTrue(p.details().contains("مسدود"));
    }
    @Test public void dashboardSearch(){
        assertTrue(SettingsDirectory.matches(HealthDashboard.TITLE,"سلامت"));
        assertTrue(SettingsDirectory.matches(HealthDashboard.TITLE,"health"));
    }
    @Test public void dashboardCards(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            int[] route={-1};
            HealthDashboard d=new HealthDashboard(base,i->route[0]=i);
            d.refresh();
            assertEquals(4,d.panel.getChildCount());
            for(int i=0;i<3;i++){
                ViewGroup card=(ViewGroup)d.panel.getChildAt(i+1);
                assertTrue(card.getChildAt(card.getChildCount()-1).performClick());
                assertEquals(i,route[0]);
            }
        });
    }
}
