package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.app.Notification;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*;
import org.junit.runner.RunWith;
import org.json.JSONObject;
import android.util.Base64;
import static org.junit.Assert.*;
import java.io.File;
import java.io.FileOutputStream;

@RunWith(AndroidJUnit4.class)
public class SecurityHardeningPhaseCTest {
    private Context base,c;
    private String prefix;
    private SharedPreferences prefs,silent;
    private static final String PASS="synthetic strong passphrase";
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="phase_c_"+java.util.UUID.randomUUID()+"_";
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        prefs=c.getSharedPreferences("nexa_store",0);silent=c.getSharedPreferences("silent_timer_prefs",0);
    }
    @After public void cleanup(){for(String name:new String[]{"nexa_store","nexa_auth_attempts_v1","silent_timer_prefs","nexa_annual_occasions"})base.deleteSharedPreferences(prefix+name);}
    @Test public void portableExportExcludesLocalSecretsAndRuntime()throws Exception{
        assertTrue(NexaStore.setPin(c,"1234"));assertTrue(NexaStore.setRecoveryCode(c,"TEST-ABCD-EFGH-IJKL"));
        prefs.edit().putString("email_supabase_anon","synthetic-key").putString("sms_code","synthetic-sms").putString("account_email","synthetic@example.invalid").putString("account_name","نمایه آزمایشی").putBoolean("lock_enabled",true).putString("vault","[]").commit();
        silent.edit().putLong("end_at",123456L).putInt("minutes",30).commit();
        JSONObject root=new JSONObject(NexaStore.exportJson(c));JSONObject n=root.getJSONObject("nexa"),s=root.getJSONObject("silent");
        for(String k:new String[]{"pin","pin_secure","recovery_code_secure","email_supabase_anon","sms_code","lock_enabled","account_email","vault"})assertFalse(k,n.has(k));
        assertFalse(s.has("end_at"));assertEquals(30,s.getInt("minutes"));assertEquals("نمایه آزمایشی",n.getString("account_name"));
    }
    @Test public void oldBackupCannotReplaceSecurityOrInFlightTimer()throws Exception{
        assertTrue(NexaStore.setPin(c,"1234"));assertTrue(NexaStore.setRecoveryCode(c,"TEST-ABCD-EFGH-IJKL"));
        prefs.edit().putBoolean("lock_enabled",true).putString("account_email","local@example.invalid").putString("email_verified","local@example.invalid").putString("vault","[]").commit();
        silent.edit().putLong("end_at",123456L).putBoolean("setup_completed",true).commit();
        JSONObject old=new JSONObject(NexaStore.exportJson(c)),n=old.getJSONObject("nexa"),s=old.getJSONObject("silent");
        n.put("pin","9999");n.put("pin_secure","malformed");n.put("recovery_code_secure","other");n.put("lock_enabled",false);n.put("account_email","other@example.invalid");n.put("email_verified","other@example.invalid");n.put("vault","malformed");n.put("account_name","نام جدید");
        s.put("end_at",999L);s.put("setup_completed",false);s.put("minutes",45);
        assertTrue(PortableBackupUtil.restore(c,old.toString(),null,true));assertTrue(NexaStore.verifyPin(c,"1234"));assertFalse(NexaStore.verifyPin(c,"9999"));assertTrue(NexaStore.verifyRecoveryCode(c,"TEST-ABCD-EFGH-IJKL"));
        assertTrue(NexaStore.lockEnabled(c));assertEquals("local@example.invalid",NexaStore.accountEmail(c));assertEquals("[]",prefs.getString("vault",""));assertEquals("نام جدید",NexaStore.accountName(c));assertEquals(123456L,silent.getLong("end_at",0));assertTrue(silent.getBoolean("setup_completed",false));assertEquals(45,silent.getInt("minutes",0));
    }
    @Test public void encryptedRoundTripAndFreshNonce()throws Exception{
        prefs.edit().putString("account_name","SYNTHETIC-UNICODE-آزمایشی").commit();
        String first=PortableBackupUtil.exportEncrypted(c,PASS),second=PortableBackupUtil.exportEncrypted(c,PASS);
        assertFalse(first.contains("SYNTHETIC"));assertNotEquals(first,second);assertTrue(PortableBackupUtil.encrypted(first));
        prefs.edit().putString("account_name","after").commit();
        assertTrue(PortableBackupUtil.restore(c,first,PASS,false));assertEquals("SYNTHETIC-UNICODE-آزمایشی",NexaStore.accountName(c));
    }
    @Test public void badPasswordTamperAndVersionAreNonDestructive()throws Exception{
        prefs.edit().putString("account_name","original").commit();String cipher=PortableBackupUtil.exportEncrypted(c,PASS);
        prefs.edit().putString("account_name","keep").commit();
        assertFalse(PortableBackupUtil.restore(c,cipher,"another bad password",false));
        JSONObject o=new JSONObject(cipher);byte[] bytes=Base64.decode(o.getString("data"),Base64.NO_WRAP);bytes[0]^=1;o.put("data",Base64.encodeToString(bytes,Base64.NO_WRAP));
        assertFalse(PortableBackupUtil.restore(c,o.toString(),PASS,false));o=new JSONObject(cipher);o.put("v",2);
        assertFalse(PortableBackupUtil.restore(c,o.toString(),PASS,false));assertEquals("keep",NexaStore.accountName(c));
    }
    @Test public void legacyNeedsExplicitConsentAndWrongEnvelopeRejected()throws Exception{
        prefs.edit().putString("account_name","old").commit();String raw=NexaStore.exportJson(c);prefs.edit().putString("account_name","keep").commit();
        assertFalse(PortableBackupUtil.restore(c,raw,null,false));assertEquals("keep",NexaStore.accountName(c));
        assertFalse(PortableBackupUtil.restore(c,VaultBackupUtil.seal("{\"schema\":1,\"vault\":[]}",PASS),PASS,true));
        assertTrue(PortableBackupUtil.restore(c,raw,null,true));assertEquals("old",NexaStore.accountName(c));
    }
    @Test public void emptyOrShortBackupPasswordRejected()throws Exception{
        for(String password:new String[]{"","short","12345678901"})try{PortableBackupUtil.exportEncrypted(c,password);fail("Weak password accepted");}catch(IllegalArgumentException expected){}
    }
    @Test public void mediaMutationsStayInsidePrivateMediaRoot()throws Exception{
        File outside=File.createTempFile("phase_c_external_",".img",base.getFilesDir()),inside=File.createTempFile("phase_c_internal_",".img",AttachmentStore.moduleDir(base,"phase_c_test"));
        try{assertFalse(AttachmentStore.isOwnedPath(base,outside.getAbsolutePath()));assertTrue(AttachmentStore.isOwnedPath(base,inside.getAbsolutePath()));AttachmentStore.deletePath(base,outside.getAbsolutePath());assertTrue(outside.exists());AttachmentStore.deletePath(base,inside.getAbsolutePath());assertFalse(inside.exists());}
        finally{outside.delete();inside.delete();}
    }
    @Test public void genericPublicNoticeDoesNotContainPrivateDetails(){
        Notification n=NotificationPrivacy.publicVersion(base,"synthetic_channel",android.R.drawable.ic_dialog_info,"Nexa");
        assertEquals("Nexa",String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TITLE)));
        assertFalse(String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TEXT)).contains("synthetic"));
    }
    @Test public void manifestNetworkPolicyDeniesCleartext(){
        assertFalse(android.security.NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted());
    }
}
