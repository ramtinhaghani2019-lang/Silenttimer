package com.example.silenttimer;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.util.Base64;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.JSONArray;
import org.json.JSONObject;
import java.lang.reflect.Proxy;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class SecurityHardeningPhaseATest {
    private Context base,context;
    private SharedPreferences prefs;
    private String prefix;
    private int commitsToFail;
    @Before public void init(){
        base=ApplicationProvider.getApplicationContext();
        prefix="phase_a_test_"+UUID.randomUUID()+"_";
        prefs=base.getSharedPreferences(prefix+"nexa_store",Context.MODE_PRIVATE);
        context=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                SharedPreferences actual=base.getSharedPreferences(prefix+name,mode);
                if(!name.equals("nexa_store"))return actual;
                return (SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(obj,m,args)->{
                    if(!m.getName().equals("edit"))return m.invoke(actual,args);
                    SharedPreferences.Editor editor=actual.edit();
                    return Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(proxy,method,params)->{
                        Object result=method.invoke(editor,params);
                        if(method.getName().equals("commit")&&commitsToFail>0){commitsToFail--;return false;}
                        return result==editor?proxy:result;
                    });
                });
            }
        };
    }
    @After public void cleanup(){
        for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions"})base.deleteSharedPreferences(prefix+name);
    }
    private NexaStore.VaultEntry entry()throws Exception{
        NexaStore.VaultEntry x=new NexaStore.VaultEntry();x.title="نمونه";x.type="آزمایشی";
        x.usernameEncrypted=VaultCrypto.encryptStrict("کاربر");
        x.secretEncrypted=VaultCrypto.encryptStrict("synthetic secret");
        x.noteEncrypted=VaultCrypto.encryptStrict("یادداشت");
        x.updatedAt=1700000000123L;return x;
    }
    private String saved(){return prefs.getString("vault","[]");}
    @Test public void emptyIsNotFailureAndCiphertextAuthenticates()throws Exception{
        assertEquals("",VaultCrypto.encryptStrict(""));assertEquals("",VaultCrypto.decryptStrict(""));
        String enc=VaultCrypto.encryptStrict("فارسی");
        assertEquals("فارسی",VaultCrypto.decryptStrict(enc));assertNotEquals(enc,VaultCrypto.encryptStrict("فارسی"));
        byte[] bytes=Base64.decode(enc,Base64.NO_WRAP);bytes[bytes.length-1]^=1;
        try{VaultCrypto.decryptStrict(Base64.encodeToString(bytes,Base64.NO_WRAP));fail("Tampered ciphertext");}catch(Exception expected){}
        try{VaultCrypto.decryptStrict("not a ciphertext");fail("Malformed ciphertext");}catch(Exception expected){}
    }
    @Test public void failedVaultCommitRestoresRecord()throws Exception{
        NexaStore.VaultEntry x=entry();assertTrue(NexaStore.addVault(context,x));String before=saved();
        x.title="changed";commitsToFail=1;assertFalse(NexaStore.updateVault(context,x));assertEquals(before,saved());
        commitsToFail=1;assertFalse(NexaStore.removeVault(context,x.id));assertEquals(before,saved());
        assertTrue(NexaStore.removeVault(context,x.id));assertEquals("[]",saved());
    }
    @Test public void invalidStoredListNeverOverwrittenByOrdinaryEdit()throws Exception{
        prefs.edit().putString("vault","[{}, 42]").commit();String before=saved();
        assertFalse(NexaStore.addVault(context,entry()));assertEquals(before,saved());
        try{VaultBackupUtil.exportVault(context,"test-passphrase");fail("Malformed store exported");}catch(Exception expected){}
    }
    @Test public void invalidCiphertextCannotBeExported()throws Exception{
        NexaStore.VaultEntry x=entry();x.noteEncrypted="bad";assertTrue(NexaStore.addVault(context,x));String before=saved();
        try{VaultBackupUtil.exportVault(context,"test-passphrase");fail("Corrupt note exported");}catch(Exception expected){}
        assertEquals(before,saved());
    }
    @Test public void validV1RoundTripKeepsAllFieldsAndTimestamp()throws Exception{
        NexaStore.VaultEntry x=entry();assertTrue(NexaStore.addVault(context,x));
        String raw=VaultBackupUtil.exportVault(context,"test-passphrase");
        assertTrue(NexaStore.replaceVault(context,Collections.emptyList()));
        assertTrue(VaultBackupUtil.importVault(context,raw,"test-passphrase"));
        NexaStore.VaultEntry y=NexaStore.readVaultStrict(context).get(0);
        assertEquals(x.id,y.id);assertEquals(x.type,y.type);assertEquals(x.title,y.title);assertEquals(x.updatedAt,y.updatedAt);
        assertEquals("کاربر",VaultCrypto.decryptStrict(y.usernameEncrypted));
        assertEquals("synthetic secret",VaultCrypto.decryptStrict(y.secretEncrypted));
        assertEquals("یادداشت",VaultCrypto.decryptStrict(y.noteEncrypted));
        // Old V1 files lack the optional timestamp.
        JSONObject old=new JSONObject(VaultBackupUtil.open(raw,"test-passphrase"));
        old.getJSONArray("vault").getJSONObject(0).remove("updated");
        assertTrue(VaultBackupUtil.importVault(context,VaultBackupUtil.seal(old.toString(),"test-passphrase"),"test-passphrase"));
        assertEquals(x.id,NexaStore.readVaultStrict(context).get(0).id);
    }
    @Test public void wrongPasswordMalformedVersionSchemaDuplicateAndCommitFailureAreNonDestructive()throws Exception{
        assertTrue(NexaStore.addVault(context,entry()));String before=saved();
        String pass="test-passphrase",raw=VaultBackupUtil.exportVault(context,pass);
        assertFalse(VaultBackupUtil.importVault(context,raw,"wrong-password"));assertEquals(before,saved());
        JSONObject wrap=new JSONObject(raw);wrap.put("v",2);
        assertFalse(VaultBackupUtil.importVault(context,wrap.toString(),pass));assertEquals(before,saved());
        wrap=new JSONObject(raw);byte[] bytes=Base64.decode(wrap.getString("data"),Base64.NO_WRAP);bytes[bytes.length-1]^=1;
        wrap.put("data",Base64.encodeToString(bytes,Base64.NO_WRAP));
        assertFalse(VaultBackupUtil.importVault(context,wrap.toString(),pass));assertEquals(before,saved());
        JSONObject plain=new JSONObject(VaultBackupUtil.open(raw,pass));plain.put("schema",2);
        assertFalse(VaultBackupUtil.importVault(context,VaultBackupUtil.seal(plain.toString(),pass),pass));assertEquals(before,saved());
        plain.put("schema",1);JSONArray arr=plain.getJSONArray("vault");arr.put(arr.getJSONObject(0));
        assertFalse(VaultBackupUtil.importVault(context,VaultBackupUtil.seal(plain.toString(),pass),pass));assertEquals(before,saved());
        plain=new JSONObject(VaultBackupUtil.open(raw,pass));plain.getJSONArray("vault").getJSONObject(0).remove("note");
        assertFalse(VaultBackupUtil.importVault(context,VaultBackupUtil.seal(plain.toString(),pass),pass));assertEquals(before,saved());
        commitsToFail=1;assertFalse(VaultBackupUtil.importVault(context,raw,pass));assertEquals(before,saved());
    }
    @Test public void pinFailurePreservesPreviousPinAndSettings()throws Exception{
        assertTrue(NexaStore.setPin(context,"1234"));String original=prefs.getString("pin_secure","");
        assertFalse(NexaStore.setPin(context,"abc"));assertEquals(original,prefs.getString("pin_secure",""));
        commitsToFail=1;assertFalse(NexaStore.setPin(context,"5678"));
        assertEquals(original,prefs.getString("pin_secure",""));assertTrue(NexaStore.verifyPin(context,"1234"));
        commitsToFail=1;assertFalse(NexaStore.saveSecuritySettings(context,"5678",true,30,false,true));
        assertFalse(NexaStore.lockEnabled(context));assertEquals(original,prefs.getString("pin_secure",""));
        assertFalse(NexaStore.verifyPin(context,"5678"));
    }
    @Test public void correctLegacyPinMigratesOnlyAfterCommit(){
        prefs.edit().putString("pin","1234").commit();commitsToFail=1;
        assertTrue(NexaStore.verifyPin(context,"1234"));assertEquals("1234",prefs.getString("pin",""));assertFalse(prefs.contains("pin_secure"));
        assertTrue(NexaStore.verifyPin(context,"1234"));assertFalse(prefs.contains("pin"));assertTrue(prefs.contains("pin_secure"));
    }
    @Test public void generalBackupValidatesAllSectionsFirstAndKeepsVaultAndOlderOccasions()throws Exception{
        assertTrue(NexaStore.addVault(context,entry()));String before=saved();
        prefs.edit().putString("account_name","before").commit();
        SharedPreferences annual=context.getSharedPreferences("nexa_annual_occasions",Context.MODE_PRIVATE);
        annual.edit().putString("test","before").commit();
        String raw=NexaStore.exportJson(context);JSONObject bad=new JSONObject(raw);
        bad.getJSONObject("nexa").put("account_name","changed");bad.put("silent",new JSONArray());
        assertFalse(NexaStore.importJson(context,bad.toString()));assertEquals("before",prefs.getString("account_name",""));assertEquals(before,saved());
        JSONObject older=new JSONObject(raw);older.remove("annual_occasions");older.getJSONObject("nexa").put("vault","[]");
        assertTrue(NexaStore.importJson(context,older.toString()));assertEquals(before,saved());assertEquals("before",annual.getString("test",""));
        commitsToFail=1;assertFalse(NexaStore.importJson(context,raw));assertEquals(before,saved());
    }
}
