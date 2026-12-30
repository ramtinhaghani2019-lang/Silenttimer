package com.example.silenttimer;

import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;

/** Actual portable backup entry points, synthetic isolated preference stores only. */
public class NexaReceiptBackupSafetyTest {
    private Context base,c;
    private String prefix;
    private static final String PASS="synthetic-receipt-backup-only";
    private static final String[] STORES={"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE};
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();prefix="receipt312_"+UUID.randomUUID();
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SecurityGate.unlock();
    }
    @After public void cleanup(){SecurityGate.lock();for(String store:STORES)base.deleteSharedPreferences(prefix+store);}
    private List<Map<String,?>> snapshot(){List<Map<String,?>> result=new ArrayList<>();for(String store:STORES)result.add(new HashMap<>(c.getSharedPreferences(store,0).getAll()));return result;}
    private String sample(boolean sale){
        ReceiptLotMath.Lot lot=new ReceiptLotMath.Lot(new ReceiptLotMath.Purchase("synthetic-buy","2.5","1000","3","400",1700000000000L,1700000001000L));
        if(sale)lot=lot.sale(new ReceiptLotMath.Sale("synthetic-sale","1.25","700","2","560",1700000002000L,1700000003000L));
        return ReceiptLotCodec.encode(Collections.singletonList(new ReceiptLotCodec.Entry("synthetic","receipt","fixture",lot)));
    }
    @Test public void actualEncryptedAppendRoundTripAndLegacyAbsence()throws Exception{
        String purchase=sample(false),sold=sample(true);
        assertTrue(NexaStore.replaceReceiptLots(c,null,purchase,SecurityGate.token()));
        JSONObject older=new JSONObject(NexaStore.exportJson(c));older.getJSONObject("nexa").remove(ReceiptLotCodec.KEY);
        assertTrue(PilotTransfer.reviewGeneral(c,older.toString(),null,SecurityGate.token()).apply(c));assertEquals(purchase,NexaStore.receiptLotsRaw(c));
        assertTrue(NexaStore.importJson(c,older.toString(),SecurityGate.token(),true));assertEquals(purchase,NexaStore.receiptLotsRaw(c));
        JSONObject newer=new JSONObject(NexaStore.exportJson(c));newer.getJSONObject("nexa").put(ReceiptLotCodec.KEY,sold);
        String sealed=PortableBackupUtil.seal(newer.toString(),PASS);
        assertEquals(newer.toString(),PortableBackupUtil.open(sealed,PASS));
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,sealed,PASS,SecurityGate.token());assertTrue(plan.summary.contains("رسید"));
        assertTrue(plan.apply(c));assertEquals(sold,NexaStore.receiptLotsRaw(c));
        assertEquals(sold,new JSONObject(NexaStore.exportJson(c)).getJSONObject("nexa").getString(ReceiptLotCodec.KEY));
        ReceiptLotMath.Lot lot=ReceiptLotCodec.decode(sold).get(0).lot;
        assertEquals("196",lot.realized.toString());assertEquals("501",lot.openCost().toString());
    }
    @Test public void actualMalformedUnknownAndDestructiveRestoreRejectedWithoutWrites()throws Exception{
        String sold=sample(true);assertTrue(NexaStore.replaceReceiptLots(c,null,sold,SecurityGate.token()));
        String original=NexaStore.exportJson(c);List<Map<String,?>> before=snapshot();
        for(Object value:new Object[]{JSONObject.NULL,ReceiptLotCodec.EMPTY,sample(false),sold.replace("\"v\":1","\"v\":2"),sold+"x"}){
            JSONObject root=new JSONObject(original);root.getJSONObject("nexa").put(ReceiptLotCodec.KEY,value);
            boolean rejected=false;PilotTransfer plan=null;
            try{plan=PilotTransfer.reviewGeneral(c,root.toString(),null,SecurityGate.token());}catch(Exception expected){rejected=true;}finally{if(plan!=null)plan.discard();}
            assertTrue("unsafe receipt input must reject",rejected);assertEquals(before,snapshot());
            assertFalse(NexaStore.importJson(c,root.toString(),SecurityGate.token(),true));assertEquals(before,snapshot());
        }
        JSONObject unknown=new JSONObject(original);unknown.getJSONObject("nexa").put("receipt_unit_lots_v2","{}");
        boolean rejected=false;PilotTransfer plan=null;
        try{plan=PilotTransfer.reviewGeneral(c,unknown.toString(),null,SecurityGate.token());}catch(Exception expected){rejected=true;}finally{if(plan!=null)plan.discard();}
        assertTrue(rejected);assertFalse(NexaStore.importJson(c,unknown.toString(),SecurityGate.token(),true));assertEquals(before,snapshot());
    }
    @Test public void actualStaleReviewedPlanAndStaleWriteCannotEraseNewSale()throws Exception{
        String purchase=sample(false),sold=sample(true);
        assertTrue(NexaStore.replaceReceiptLots(c,null,purchase,SecurityGate.token()));
        PilotTransfer plan=PilotTransfer.reviewGeneral(c,NexaStore.exportJson(c),null,SecurityGate.token());
        assertTrue(NexaStore.replaceReceiptLots(c,purchase,sold,SecurityGate.token()));
        List<Map<String,?>> before=snapshot();assertFalse(plan.apply(c));assertEquals(before,snapshot());
        assertFalse(NexaStore.replaceReceiptLots(c,purchase,purchase,SecurityGate.token()));assertEquals(sold,NexaStore.receiptLotsRaw(c));
    }
}
