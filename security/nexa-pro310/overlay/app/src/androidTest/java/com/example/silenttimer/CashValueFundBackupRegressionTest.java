package com.example.silenttimer;

import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;

/** Synthetic isolated shared-pref fixture; must run only on clean CI emulator. */
public class CashValueFundBackupRegressionTest {
    private Context base,c;
    private String prefix;
    private static final String PASS="synthetic-fund-test-password";
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="fund310_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SecurityGate.unlock();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String store:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})base.deleteSharedPreferences(prefix+store);
    }
    private String sample(long amount)throws Exception{
        CashValueFund fund=new CashValueFund(CashValueFund.id(),"صندوق آزمایشی",Arrays.asList(
            new CashValueFund.Event(CashValueFund.id(),CashValueFund.Kind.CONTRIBUTION,1700000000123L,amount,amount),
            new CashValueFund.Event(CashValueFund.id(),CashValueFund.Kind.DISTRIBUTION,1700000000456L,1,amount)));
        return CashValueFundCodec.encode(Collections.singletonList(fund));
    }
    @Test public void exactRoundTripAndStaleWrite()throws Exception{
        String original=sample(Long.MAX_VALUE);
        assertTrue(NexaStore.replaceCashFunds(c,null,original,SecurityGate.token()));
        assertFalse(NexaStore.replaceCashFunds(c,null,"[]",SecurityGate.token()));
        CashValueFund decoded=CashValueFundCodec.decode(NexaStore.cashFundsRaw(c)).get(0);
        assertEquals(Long.MAX_VALUE,decoded.last().valueRial);
        assertEquals(1700000000456L,decoded.last().time);
        assertEquals("1",decoded.profit().toString());
        String plain=NexaStore.exportJson(c);
        assertEquals(original,new JSONObject(plain).getJSONObject("nexa").getString(CashValueFundCodec.KEY));
        String sealed=PortableBackupUtil.seal(plain,PASS);
        assertEquals(plain,PortableBackupUtil.open(sealed,PASS));
        assertTrue(NexaStore.replaceCashFunds(c,original,"[]",SecurityGate.token()));
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,sealed,PASS,SecurityGate.token());
        assertTrue(plan.summary.contains("صندوق‌های مبلغی"));
        assertTrue(plan.apply(c));
        assertEquals(original,NexaStore.cashFundsRaw(c));
    }
    @Test public void legacyAbsentVersusExplicitEmptyAndFreshness()throws Exception{
        String original=sample(101);
        assertTrue(NexaStore.replaceCashFunds(c,null,original,SecurityGate.token()));
        JSONObject root=new JSONObject(NexaStore.exportJson(c));
        root.getJSONObject("nexa").remove(CashValueFundCodec.KEY);
        PilotTransfer legacy=PilotTransfer.reviewGeneral(c,root.toString(),null,SecurityGate.token());
        assertTrue(legacy.apply(c));assertEquals(original,NexaStore.cashFundsRaw(c));
        root.getJSONObject("nexa").put(CashValueFundCodec.KEY,"[]");
        PilotTransfer clear=PilotTransfer.reviewGeneral(c,root.toString(),null,SecurityGate.token());
        assertTrue(clear.summary.contains("هشدار: تعداد مقصد کاهش می‌یابد"));
        String newValue=sample(102);
        assertTrue(NexaStore.replaceCashFunds(c,original,newValue,SecurityGate.token()));
        assertFalse(clear.apply(c));assertEquals(newValue,NexaStore.cashFundsRaw(c));
        assertTrue(PilotTransfer.reviewGeneral(c,root.toString(),null,SecurityGate.token()).apply(c));
        assertEquals("[]",NexaStore.cashFundsRaw(c));
    }
    @Test public void malformedUnknownAndDuplicateIdsFailClosed()throws Exception{
        String original=sample(101);
        assertTrue(NexaStore.replaceCashFunds(c,null,original,SecurityGate.token()));
        JSONArray valid=new JSONArray(original);
        JSONObject row=valid.getJSONObject(0);
        String duplicate=new JSONArray().put(row).put(row).toString();
        row.put("v",2);String future=valid.toString();
        for(String invalid:new String[]{"[",original+"junk",duplicate,future,original.replace("\"amountRial\":\"101\"","\"amountRial\":101"),original.replace("\"amountRial\":\"101\"","\"amountRial\":\"-101\"")}){
            try{CashValueFundCodec.validate(invalid);fail("accepted invalid payload");}catch(IllegalArgumentException|JSONException expected){}
            assertFalse(NexaStore.replaceCashFunds(c,original,invalid,SecurityGate.token()));
            assertEquals(original,NexaStore.cashFundsRaw(c));
        }
        JSONObject root=new JSONObject(NexaStore.exportJson(c));
        root.getJSONObject("nexa").put("cash_value_funds_v2","[]");
        try{PilotTransfer.reviewGeneral(c,root.toString(),null,SecurityGate.token());fail("accepted unknown schema");}catch(Exception expected){}
        assertEquals(original,NexaStore.cashFundsRaw(c));
    }
}
