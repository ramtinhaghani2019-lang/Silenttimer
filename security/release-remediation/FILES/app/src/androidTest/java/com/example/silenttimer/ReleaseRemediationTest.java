package com.example.silenttimer;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ReleaseRemediationTest {
    private Context base,c;
    private File directory;
    private String prefix;
    private SharedPreferences a,b,d;
    private static final String[] STORES={"nexa_store","silent_timer_prefs","nexa_annual_occasions"};
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="remediation_"+UUID.randomUUID()+"_";
        directory=new File(base.getNoBackupFilesDir(),prefix);assertTrue(directory.mkdir());
        c=new ContextWrapper(base){
            @Override public File getNoBackupFilesDir(){return directory;}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}
        };
        a=c.getSharedPreferences(STORES[0],0);b=c.getSharedPreferences(STORES[1],0);d=c.getSharedPreferences(STORES[2],0);
    }
    @After public void clean(){
        for(String s:STORES)base.deleteSharedPreferences(prefix+s);
        for(File f:directory.listFiles())f.delete();directory.delete();
    }
    private List<Map<String,?>> snapshot(){return Arrays.asList(new HashMap<>(a.getAll()),new HashMap<>(b.getAll()),new HashMap<>(d.getAll()));}
    @Test public void pendingJournalRollsBackAllPortableStoresAndPreservesLocalState()throws Exception{
        assertTrue(a.edit().putString("account_name","original خصوصی").putString("vault","local").putString("pin_secure","local-pin").putLong("synthetic_long",3L).putFloat("synthetic_float",-0.0f).putStringSet("synthetic_set",new HashSet<>(Arrays.asList("a","ب"))).commit());
        assertTrue(b.edit().putInt("minutes",45).putLong("end_at",123L).commit());assertTrue(d.edit().putString("marker","old").commit());
        RestoreJournal.prepare(c,snapshot());
        assertTrue(a.edit().putString("account_name","new").putString("introduced","new").putString("vault","new-local").putString("pin_secure","new-local-pin").putInt("synthetic_long",9).remove("synthetic_float").remove("synthetic_set").commit());
        assertTrue(b.edit().putInt("minutes",60).putLong("end_at",456L).commit());assertTrue(d.edit().putString("marker","new").commit());
        assertTrue(RestoreJournal.recover(c));assertEquals("original خصوصی",a.getString("account_name",""));assertFalse(a.contains("introduced"));assertEquals("new-local",a.getString("vault",""));assertEquals("new-local-pin",a.getString("pin_secure",""));assertEquals(3L,a.getLong("synthetic_long",0));assertEquals(Float.floatToRawIntBits(-0.0f),Float.floatToRawIntBits(a.getFloat("synthetic_float",1)));assertEquals(new HashSet<>(Arrays.asList("a","ب")),a.getStringSet("synthetic_set",Collections.emptySet()));assertEquals(45,b.getInt("minutes",0));assertEquals(456L,b.getLong("end_at",0));assertEquals("old",d.getString("marker",""));assertFalse(RestoreJournal.file(c).exists());
        assertTrue(RestoreJournal.recover(c));
    }
    @Test public void committedRestoreIsNotUndone()throws Exception{
        a.edit().putString("account_name","old").commit();RestoreJournal.prepare(c,snapshot());a.edit().putString("account_name","new").commit();RestoreJournal.complete(c);
        assertTrue(RestoreJournal.recover(c));assertEquals("new",a.getString("account_name",""));
    }
    @Test public void journalEncryptedAndTamperingFailsWithoutMutating()throws Exception{
        String marker="unique-plaintext-secret-for-journal";
        a.edit().putString("account_name",marker).commit();RestoreJournal.prepare(c,snapshot());File f=RestoreJournal.file(c);
        byte[] raw=java.nio.file.Files.readAllBytes(f.toPath());
        assertFalse(new String(raw,java.nio.charset.StandardCharsets.UTF_8).contains(marker));assertFalse(new String(raw,java.nio.charset.StandardCharsets.UTF_16BE).contains(marker));
        a.edit().putString("account_name","partial").commit();
        byte[] corrupt=raw.clone();corrupt[corrupt.length-1]^=1;try(FileOutputStream out=new FileOutputStream(f)){out.write(corrupt);}
        assertFalse(RestoreJournal.recover(c));assertTrue(f.exists());assertEquals("partial",a.getString("account_name",""));
        try(FileOutputStream out=new FileOutputStream(f)){out.write(raw);}
        assertTrue(RestoreJournal.recover(c));assertEquals(marker,a.getString("account_name",""));
    }
    @Test public void twoStoreLegacyJournalLeavesAnnualUntouched()throws Exception{
        a.edit().putString("account_name","old").commit();b.edit().putInt("minutes",30).commit();d.edit().putString("marker","before").commit();
        RestoreJournal.prepare(c,Arrays.asList(new HashMap<>(a.getAll()),new HashMap<>(b.getAll())));
        a.edit().putString("account_name","partial").commit();d.edit().putString("marker","independent").commit();
        assertTrue(RestoreJournal.recover(c));assertEquals("old",a.getString("account_name",""));assertEquals("independent",d.getString("marker",""));
    }
    @Test public void actualRestoreCompletesAndDoesNotTouchLocalKeys()throws Exception{
        a.edit().putString("account_name","old").putString("pin_secure","local").commit();b.edit().putLong("end_at",9L).commit();d.edit().putString("marker","old").commit();
        String raw="{\"schema\":2,\"nexa\":{\"account_name\":\"new\",\"pin_secure\":\"foreign\"},\"silent\":{\"minutes\":45,\"end_at\":12},\"annual_occasions\":{\"marker\":\"new\"}}";
        assertTrue(NexaStore.importJson(c,raw));assertEquals("new",a.getString("account_name",""));assertEquals("local",a.getString("pin_secure",""));assertEquals(9L,b.getLong("end_at",0));assertEquals(45,b.getInt("minutes",0));assertEquals("new",d.getString("marker",""));assertFalse(RestoreJournal.file(c).exists());
    }
    @Test public void marketNotificationsAreInProcessAndUnsubscribe() {
        java.util.concurrent.atomic.AtomicInteger hits=new java.util.concurrent.atomic.AtomicInteger();Runnable listener=hits::incrementAndGet;
        try{MarketDataHelper.addMarketListener(listener);MarketDataHelper.addMarketListener(listener);MarketDataHelper.notifyMarketListeners();assertEquals(1,hits.get());MarketDataHelper.removeMarketListener(listener);MarketDataHelper.notifyMarketListeners();assertEquals(1,hits.get());}
        finally{MarketDataHelper.removeMarketListener(listener);}
    }
}
