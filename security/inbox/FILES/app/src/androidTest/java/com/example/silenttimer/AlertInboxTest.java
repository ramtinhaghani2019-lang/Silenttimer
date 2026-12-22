package com.example.silenttimer;
import android.content.*;
import android.view.ViewGroup;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.UUID;
import org.junit.*;
import static org.junit.Assert.*;

public class AlertInboxTest {
    Context base,c;
    String name;
    SharedPreferences p;
    AlertInbox.Snapshot s=new AlertInbox.Snapshot();
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        name="inbox_"+UUID.randomUUID();
        p=base.getSharedPreferences(name,0);
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return AlertInbox.STORE.equals(n)?p:super.getSharedPreferences(n,mode);
            }
        };
    }
    @After public void clean(){base.deleteSharedPreferences(name);}
    @Test public void inboxCategories(){
        assertEquals(0,AlertInbox.category(NotificationChannelHelper.CHANNEL_THEFT_ALARM));
        assertEquals(1,AlertInbox.category(NotificationChannelHelper.CHANNEL_LOW_BATTERY));
        assertEquals(2,AlertInbox.category(MedicineAlarmReceiver.CHANNEL));
        assertEquals(3,AlertInbox.category(NotificationChannelHelper.CHANNEL_REMINDER));
        assertEquals(4,AlertInbox.category(BackupSchedule.CHANNEL));
        assertEquals(5,AlertInbox.category(NotificationChannelHelper.CHANNEL_MISSED_CALL));
        assertEquals(6,AlertInbox.category(NotificationChannelHelper.CHANNEL_WEATHER));
        assertEquals(7,AlertInbox.category(null));
    }
    @Test public void inboxOrder(){
        s.add("a",12);s.add("b",7);
        assertEquals(12,s.latest[7]);assertEquals(2,s.counts[7]);
    }
    @Test public void inboxRead(){
        s.add("a",1);s.mark(p,7,true);
        assertFalse(s.visible(p,7,1));assertTrue(s.visible(p,7,0));
        s.add("a",2);assertTrue(s.unread(p,7));
        s.mark(p,7,true);s.mark(p,7,false);assertTrue(s.unread(p,7));
    }
    @Test public void inboxTracking(){
        s.add("a",1);s.add(BackupSchedule.CHANNEL,2);
        s.follow(p,7);s.mark(p,7,true);
        assertTrue(s.visible(p,7,2));assertFalse(s.visible(p,4,2));
        assertTrue(s.visible(p,4,1));s.follow(p,7);assertFalse(s.visible(p,7,2));
    }
    @Test public void inboxCleanup(){
        s.add("a",1);s.mark(p,7,true);s.follow(p,7);
        s.clearAbsent(p);assertTrue(s.tracked(p,7));
        new AlertInbox.Snapshot().clearAbsent(p);
        assertTrue(p.getAll().isEmpty());
    }
    @Test public void inboxPrivacy(){
        s.add("private-channel",12);s.mark(p,7,true);s.follow(p,7);
        assertEquals(2,p.getAll().size());
        assertFalse(p.getAll().toString().contains("private-channel"));
        assertTrue(SettingsDirectory.matches(AlertInbox.TITLE,"inbox"));
    }
    @Test public void inboxCards(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            int[] route={-1};
            AlertInbox box=new AlertInbox(c,i->route[0]=i);
            s.add(BackupSchedule.CHANNEL,1741234567890L);
            box.render(s,true);
            assertEquals(1,box.list.getChildCount());
            ViewGroup card=(ViewGroup)box.list.getChildAt(0);
            assertTrue(card.getChildAt(card.getChildCount()-1).performClick());
            assertEquals(4,route[0]);
            assertTrue(card.getChildAt(2).performClick());
            assertFalse(s.unread(p,4));
            box.render(new AlertInbox.Snapshot(),false);
            assertEquals(2,box.list.getChildCount());
        });
    }
}
