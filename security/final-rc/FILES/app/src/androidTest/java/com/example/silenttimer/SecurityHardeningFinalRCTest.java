package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*;
import org.junit.runner.RunWith;
import org.json.JSONObject;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SecurityHardeningFinalRCTest {
    private Context base,c;
    private SharedPreferences nexa,silent,annual;
    private String prefix;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="final_rc_"+java.util.UUID.randomUUID()+"_";
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        nexa=c.getSharedPreferences("nexa_store",0);silent=c.getSharedPreferences("silent_timer_prefs",0);annual=c.getSharedPreferences("nexa_annual_occasions",0);
        SecurityGate.lock();
    }
    @After public void cleanup(){SecurityGate.lock();for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions"})base.deleteSharedPreferences(prefix+name);}
    private JSONObject payload()throws Exception{
        JSONObject root=new JSONObject();root.put("schema",2);root.put("nexa",new JSONObject());root.put("silent",new JSONObject());root.put("annual_occasions",new JSONObject());return root;
    }
    @Test public void freshlyRestoredSmallLongsKeepCorrectStorageType()throws Exception{
        JSONObject p=payload();p.getJSONObject("nexa").put("market_updated",1).put("iran_market_updated",0).put("market_last_attempt",2);
        p.getJSONObject("silent").put("alarm_ring_duration_ms",30000);
        assertTrue(NexaStore.importJson(c,p.toString()));assertEquals(1L,nexa.getLong("market_updated",0));assertEquals(0L,nexa.getLong("iran_market_updated",-1));assertEquals(2L,nexa.getLong("market_last_attempt",0));assertEquals(30000L,silent.getLong("alarm_ring_duration_ms",0));
    }
    @Test public void knownWrongTypesOnFreshDestinationRejectedBeforeWrites()throws Exception{
        nexa.edit().putString("account_name","keep").commit();silent.edit().putInt("minutes",45).commit();annual.edit().putString("marker","keep").commit();
        JSONObject p=payload();p.getJSONObject("nexa").put("account_name","replace").put("emergency_card_enabled","true");
        assertFalse(NexaStore.importJson(c,p.toString()));assertEquals("keep",nexa.getString("account_name",""));assertEquals(45,silent.getInt("minutes",0));
        p.getJSONObject("nexa").remove("emergency_card_enabled");p.getJSONObject("annual_occasions").put("items","not JSON");
        assertFalse(NexaStore.importJson(c,p.toString()));assertEquals("keep",nexa.getString("account_name",""));assertEquals("keep",annual.getString("marker",""));
    }
    @Test public void corruptedArraysAndOverflowRejected()throws Exception{
        JSONObject p=payload();p.getJSONObject("nexa").put("reminders","[false]");
        assertFalse(NexaStore.importJson(c,p.toString()));p.getJSONObject("nexa").put("reminders","[]").put("asset_types","[1]");
        assertFalse(NexaStore.importJson(c,p.toString()));p.getJSONObject("nexa").put("asset_types","[]");
        p.getJSONObject("silent").put("minutes",2147483648L);assertFalse(NexaStore.importJson(c,p.toString()));
    }
    @Test public void validHistoricalAlarmStringAndUnknownKeysAccepted()throws Exception{
        JSONObject p=payload();p.getJSONObject("silent").put("alarm_ring_duration_ms","60000");p.getJSONObject("nexa").put("unknown_historical_key","legacy").put("reminders","[]").put("asset_types","[\"نمونه\"]");
        assertTrue(NexaStore.importJson(c,p.toString()));assertEquals(60000L,silent.getLong("alarm_ring_duration_ms",0));assertEquals("legacy",nexa.getString("unknown_historical_key",""));
    }
    @Test public void expiredSessionCannotCommitAuthorizedRestore()throws Exception{
        nexa.edit().putString("account_name","keep").commit();JSONObject p=payload();p.getJSONObject("nexa").put("account_name","replace");
        SecurityGate.unlock(c);long token=SecurityGate.token();SecurityGate.lock();
        assertFalse(PortableBackupUtil.restoreAuthorized(c,p.toString(),null,true,token));assertFalse(NexaStore.importJson(c,p.toString(),token,true));assertEquals("keep",nexa.getString("account_name",""));
        SecurityGate.unlock(c);assertTrue(PortableBackupUtil.restoreAuthorized(c,p.toString(),null,true,SecurityGate.token()));assertEquals("replace",nexa.getString("account_name",""));
    }
    @Test public void encryptedMalformedPayloadDoesNotMutateStores()throws Exception{
        nexa.edit().putString("account_name","keep").commit();JSONObject p=payload();p.getJSONObject("nexa").put("account_name","other").put("market_updated",false);
        String password="synthetic test password",sealed=PortableBackupUtil.seal(p.toString(),password);
        SecurityGate.unlock(c);assertFalse(PortableBackupUtil.restoreAuthorized(c,sealed,password,false,SecurityGate.token()));assertEquals("keep",nexa.getString("account_name",""));
    }
}
