package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import org.json.*;
import org.junit.*;
import static org.junit.Assert.*;
import java.util.UUID;

public class PersonalFinanceTest {
    private Context base,src,dst;private String prefix;
    private Context side(String tag){return new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String n,int mode){return base.getSharedPreferences(prefix+tag+n,mode);}};}
    @Before public void setup(){base=ApplicationProvider.getApplicationContext();prefix="pf_"+UUID.randomUUID()+"_";src=side("s");dst=side("d");SecurityGate.unlock();}
    @After public void cleanup(){SecurityGate.lock();for(String tag:new String[]{"s","d"})for(String name:new String[]{"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE})base.deleteSharedPreferences(prefix+tag+name);}
    private void seed(Context c,long money)throws Exception{PersonalFinanceStore.update(c,b->{b.addName(true,"a","حساب");b.addName(false,"c","دسته");b.put(new PersonalFinance.Entry("e","a","c",PersonalFinance.EXPENSE,money,PersianDateUtil.toMillis(1405,10,5,12,0),"آزمایشی"));b.setBudget("1405/10",1000000);});}
    @Test public void persistAndEdit()throws Exception{
        SharedPreferences p=src.getSharedPreferences("nexa_store",0);String legacy="[{\"id\":\"legacy\",\"amount\":123}]";p.edit().putString("ledger_entries",legacy).putString("assets",legacy).commit();assertTrue(PersonalFinanceStore.load(src).entries.isEmpty());assertFalse(p.contains(PersonalFinanceStore.KEY));seed(src,300001L);PersonalFinanceStore.update(src,b->{b.put(new PersonalFinance.Entry("e","a","c",PersonalFinance.INCOME,400001,1,"new"));});PersonalFinance.Book b=PersonalFinanceStore.load(src);assertEquals(1,b.entries.size());assertEquals(400001,b.entries.get(0).rial);assertEquals(legacy,p.getString("ledger_entries",""));assertEquals(legacy,p.getString("assets",""));
    }
    @Test public void encryptedBackupAndLegacyRetention()throws Exception{
        seed(src,300001);seed(dst,100001);String sealed=PortableBackupUtil.exportEncrypted(src,"synthetic-finance-only");assertTrue(PortableBackupUtil.restore(dst,sealed,"synthetic-finance-only",false));assertEquals(300001,PersonalFinanceStore.load(dst).entries.get(0).rial);
        JSONObject older=new JSONObject(NexaStore.exportJson(src));older.getJSONObject("nexa").remove(PersonalFinanceStore.KEY);assertTrue(NexaStore.importJson(dst,older.toString()));assertEquals(300001,PersonalFinanceStore.load(dst).entries.get(0).rial);
        JSONObject newer=new JSONObject(NexaStore.exportJson(src));newer.getJSONObject("nexa").put(PersonalFinanceStore.KEY,PersonalFinanceStore.empty());assertTrue(NexaStore.importJson(dst,newer.toString()));assertTrue(PersonalFinanceStore.load(dst).entries.isEmpty());
    }
    @Test public void categorySuggestionIsReadOnly()throws Exception{
        seed(src,300001L);
        SharedPreferences prefs=src.getSharedPreferences("nexa_store",0);
        String stored=prefs.getString(PersonalFinanceStore.KEY,"");
        PersonalFinance.Book b=PersonalFinanceStore.load(src);
        FinanceCategorySuggestion.Hint h=FinanceCategorySuggestion.find(b,"a",PersonalFinance.EXPENSE,"ازمایشی",null);
        assertNotNull(h);assertTrue(h.fromHistory);assertEquals("c",h.categoryId);
        assertNull(FinanceCategorySuggestion.find(b,"a",PersonalFinance.EXPENSE,"ازمایشی","e"));
        assertEquals(stored,prefs.getString(PersonalFinanceStore.KEY,""));
        assertEquals(300001L,PersonalFinanceStore.load(src).entries.get(0).rial);
    }
    @Test public void rejectsMalformedBeforeRestore()throws Exception{
        seed(src,300001);seed(dst,100001);JSONObject raw=new JSONObject(NexaStore.exportJson(src)),p=raw.getJSONObject("nexa");JSONObject state=new JSONObject(p.getString(PersonalFinanceStore.KEY));JSONArray es=state.getJSONArray("entries");es.getJSONObject(0).put("rial",1.5d);p.put(PersonalFinanceStore.KEY,state.toString());assertFalse(NexaStore.importJson(dst,raw.toString()));assertEquals(100001,PersonalFinanceStore.load(dst).entries.get(0).rial);
        state=new JSONObject(NexaStore.exportJson(src)).getJSONObject("nexa");JSONObject duplicate=new JSONObject(state.getString(PersonalFinanceStore.KEY));JSONArray rows=duplicate.getJSONArray("entries");rows.put(rows.getJSONObject(0));try{PersonalFinanceStore.decode(duplicate.toString());fail();}catch(IllegalArgumentException expected){}
    }
}
