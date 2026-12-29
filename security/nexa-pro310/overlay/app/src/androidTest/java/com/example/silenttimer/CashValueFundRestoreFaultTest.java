package com.example.silenttimer;

import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import org.json.*;
import java.util.*;
import java.io.File;
import java.lang.reflect.Proxy;
import static org.junit.Assert.*;

/** Isolated synthetic stores; fail the second store commit after it has actually written. */
public class CashValueFundRestoreFaultTest {
    private Context base,c;private String prefix;
    private File isolatedJournal;
    private boolean failSecond,observedPartial;
    private String incoming;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",base.getPackageName());
        prefix="fund_fault_"+UUID.randomUUID()+"_";
        isolatedJournal=new File(base.getNoBackupFilesDir(),prefix);assertTrue(isolatedJournal.mkdir());
        c=new ContextWrapper(base){
            @Override public File getNoBackupFilesDir(){return isolatedJournal;}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                SharedPreferences actual=base.getSharedPreferences(prefix+name,mode);
                if(!name.equals("silent_timer_prefs"))return actual;
                return (SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(obj,method,args)->{
                    if(!method.getName().equals("edit"))return method.invoke(actual,args);
                    SharedPreferences.Editor editor=actual.edit();
                    return Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(proxy,m,params)->{
                        Object result=m.invoke(editor,params);
                        if(m.getName().equals("commit")&&failSecond){
                            failSecond=false;observedPartial=incoming.equals(base.getSharedPreferences(prefix+"nexa_store",0).getString(CashValueFundCodec.KEY,null));
                            return false;
                        }
                        return result==editor?proxy:result;
                    });
                });
            }
        };
        SecurityGate.unlock();
    }
    @After public void cleanup(){
        if(c!=null)assertTrue(RestoreJournal.recover(c));
        SecurityGate.lock();
        for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE,HomeUndo.STORE})
            base.deleteSharedPreferences(prefix+name);
        if(isolatedJournal!=null)assertTrue(isolatedJournal.delete());
    }
    private String fund(long amount)throws Exception{
        CashValueFund f=new CashValueFund(CashValueFund.id(),"صندوق تست",Collections.singletonList(new CashValueFund.Event(CashValueFund.id(),CashValueFund.Kind.CONTRIBUTION,1700000000123L,amount,amount)));
        return CashValueFundCodec.encode(Collections.singletonList(f));
    }
    @Test public void laterCommittedStoreFailureRestoresExactFundAndUnrelatedPortableValues()throws Exception{
        String original=fund(101L);incoming=fund(Long.MAX_VALUE);
        assertTrue(NexaStore.replaceCashFunds(c,null,original,SecurityGate.token()));
        SharedPreferences first=NexaStore.portableStore(c,0),second=NexaStore.portableStore(c,1);
        assertTrue(first.edit().putString("account_name","before").putString("pin_secure","test-original-local").commit());
        assertTrue(second.edit().putInt("minutes",30).putLong("end_at",123L).commit());
        Map<String,?> beforeFirst=new HashMap<>(first.getAll()),beforeSecond=new HashMap<>(second.getAll());
        JSONObject root=new JSONObject(NexaStore.exportJson(c));
        root.getJSONObject("nexa").put(CashValueFundCodec.KEY,incoming).put("account_name","after");
        root.getJSONObject("silent").put("minutes",60);
        String sealed=PortableBackupUtil.seal(root.toString(),"synthetic-fund-fault-password");
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,sealed,"synthetic-fund-fault-password",SecurityGate.token());
        failSecond=true;assertFalse(plan.apply(c));assertTrue("must observe first-store partial write",observedPartial);assertFalse(failSecond);
        assertEquals(beforeFirst,first.getAll());assertEquals(beforeSecond,second.getAll());assertEquals(original,NexaStore.cashFundsRaw(c));
        assertFalse(RestoreJournal.file(c).exists());assertTrue(RestoreJournal.recover(c));
    }
}
