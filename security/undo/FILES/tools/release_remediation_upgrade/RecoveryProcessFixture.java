package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class RecoveryProcessFixture {
    private Context c(){return ApplicationProvider.getApplicationContext();}
    private SharedPreferences p(String s){return c().getSharedPreferences(s,0);}
    @Test public void stagePartialRestore()throws Exception{
        SharedPreferences a=p("nexa_store"),b=p("silent_timer_prefs"),d=p("nexa_annual_occasions");
        assertTrue(a.edit().putString("account_name","rollback-original").putLong("synthetic_small_long",7L).commit());
        assertTrue(b.edit().putInt("minutes",35).commit());assertTrue(d.edit().putString("remediation_marker","original").commit());
        SharedPreferences home=p(HomeLayout.STORE),slots=p(HomeSchedule.STORE);
        assertTrue(home.edit().putString("active_preset","health").commit());
        assertTrue(slots.edit().putString("rows","127,1320,420,minimal,1").putString("manual","temporary").commit());
        Map<String,?> prior=new HashMap<>(home.getAll());
        Map<String,Object> before=new HashMap<>(prior);before.put("active_preset","money");
        HomeUndo.record(c(),HomeRestore.MODE,before,slots.getAll());
        RestoreJournal.prepare(c(),Arrays.asList(new HashMap<>(a.getAll()),new HashMap<>(b.getAll()),new HashMap<>(d.getAll()),new HashMap<>(home.getAll()),new HashMap<>(slots.getAll())));
        HomeUndo.store(c(),"");
        assertTrue(home.edit().putString("active_preset","work").commit());
        assertTrue(slots.edit().clear().commit());
        Map<String,Object> next=new HashMap<>();next.put("account_name","partial");next.put("introduced_marker","partial");
        assertTrue(NexaStore.replacePortablePrefs(a,0,next));assertEquals("partial",a.getString("account_name",""));assertTrue(RestoreJournal.file(c()).exists());
        // The shell force-stops the process after this test; no explicit recovery here.
    }
    @Test public void startupRecoveredAfterForceStop()throws Exception{
        SharedPreferences a=p("nexa_store"),b=p("silent_timer_prefs"),d=p("nexa_annual_occasions");
        assertFalse(RestoreJournal.file(c()).exists());assertEquals("rollback-original",a.getString("account_name",""));assertEquals(7L,a.getLong("synthetic_small_long",0));assertFalse(a.contains("introduced_marker"));assertEquals(35,b.getInt("minutes",0));assertEquals("original",d.getString("remediation_marker",""));
        assertEquals(HomePresets.Mode.HEALTH,HomePresets.active(c()));
        assertTrue(HomeSchedule.load(c()).enabled());
        assertEquals("temporary",HomeSchedule.load(c()).manual);
        assertEquals(HomeRestore.MODE,HomeUndo.available(c()));
        SecurityGate.unlock();
        assertTrue(HomeUndo.apply(c(),SecurityGate.token()));
        assertEquals(HomePresets.Mode.MONEY,HomePresets.active(c()));
        assertEquals("rollback-original",a.getString("account_name",""));
        assertTrue(NexaStore.verifyPin(c(),"2468"));
        NexaStore.VaultEntry e=NexaStore.readVaultStrict(c()).stream().findFirst().orElseThrow(AssertionError::new);
        assertEquals("fixture-secret",VaultCrypto.decrypt(e.secretEncrypted));
    }
}
