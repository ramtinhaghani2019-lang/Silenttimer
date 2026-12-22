package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.json.JSONObject;
import org.junit.*;
import static org.junit.Assert.*;
import static com.example.silenttimer.HomePresets.Mode.*;

public class HomeTransferTest {
    private Context base,src,dst;
    private String prefix;
    private static final String PASS="home-transfer-only";
    private Context side(String tag){
        return new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return base.getSharedPreferences(prefix+tag+n,mode);
            }
        };
    }
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        prefix="carry_"+java.util.UUID.randomUUID()+"_";
        src=side("s");dst=side("d");
        SecurityGate.unlock();
        src.getSharedPreferences("nexa_store",0).edit().putString("account_name","source").apply();
        dst.getSharedPreferences("nexa_store",0).edit().putString("account_name","destination").apply();
        new HomeLayout("day,-finance,timer,links,attention","-today,docs,lists").save(src);
        HomePresets.select(src,HEALTH);HomePresets.select(dst,MONEY);
        HomeSchedule h=HomeSchedule.defaults();h.rules.get(2).on=true;assertTrue(h.save(src));
        for(Context c:new Context[]{src,dst})
            c.getSharedPreferences(HomeSchedule.STORE,0).edit().putString("manual","device-only").apply();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String tag:new String[]{"s","d"})for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})
            base.deleteSharedPreferences(prefix+tag+name);
    }
    private PilotTransfer plan()throws Exception{
        return PilotTransfer.review(dst,PortableBackupUtil.exportEncrypted(src,PASS),PASS,SecurityGate.token());
    }
    @Test public void carryEncrypted()throws Exception{
        PilotTransfer p=plan();
        assertTrue(p.summary.contains("سلامت"));
        assertEquals(MONEY,HomePresets.active(dst));
        assertTrue(p.apply(dst));
        assertEquals(HEALTH,HomePresets.active(dst));
        assertEquals(HomeLayout.load(src).cards.encode(),HomeLayout.load(dst).cards.encode());
        assertEquals(HomeLayout.load(src).links.encode(),HomeLayout.load(dst).links.encode());
        HomeSchedule h=HomeSchedule.load(dst);
        assertTrue(h.rules.get(2).on);assertFalse(h.rules.get(1).on);
        assertEquals("",h.manual);
        assertEquals(MINIMAL,h.effective(MONEY,java.time.LocalDateTime.of(2026,12,20,1,0)));
    }
    @Test public void carryLegacy()throws Exception{
        JSONObject old=new JSONObject(NexaStore.exportJson(src));old.remove("home");
        PilotTransfer p=PilotTransfer.review(dst,PortableBackupUtil.seal(old.toString(),PASS),PASS,SecurityGate.token());
        assertTrue(p.summary.contains("حفظ"));assertTrue(p.apply(dst));
        assertEquals(MONEY,HomePresets.active(dst));
        assertEquals("device-only",dst.getSharedPreferences(HomeSchedule.STORE,0).getString("manual",""));
    }
    @Test public void carryChangedAfterReview()throws Exception{
        PilotTransfer p=plan();
        HomePresets.select(dst,WORK);
        assertFalse(p.apply(dst));assertEquals(WORK,HomePresets.active(dst));
        assertEquals("destination",NexaStore.accountName(dst));
    }
    @Test public void carryMalformed()throws Exception{
        for(String[] pair:new String[][]{{"mode","missing"},{"cards","day,day"},{"links","quick,invalid"},
                {"rows","127,60,120,work,1;127,90,130,money,1"},{"rows","0,60,120,work,1"},{"manual","x"}}){
            JSONObject bad=new JSONObject(NexaStore.exportJson(src));
            bad.getJSONObject("home").put(pair[0],pair[1]);
            assertFalse(NexaStore.importJson(dst,bad.toString()));
            assertEquals("destination",NexaStore.accountName(dst));assertEquals(MONEY,HomePresets.active(dst));
        }
    }
    @Test public void carryLocalOnly(){
        src.getSharedPreferences(HomeLayout.STORE,0).edit().putString("unknown","do-not-copy").apply();
        String raw=NexaStore.exportJson(src);
        assertFalse(raw.contains("device-only"));assertFalse(raw.contains("do-not-copy"));
        dst.getSharedPreferences(HomeLayout.STORE,0).edit().putString("unknown","keep").apply();
        assertTrue(NexaStore.importJson(dst,raw));
        assertEquals("keep",dst.getSharedPreferences(HomeLayout.STORE,0).getString("unknown",""));
    }
    @Test public void carryNoRules(){
        assertTrue(new HomeSchedule().save(src));
        assertTrue(NexaStore.importJson(dst,NexaStore.exportJson(src)));
        assertTrue(HomeSchedule.load(dst).rules.isEmpty());
    }
    @Test public void carryScheduleReview()throws Exception{
        PilotTransfer p=plan();HomeSchedule h=HomeSchedule.defaults();h.rules.get(0).on=true;
        assertTrue(h.save(dst));assertFalse(p.apply(dst));assertTrue(HomeSchedule.load(dst).rules.get(0).on);
    }
    @Test public void carryReadOnly()throws Exception{
        String sealed=PortableBackupUtil.exportEncrypted(src,PASS);
        assertFalse(BackupHealth.check(dst,0,sealed,null,PASS,SecurityGate.token()).isEmpty());
        assertEquals(MONEY,HomePresets.active(dst));assertEquals("destination",NexaStore.accountName(dst));
    }

    @Test public void carryMissingOccasions()throws Exception{
        JSONObject mixed=new JSONObject(NexaStore.exportJson(src));mixed.remove("annual_occasions");
        SharedPreferences annual=dst.getSharedPreferences("nexa_annual_occasions",0);
        annual.edit().putString("test","retained").apply();
        PilotTransfer preview=PilotTransfer.review(dst,PortableBackupUtil.seal(mixed.toString(),PASS),PASS,SecurityGate.token());
        assertTrue(preview.apply(dst));
        assertEquals("retained",annual.getString("test",""));
        assertEquals(HEALTH,HomePresets.active(dst));
        assertTrue(HomeSchedule.load(dst).enabled());
    }
}
