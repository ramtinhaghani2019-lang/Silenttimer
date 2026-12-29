package com.example.silenttimer;

import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.junit.*;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;

/** Real encoded assets/restore routes on a disposable isolated regression fixture. */
public class AssetDatedSaleRegressionTest {
    private Context base,c;private String prefix;
    private static final String PASS="synthetic-unit-sale-test-only";
    private static final long BUY=1700000000000L,S1=1700100000000L,S2=1700200000000L,NOW=1700300000000L;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",base.getPackageName());
        prefix="dated_sale_"+UUID.randomUUID()+"_";
        c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(prefix+name,mode);}};
        SecurityGate.unlock();
    }
    @After public void cleanup(){
        SecurityGate.lock();
        for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE,HomeUndo.STORE})base.deleteSharedPreferences(prefix+name);
    }
    private NexaStore.AssetEntry lot(String name){
        NexaStore.AssetEntry lot=new NexaStore.AssetEntry();lot.name=name;lot.type="سایر";lot.amount=10;lot.buyUnitPrice=100;lot.currentUnitPrice=150;lot.fee=10;lot.buyDate=BUY;
        return lot;
    }
    @Test public void actualDatedRecordsLegacyAggregatesAndRawCas()throws Exception{
        NexaStore.AssetEntry sold=lot("قدیمی"),other=lot("بدون فروش");
        assertTrue(AssetFinanceEngine.sell(sold,2,150,S2)); // prior aggregate only
        JSONObject row=sold.json().put("unknownLegacyField","must preserve");JSONObject unrelated=other.json().put("unknownOther",7);
        SharedPreferences sp=NexaStore.portableStore(c,0);
        String legacy=new JSONArray().put(row).put(unrelated).toString();
        assertTrue(sp.edit().putString("assets",legacy).commit());
        AssetSaleHistory.Plan first=AssetSaleHistory.plan(legacy,sold.id,"۲","۱۶۰۰",S2,NOW);
        assertTrue(NexaStore.commitAssetSale(c,first,SecurityGate.token()));
        assertFalse(NexaStore.commitAssetSale(c,first,SecurityGate.token())); // same reviewed snapshot
        String one=NexaStore.assetSalesRaw(c);
        AssetSaleHistory.Plan second=AssetSaleHistory.plan(one,sold.id,"١","١٨٠٠",S1,NOW+1);
        assertTrue(NexaStore.commitAssetSale(c,second,SecurityGate.token()));
        JSONArray rows=new JSONArray(NexaStore.assetSalesRaw(c));JSONObject actual=rows.getJSONObject(0);
        assertEquals("must preserve",actual.getString("unknownLegacyField"));assertEquals(unrelated.toString(),rows.getJSONObject(1).toString());
        AssetSaleHistory.History h=AssetSaleHistory.history(actual);assertTrue(h.legacyUndetailed());assertEquals(2d,h.before.soldAmount,0d);
        assertEquals(2,h.records.size());assertEquals(S2,h.byDate().get(0).actual);assertEquals(S1,h.byDate().get(1).actual);
        NexaStore.AssetEntry latest=NexaStore.assets(c).get(0);assertEquals(S2,latest.lastSaleDate);assertEquals(5d,latest.amount,0d);assertEquals(5d,latest.soldAmount,0d);
        String before=NexaStore.assetSalesRaw(c);
        for(String invalid:new String[]{"-1","1e3","1000","١٫٢٣٤٥٦٧٨٩٠١٢٣٤٥٦٧٨٩"}){
            try{AssetSaleHistory.plan(before,sold.id,invalid,"1600",S1,NOW);fail("invalid accepted");}catch(IllegalArgumentException expected){}
        }
        for(long time:new long[]{BUY-1,NOW+1}){
            try{AssetSaleHistory.plan(before,sold.id,"1","1600",time,NOW);fail("date accepted");}catch(IllegalArgumentException expected){}
        }
        assertEquals(before,NexaStore.assetSalesRaw(c));
        // A stale generic legacy update must not drop recorded details.
        assertFalse(NexaStore.saveAssets(c,Arrays.asList(sold,other)));assertEquals(before,NexaStore.assetSalesRaw(c));
        sold.alertTarget=123;assertFalse(NexaStore.updateAsset(c,sold));assertEquals(before,NexaStore.assetSalesRaw(c));
        // A fresh snapshot still saves ordinary alert edits without losing detailed sale rows.
        NexaStore.AssetEntry fresh=NexaStore.assets(c).get(0);fresh.alertTarget=345;
        assertTrue(NexaStore.updateAsset(c,fresh));
        assertEquals(345d,NexaStore.assets(c).get(0).alertTarget,0d);
        assertEquals(2,AssetSaleHistory.validateAll(NexaStore.assetSalesRaw(c)));
        before=NexaStore.assetSalesRaw(c);
        AssetSaleHistory.Plan full=AssetSaleHistory.plan(before,sold.id,"5","2000",S2,NOW+2);
        assertTrue(NexaStore.commitAssetSale(c,full,SecurityGate.token()));assertEquals(0d,NexaStore.assets(c).get(0).amount,0d);
        assertEquals(3,AssetSaleHistory.validateAll(NexaStore.assetSalesRaw(c)));
    }
    @Test public void encryptedRoundTripAndLegacyRestoreFailsClosed()throws Exception{
        NexaStore.AssetEntry lot=lot("صندوق واحدی");
        NexaStore.saveAssets(c,Collections.singletonList(lot));
        String legacyPlain=NexaStore.exportJson(c),raw=NexaStore.assetSalesRaw(c);
        assertTrue(NexaStore.commitAssetSale(c,AssetSaleHistory.plan(raw,lot.id,"1","1550",S1,NOW),SecurityGate.token()));
        String detail=NexaStore.assetSalesRaw(c),sealed=PortableBackupUtil.seal(NexaStore.exportJson(c),PASS);
        assertTrue(PilotTransfer.reviewGeneral(c,sealed,PASS,SecurityGate.token()).apply(c));
        assertEquals(detail,NexaStore.assetSalesRaw(c));
        try{PilotTransfer.reviewGeneral(c,legacyPlain,null,SecurityGate.token());fail("legacy restore accepted");}
        catch(AssetSaleHistory.RestoreConflict expected){}
        assertEquals(detail,NexaStore.assetSalesRaw(c));
        JSONObject omit=new JSONObject(legacyPlain);omit.getJSONObject("nexa").remove("assets");
        try{PilotTransfer.reviewGeneral(c,omit.toString(),null,SecurityGate.token());fail("omission accepted");}
        catch(AssetSaleHistory.RestoreConflict expected){}
        assertEquals(detail,NexaStore.assetSalesRaw(c));
        JSONArray broken=new JSONArray(detail);broken.getJSONObject(0).put("amount",3);
        try{AssetSaleHistory.validateAll(broken.toString());fail("tampered aggregate");}catch(IllegalArgumentException expected){}
        String destinationPrefix=prefix+"fresh_";
        Context fresh=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(destinationPrefix+name,mode);}};
        try{assertTrue(PilotTransfer.reviewGeneral(fresh,sealed,PASS,SecurityGate.token()).apply(fresh));assertEquals(detail,NexaStore.assetSalesRaw(fresh));}
        finally{for(String store:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE,HomeUndo.STORE})base.deleteSharedPreferences(destinationPrefix+store);}
    }
}
