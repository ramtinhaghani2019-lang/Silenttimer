package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import static org.junit.Assert.*;
import static com.example.silenttimer.HomePresets.Mode.*;

public class HomeRestoreTest {
    private static final String PASS="home-pick-fixture";
    Context base,c;
    String name,raw;
    @Before public void setup()throws Exception{
        base=ApplicationProvider.getApplicationContext();
        name="pick_"+UUID.randomUUID()+"_";
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return base.getSharedPreferences(name+n,mode);
            }
        };
        SecurityGate.unlock();
        new HomeLayout("-finance,day","docs,-today").save(c);
        HomePresets.select(c,HEALTH);
        HomeSchedule h=HomeSchedule.defaults();h.rules.get(0).on=true;h.save(c);
        raw=PortableBackupUtil.exportEncrypted(c,PASS);
        store(0).edit().putString("ledger_entries","[{}]").putString("reminders","[{}]").putString("vault","[]").commit();
        store(1).edit().putLong("end_at",345L).putInt("minutes",30).commit();
        store(2).edit().putString("items","[{}]").commit();
        destination();
    }
    SharedPreferences store(int i){return NexaStore.portableStore(c,i);}
    void destination(){
        new HomeLayout(null,null).save(c);HomePresets.select(c,MONEY);
        new HomeSchedule().save(c);
        store(4).edit().putString("manual","local").commit();
    }
    HomeRestore preview()throws Exception{return HomeRestore.review(c,raw,PASS,SecurityGate.token());}
    @After public void clean(){
        SecurityGate.lock();
        for(String key:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})
            base.deleteSharedPreferences(name+key);
    }
    @Test public void pickCombinations()throws Exception{
        List<Map<String,?>> before=new ArrayList<>();
        for(int i=0;i<3;i++)before.add(new HashMap<>(store(i).getAll()));
        for(int mask=1;mask<=7;mask++){
            destination();assertTrue(preview().apply(c,mask));
            for(int i=0;i<3;i++)assertEquals(before.get(i),store(i).getAll());
            assertEquals((mask&1)==0,HomeLayout.load(c).cards.shown("finance"));
            assertEquals((mask&1)==0,HomeLayout.load(c).links.shown("today"));
            assertEquals((mask&2)==0?MONEY:HEALTH,HomePresets.active(c));
            assertEquals((mask&4)!=0,HomeSchedule.load(c).enabled());
            assertEquals((mask&4)==0?"local":"",HomeSchedule.load(c).manual);
        }
    }
    @Test public void pickSession()throws Exception{
        HomeRestore p=preview();SecurityGate.lock();assertFalse(p.apply(c,7));assertEquals(MONEY,HomePresets.active(c));
    }
    @Test public void pickDiscard()throws Exception{
        HomeRestore p=preview();p.discard();assertFalse(p.apply(c,7));
        p=preview();assertTrue(p.apply(c,1));assertFalse(p.apply(c,2));
    }
    @Test public void pickChanged()throws Exception{
        HomeRestore p=preview();HomePresets.select(c,WORK);assertFalse(p.apply(c,7));assertEquals(WORK,HomePresets.active(c));
        p=preview();store(4).edit().remove("manual").commit();assertFalse(p.apply(c,4));
    }
    @Test public void pickInvalid()throws Exception{
        assertFalse(preview().apply(c,0));assertFalse(preview().apply(c,8));
        assertEquals(MONEY,HomePresets.active(c));
    }
    @Test public void pickLegacy()throws Exception{
        JSONObject old=new JSONObject(NexaStore.exportJson(c));old.remove("home");
        try{HomeRestore.review(c,PortableBackupUtil.seal(old.toString(),PASS),PASS,SecurityGate.token());fail();}
        catch(HomeRestore.Missing expected){}
        assertEquals(MONEY,HomePresets.active(c));
    }
    @Test public void pickEncryptedOnly()throws Exception{
        try{HomeRestore.review(c,NexaStore.exportJson(c),PASS,SecurityGate.token());fail();}
        catch(IllegalArgumentException expected){}
        assertEquals(MONEY,HomePresets.active(c));
    }
    @Test public void pickJournal()throws Exception{
        for(int mask=1;mask<=3;mask++){
            destination();
            boolean layout=(mask&1)!=0,times=(mask&2)!=0;
            RestoreJournal.prepareHome(c,layout?store(3).getAll():null,times?store(4).getAll():null);
            HomePresets.select(c,WORK);
            store(4).edit().remove("manual").commit();
            store(0).edit().putString("account_name","keep").commit();
            assertTrue(RestoreJournal.recover(c));
            assertEquals(layout?MONEY:WORK,HomePresets.active(c));
            assertEquals(times,store(4).contains("manual"));
            assertEquals("keep",NexaStore.accountName(c));
        }
    }
}
