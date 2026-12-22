package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;
import static com.example.silenttimer.HomePresets.Mode.*;

public class HomeUndoTest {
    private static final String PASS="home-undo-test-only";
    Context base,c;
    String prefix,raw;
    Context wrapped(){
        return new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return base.getSharedPreferences(prefix+n,mode);
            }
        };
    }
    SharedPreferences store(int i){return NexaStore.portableStore(c,i);}
    @Before public void setup()throws Exception{
        base=ApplicationProvider.getApplicationContext();prefix="undo_"+UUID.randomUUID()+"_";c=wrapped();
        SecurityGate.unlock();
        new HomeLayout("-finance,day","docs,-today").save(c);
        HomePresets.select(c,HEALTH);
        HomeSchedule h=HomeSchedule.defaults();h.rules.get(0).on=true;assertTrue(h.save(c));
        store(0).edit().putString("account_name","incoming").commit();
        raw=PortableBackupUtil.exportEncrypted(c,PASS);
        store(0).edit().putString("account_name","local").putString("ledger_entries","[{}]").putString("reminders","[{}]").commit();
        store(1).edit().putLong("end_at",345L).commit();
        store(2).edit().putString("items","[{}]").commit();
        new HomeLayout(null,null).save(c);HomePresets.select(c,MONEY);
        new HomeSchedule().save(c);
        store(4).edit().putString("manual","local-override").commit();
    }
    void restore(int mask)throws Exception{
        assertTrue(HomeRestore.review(c,raw,PASS,SecurityGate.token()).apply(c,mask));
    }
    @After public void clean(){
        SecurityGate.lock();
        for(String key:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE,HomeUndo.STORE})
            base.deleteSharedPreferences(prefix+key);
    }
    @Test public void undoCombinations()throws Exception{
        List<Map<String,?>> before=new ArrayList<>();
        for(int i=0;i<5;i++)before.add(new HashMap<>(store(i).getAll()));
        for(int mask=1;mask<=7;mask++){
            restore(mask);assertEquals(mask,HomeUndo.available(c));
            assertTrue(HomeUndo.apply(wrapped(),SecurityGate.token()));
            for(int i=0;i<5;i++)assertEquals(before.get(i),store(i).getAll());
            assertEquals(0,HomeUndo.available(c));assertFalse(HomeUndo.apply(c,SecurityGate.token()));
        }
    }
    @Test public void undoFull()throws Exception{
        assertTrue(PilotTransfer.review(c,raw,PASS,SecurityGate.token()).apply(c));
        assertEquals(7,HomeUndo.available(c));assertTrue(HomeUndo.apply(c,SecurityGate.token()));
        assertEquals("incoming",NexaStore.accountName(c));assertEquals(MONEY,HomePresets.active(c));
        assertFalse(HomeSchedule.load(c).enabled());
    }
    @Test public void undoConflict()throws Exception{
        restore(7);HomePresets.select(c,WORK);
        assertEquals(0,HomeUndo.available(c));assertFalse(HomeUndo.apply(c,SecurityGate.token()));
        assertEquals(WORK,HomePresets.active(c));assertTrue(HomeSchedule.load(c).enabled());
    }
    @Test public void undoIndependent()throws Exception{
        restore(1);HomePresets.select(c,WORK);
        assertTrue(HomeUndo.apply(c,SecurityGate.token()));
        assertEquals(WORK,HomePresets.active(c));assertTrue(HomeLayout.load(c).cards.shown("finance"));
    }
    @Test public void undoLatest()throws Exception{
        restore(1);restore(2);
        assertEquals(2,HomeUndo.available(c));assertTrue(HomeUndo.apply(c,SecurityGate.token()));
        assertFalse(HomeLayout.load(c).cards.shown("finance"));assertEquals(MONEY,HomePresets.active(c));
    }
    @Test public void undoSession()throws Exception{
        restore(4);long token=SecurityGate.token();SecurityGate.lock();
        assertFalse(HomeUndo.apply(c,token));assertTrue(HomeSchedule.load(c).enabled());
    }
    @Test public void undoLocalOnly()throws Exception{
        restore(7);
        String packed=HomeUndo.packed(c);
        assertFalse(packed.isEmpty());assertFalse(packed.contains("local-override"));
        String json=NexaStore.exportJson(c);
        assertFalse(json.contains(packed));assertFalse(json.contains("local-override"));
    }
    @Test public void undoRecovery()throws Exception{
        restore(4);String before=HomeUndo.packed(c);
        RestoreJournal.prepareHome(c,null,store(4).getAll());
        store(4).edit().clear().commit();HomeUndo.store(c,"");
        assertTrue(RestoreJournal.recover(c));assertEquals(before,HomeUndo.packed(c));
        assertTrue(HomeUndo.apply(c,SecurityGate.token()));assertFalse(HomeSchedule.load(c).enabled());
    }
    @Test public void undoAbsentKeys()throws Exception{
        store(3).edit().clear().commit();store(4).edit().clear().commit();
        restore(7);assertTrue(HomeUndo.apply(c,SecurityGate.token()));
        assertTrue(store(3).getAll().isEmpty());assertTrue(store(4).getAll().isEmpty());
    }
}
