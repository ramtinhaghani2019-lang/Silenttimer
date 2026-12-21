package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import static org.junit.Assert.*;

public class PilotTransferTest {
    private static final String PASS="transfer-fixture-only";
    private Context base,c;
    private String prefix;
    private SharedPreferences p;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="transfer_"+java.util.UUID.randomUUID()+"_";
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        p=c.getSharedPreferences("nexa_store",0);
        p.edit().putString("assets","[{},{}]").putString("vault","[]").putString("account_name","old").commit();
        SecurityGate.unlock();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions"})base.deleteSharedPreferences(prefix+name);
    }
    private PilotTransfer plan()throws Exception{
        String raw=PortableBackupUtil.seal("{\"schema\":2,\"nexa\":{\"assets\":\"[{}]\",\"vault\":\"ignored\",\"account_name\":\"new\"},\"silent\":{},\"annual_occasions\":{}}",PASS);
        return PilotTransfer.review(c,raw,PASS,SecurityGate.token());
    }
    @Test public void cancelIsReadOnly()throws Exception{
        PilotTransfer x=plan();assertTrue(x.summary.contains("فعلی 2، ورودی 1"));
        assertFalse(x.summary.contains("ignored"));assertEquals("old",p.getString("account_name",""));
        x.discard();assertFalse(x.apply(c));assertEquals("[{},{}]",p.getString("assets",""));
    }
    @Test public void applyOncePreservesVault()throws Exception{
        PilotTransfer x=plan();assertTrue(x.apply(c));assertFalse(x.apply(c));
        assertEquals("new",p.getString("account_name",""));assertEquals("[]",p.getString("vault",""));
    }
    @Test public void rejectChangedDestination()throws Exception{
        PilotTransfer x=plan();p.edit().putString("account_name","changed").commit();
        assertFalse(x.apply(c));assertEquals("changed",p.getString("account_name",""));
    }
    @Test public void rejectExpiredSession()throws Exception{
        PilotTransfer x=plan();SecurityGate.lock();SecurityGate.unlock();assertFalse(x.apply(c));
    }
    @Test public void rejectUnsafeInputs()throws Exception{
        String empty="{\"schema\":2,\"nexa\":{},\"silent\":{},\"annual_occasions\":{}}";
        String valid=PortableBackupUtil.exportEncrypted(c,PASS);
        for(String raw:new String[]{empty,PortableBackupUtil.seal(empty,PASS),PortableBackupUtil.seal(empty.replace("\"nexa\":{}","\"nexa\":{\"assets\":\"bad\"}"),PASS),valid}){
            try{PilotTransfer.review(c,raw,raw==valid?"wrong-test-pass-000":PASS,SecurityGate.token());fail();}
            catch(Exception expected){}
        }
        assertEquals("old",p.getString("account_name",""));
    }
}
