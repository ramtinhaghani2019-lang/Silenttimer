package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Reviewed data recovery of the legacy debt/credit ledger only.
 * Never changes the independent rial ledger, existing records or reminders.
 * Unknown identities, conflicts, possible duplicates and unsafe balances fail closed. */
final class LedgerRecoveryPlan {
    private String beforeParties,beforeEntries;
    private List<JSONObject> parties,entries;
    final boolean plaintext;
    private final long token;
    private LedgerRecoveryPlan(String p,String e,List<JSONObject> ps,List<JSONObject> es,long token,boolean plaintext){
        beforeParties=p;beforeEntries=e;parties=ps;entries=es;this.token=token;this.plaintext=plaintext;
    }
    private static JSONArray parse(Object raw)throws Exception{
        if(raw==null)return new JSONArray();
        if(!(raw instanceof String))throw new IllegalArgumentException("Invalid stored rows");
        return new JSONArray((String)raw);
    }
    private static String text(JSONObject row,String key){
        Object v=row.opt(key);return v instanceof String?(String)v:"";
    }
    private static String id(JSONObject o){
        String s=text(o,"id");return s.trim().isEmpty()||s.length()>128?"":s;
    }
    private static Map<String,List<JSONObject>> index(JSONArray a)throws Exception{
        Map<String,List<JSONObject>> out=new HashMap<>();
        for(int i=0;i<a.length();i++){
            JSONObject row=a.getJSONObject(i);String k=id(row);
            if(!out.containsKey(k))out.put(k,new ArrayList<>());out.get(k).add(row);
        }
        return out;
    }
    private static JSONObject unique(Map<String,List<JSONObject>> map,String key){
        List<JSONObject> rows=map.get(key);return !key.isEmpty()&&rows!=null&&rows.size()==1?rows.get(0):null;
    }
    private static String norm(String x){return SearchQueryPolicy.normalize(x);}
    private static boolean partyValid(JSONObject row){
        return row!=null&&!id(row).isEmpty()&&!norm(text(row,"name")).isEmpty()&&
                (!row.has("phone")||row.opt("phone") instanceof String)&&(!row.has("note")||row.opt("note") instanceof String);
    }
    private static boolean samePartyIdentity(JSONObject x,JSONObject y){
        return partyValid(x)&&partyValid(y)&&norm(text(x,"name")).equals(norm(text(y,"name")))&&norm(text(x,"phone")).equals(norm(text(y,"phone")));
    }
    private static boolean possiblePartyDuplicate(JSONObject a,JSONObject b){
        if(!partyValid(a)||!partyValid(b))return false;
        String an=norm(text(a,"name")),bn=norm(text(b,"name")),ap=norm(text(a,"phone")),bp=norm(text(b,"phone"));
        return an.equals(bn)||(!ap.isEmpty()&&ap.equals(bp));
    }
    private static boolean integer(Object v){return v instanceof Integer||v instanceof Long;}
    private static long n(JSONObject o,String key){Object x=o.opt(key);return integer(x)?((Number)x).longValue():Long.MIN_VALUE;}
    private static boolean entryValid(JSONObject row){
        if(row==null||id(row).isEmpty()||text(row,"party").isEmpty()||n(row,"amount")<=0||n(row,"date")<=0)return false;
        String kind=text(row,"kind");if(!("DEBT".equals(kind)||"CREDIT".equals(kind)||"PAYMENT".equals(kind)||"RECEIPT".equals(kind)))return false;
        if(row.has("due")&&n(row,"due")<0)return false;
        return (!row.has("note")||row.opt("note") instanceof String)&&(!row.has("dueRecurrence")||row.opt("dueRecurrence") instanceof String);
    }
    private static boolean sameTransaction(JSONObject a,JSONObject b){
        return text(a,"party").equals(text(b,"party"))&&n(a,"amount")==n(b,"amount")&&n(a,"date")==n(b,"date")&&
            text(a,"kind").equals(text(b,"kind")); // Different notes do not prove distinct transactions.
    }
    private static boolean withinLong(BigInteger n){
        return n.compareTo(BigInteger.valueOf(Long.MIN_VALUE))>=0&&n.compareTo(BigInteger.valueOf(Long.MAX_VALUE))<=0;
    }
    /** The app's legacy account arithmetic uses signed long; reject any added
     * account whose old/new chronological running balance or absolute turnover could overflow. */
    private static boolean safeTurnover(List<JSONObject> list){
        BigInteger sum=BigInteger.ZERO;
        for(JSONObject row:list){
            if(!entryValid(row))return false;
            sum=sum.add(BigInteger.valueOf(n(row,"amount")));
            if(!withinLong(sum))return false;
        }
        return true;
    }
    static LedgerRecoveryPlan prepare(Object sourceParties,Object sourceEntries,String beforeParties,String beforeEntries,long token,boolean plaintext)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        JSONArray sp=parse(sourceParties),se=parse(sourceEntries),dp=parse(beforeParties),de=parse(beforeEntries);
        Map<String,List<JSONObject>> si=index(sp),di=index(dp),sei=index(se),dei=index(de);
        List<JSONObject> newParties=new ArrayList<>(),newEntries=new ArrayList<>();
        Set<String> approvedParties=new HashSet<>();
        for(int i=0;i<sp.length();i++){
            JSONObject row=sp.getJSONObject(i);String key=id(row);
            if(unique(si,key)==null||!partyValid(row))continue;
            JSONObject current=unique(di,key);
            if(di.containsKey(key)){
                if(current!=null&&samePartyIdentity(row,current))approvedParties.add(key);
                continue;
            }
            boolean duplicate=false;
            for(int j=0;j<sp.length();j++)if(j!=i&&possiblePartyDuplicate(row,sp.getJSONObject(j)))duplicate=true;
            for(int j=0;j<dp.length();j++)if(possiblePartyDuplicate(row,dp.getJSONObject(j)))duplicate=true;
            for(int j=0;j<de.length();j++)if(key.equals(text(de.getJSONObject(j),"party")))duplicate=true;
            if(duplicate)continue;
            newParties.add(new JSONObject(row.toString()));approvedParties.add(key);
        }
        for(int i=0;i<se.length();i++){
            JSONObject row=se.getJSONObject(i);String key=id(row),party=text(row,"party");
            if(unique(sei,key)==null||dei.containsKey(key)||!entryValid(row)||!approvedParties.contains(party))continue;
            boolean duplicate=false;
            for(int j=0;j<de.length();j++)if(sameTransaction(row,de.getJSONObject(j)))duplicate=true;
            for(int j=0;j<se.length();j++)if(j!=i&&sameTransaction(row,se.getJSONObject(j)))duplicate=true;
            if(!duplicate)newEntries.add(new JSONObject(row.toString()));
        }
        // Per-account strict validation, without converting monetary units or mutating any data.
        Map<String,List<JSONObject>> balances=new HashMap<>();
        for(int i=0;i<de.length();i++){JSONObject row=de.getJSONObject(i);String key=text(row,"party");if(!balances.containsKey(key))balances.put(key,new ArrayList<>());balances.get(key).add(row);}
        for(JSONObject row:newEntries){String key=text(row,"party");if(!balances.containsKey(key))balances.put(key,new ArrayList<>());balances.get(key).add(row);}
        Set<String> unsafe=new HashSet<>();for(Map.Entry<String,List<JSONObject>> x:balances.entrySet())if(!safeTurnover(x.getValue()))unsafe.add(x.getKey());
        newEntries.removeIf(row->unsafe.contains(text(row,"party")));
        // If a newly-added party would have unsafe entries, retain neither proposed party nor entries.
        newParties.removeIf(row->unsafe.contains(id(row)));
        List<JSONObject> allTotals=new ArrayList<>();
        for(int i=0;i<de.length();i++)allTotals.add(de.getJSONObject(i));
        allTotals.addAll(newEntries);
        if(!safeTurnover(allTotals)){newEntries.clear();newParties.clear();}
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return new LedgerRecoveryPlan(beforeParties,beforeEntries,newParties,newEntries,token,plaintext);
    }
    synchronized int partyCount(){return parties==null?0:parties.size();}
    synchronized int entryCount(){return entries==null?0:entries.size();}
    synchronized void discard(){beforeParties=null;beforeEntries=null;parties=null;entries=null;}
    synchronized int apply(Context c){
        if(parties==null||entries==null||partyCount()+entryCount()==0)return -1;
        try{
            synchronized(NexaStore.class){
                if(!SecurityGate.matches(token))return -1;
                SharedPreferences p=NexaStore.portableStore(c,0);
                if(!Objects.equals(beforeParties,p.getString("ledger_parties",null))||!Objects.equals(beforeEntries,p.getString("ledger_entries",null)))return -1;
                Map<String,Object> changes=new HashMap<>();
                if(!parties.isEmpty()){
                    JSONArray result=parse(beforeParties);for(JSONObject row:parties)result.put(row);String raw=result.toString();
                    if(raw.length()>VaultBackupUtil.MAX_FILE_CHARS)return -1;changes.put("ledger_parties",raw);
                }
                if(!entries.isEmpty()){
                    JSONArray result=parse(beforeEntries);for(JSONObject row:entries)result.put(row);String raw=result.toString();
                    if(raw.length()>VaultBackupUtil.MAX_FILE_CHARS)return -1;changes.put("ledger_entries",raw);
                }
                if(!SecurityGate.matches(token)||!NexaStore.commitChanges(p,changes))return -1;
                return partyCount()+entryCount();
            }
        }catch(Exception e){return -1;}
        finally{discard();}
    }
}
