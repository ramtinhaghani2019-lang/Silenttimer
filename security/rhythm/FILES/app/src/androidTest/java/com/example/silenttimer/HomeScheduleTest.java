package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import java.util.UUID;
import java.time.LocalDateTime;
import org.junit.Test;
import org.junit.Before;
import org.junit.After;
import static org.junit.Assert.*;
import static com.example.silenttimer.HomeSchedule.*;
import static com.example.silenttimer.HomePresets.Mode.*;

public class HomeScheduleTest {
    Context base,c;
    String name;
    HomeSchedule h=new HomeSchedule();
    LocalDateTime sat=LocalDateTime.of(2026,12,19,0,0);
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        name="rhythm_"+UUID.randomUUID();
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return super.getSharedPreferences(STORE.equals(n)?name:n,mode);
            }
        };
    }
    @After public void clean(){base.deleteSharedPreferences(name);}
    @Test public void rhythmDisabled(){
        HomeSchedule a=load(c);
        assertFalse(a.enabled());assertEquals(3,a.rules.size());
        assertEquals(MONEY,a.effective(MONEY,sat.plusHours(9)));
        for(Rule r:a.rules)r.on=true;
        assertNull(a.error());
    }
    @Test public void rhythmBoundary(){
        h.rules.add(new Rule(1,480,1020,WORK,true));
        assertNull(h.current(sat.plusMinutes(479)));
        assertEquals(WORK,h.effective(HEALTH,sat.plusMinutes(480)));
        assertEquals(WORK,h.effective(HEALTH,sat.plusMinutes(1019)));
        assertEquals(HEALTH,h.effective(HEALTH,sat.plusMinutes(1020)));
        assertNull(h.current(sat.plusDays(1).plusHours(9)));
    }
    @Test public void rhythmWeekWrap(){
        h.rules.add(new Rule(64,1320,420,MINIMAL,true));
        assertEquals(MINIMAL,h.effective(WORK,sat.minusMinutes(1)));
        assertEquals(MINIMAL,h.effective(WORK,sat));
        assertEquals(WORK,h.effective(WORK,sat.plusHours(7)));
        assertEquals(WORK,h.effective(WORK,sat.plusDays(1)));
        assertEquals(h.occurrence(sat),h.occurrence(sat.minusMinutes(1)));
    }
    @Test public void rhythmConflict(){
        h.rules.add(new Rule(64,1320,420,MINIMAL,true));
        h.rules.add(new Rule(1,420,600,WORK,true));
        assertTrue(h.save(c));
        h.rules.get(1).start=419;
        assertFalse(h.save(c));assertEquals(420,load(c).rules.get(1).start);
        h.rules.get(1).on=false;assertNull(h.error());
    }
    @Test public void rhythmManual(){
        h.rules.add(new Rule(127,1320,420,MINIMAL,true));
        assertTrue(h.save(c));h.override(c,sat.minusHours(1));
        HomeSchedule restored=load(c);
        assertEquals(PERSONAL,restored.effective(PERSONAL,sat.plusHours(5)));
        assertEquals(MINIMAL,restored.effective(PERSONAL,sat.plusHours(23)));
        assertTrue(restored.save(c));assertEquals(MINIMAL,load(c).effective(PERSONAL,sat));
    }
    @Test public void rhythmAllModes(){
        for(HomePresets.Mode mode:HomePresets.Mode.values()){
            h.rules.clear();h.rules.add(new Rule(127,1,2,mode,true));
            assertTrue(h.save(c));
            assertEquals(mode,load(c).effective(MONEY,sat.plusMinutes(1)));
        }
        h.rules.clear();assertTrue(h.save(c));assertTrue(load(c).rules.isEmpty());
    }
    @Test public void rhythmInvalid(){
        assertFalse(new Rule(0,0,5,HEALTH,true).valid());
        assertFalse(new Rule(1,5,5,HEALTH,true).valid());
        assertFalse(new Rule(1,5,1440,HEALTH,true).valid());
        c.getSharedPreferences(STORE,0).edit().putString("rows","bad,5,6,work,1").apply();
        assertFalse(load(c).enabled());
    }
    @Test public void rhythmDisplay(){
        assertEquals("00:05",HomeScheduleEditor.clock(5));
        assertEquals("23:59",HomeScheduleEditor.clock(1439));
        assertEquals("شنبه، جمعه",HomeScheduleEditor.days(new Rule(65,1,5,PERSONAL,true)));
    }
}
