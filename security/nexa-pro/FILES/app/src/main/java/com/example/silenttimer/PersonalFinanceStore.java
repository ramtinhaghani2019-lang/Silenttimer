package com.example.silenttimer;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** One validated JSON value, atomically committed; no writes to the legacy ledger or assets. */
final class PersonalFinanceStore {
    static final String KEY="personal_finance_rial_v1";
    private PersonalFinanceStore(){}
    static String empty() {return "{\"v\":1,\"accounts\":[],\"categories\":[],\"entries\":[],\"budgets\":{}}";}
    static PersonalFinance.Book load(Context c)throws Exception {synchronized(NexaStore.class){return decode(c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE).getString(KEY,empty()));}}
    interface Change {void apply(PersonalFinance.Book book);}
    static void update(Context c,Change change)throws Exception {synchronized(NexaStore.class){SharedPreferences p=c.getSharedPreferences("nexa_store",Context.MODE_PRIVATE);PersonalFinance.Book b=decode(p.getString(KEY,empty()));change.apply(b);String raw=encode(b);decode(raw);if(!p.edit().putString(KEY,raw).commit())throw new IllegalStateException("ذخیره انجام نشد.");}}
    private static long integer(JSONObject o,String k)throws Exception{Object a=o.get(k);if(!(a instanceof Integer||a instanceof Long))throw new IllegalArgumentException("مقدار صحیح لازم است.");return ((Number)a).longValue();}
    private static String string(JSONObject o,String k)throws Exception{Object a=o.get(k);if(!(a instanceof String))throw new IllegalArgumentException("متن نامعتبر است.");return (String)a;}
    static PersonalFinance.Book decode(String raw)throws Exception{
        if(raw==null||raw.length()>VaultBackupUtil.MAX_FILE_CHARS)throw new IllegalArgumentException("حجم دفتر نامعتبر است.");JSONObject o=new JSONObject(raw);if(integer(o,"v")!=1)throw new IllegalArgumentException("نسخه دفتر پشتیبانی نمی‌شود.");
        PersonalFinance.Book b=new PersonalFinance.Book();for(boolean account:new boolean[]{true,false}){JSONArray a=o.getJSONArray(account?"accounts":"categories");if(a.length()>PersonalFinance.MAX_NAMES)throw new IllegalArgumentException("تعداد بیش از ظرفیت است.");for(int i=0;i<a.length();i++){JSONObject n=a.getJSONObject(i);b.addName(account,string(n,"id"),string(n,"name"));}}
        JSONArray es=o.getJSONArray("entries");if(es.length()>PersonalFinance.MAX_ROWS)throw new IllegalArgumentException("تعداد بیش از ظرفیت است.");Set<String> ids=new HashSet<>();for(int i=0;i<es.length();i++){JSONObject e=es.getJSONObject(i);String id=string(e,"id");if(!ids.add(id))throw new IllegalArgumentException("شناسه تکراری است.");b.put(new PersonalFinance.Entry(id,string(e,"account"),string(e,"category"),string(e,"kind"),integer(e,"rial"),integer(e,"when"),string(e,"note")));}
        JSONObject budgets=o.getJSONObject("budgets");if(budgets.length()>PersonalFinance.MAX_BUDGETS)throw new IllegalArgumentException("تعداد بیش از ظرفیت است.");Iterator<String> it=budgets.keys();while(it.hasNext()){String k=it.next();b.setBudget(k,integer(budgets,k));}return b;
    }
    static String encode(PersonalFinance.Book b)throws Exception{JSONObject o=new JSONObject();o.put("v",1);for(boolean account:new boolean[]{true,false}){JSONArray a=new JSONArray();for(PersonalFinance.Named n:b.names(account)){JSONObject x=new JSONObject();x.put("id",n.id);x.put("name",n.name);a.put(x);}o.put(account?"accounts":"categories",a);}JSONArray es=new JSONArray();for(PersonalFinance.Entry e:b.entries){JSONObject x=new JSONObject();x.put("id",e.id);x.put("account",e.account);x.put("category",e.category);x.put("kind",e.kind);x.put("rial",e.rial);x.put("when",e.when);x.put("note",e.note);es.put(x);}o.put("entries",es);JSONObject bs=new JSONObject();for(Map.Entry<String,Long> x:b.budgets.entrySet())bs.put(x.getKey(),x.getValue());o.put("budgets",bs);return o.toString();}
}
