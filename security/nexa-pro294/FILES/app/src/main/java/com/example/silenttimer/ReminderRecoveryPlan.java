package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Explicit data-only addition of missing, ordinary reminder identities.
 * Existing rows are untouched; added rows are paused, never scheduled.
 * No general restore, credentials, permissions, settings, or other stores. */
final class ReminderRecoveryPlan {
    private String before;
    private List<JSONObject> additions;
    private final long token;
    final boolean plaintext;
    private ReminderRecoveryPlan(String before,List<JSONObject> additions,long token,boolean plaintext){
        this.before=before;this.additions=additions;this.token=token;this.plaintext=plaintext;
    }
    private static String id(JSONObject o){
        Object v=o.opt("id");if(!(v instanceof String))return "";
        String s=(String)v;return s.trim().isEmpty()||s.length()>128?"":s;
    }
    private static JSONArray parse(Object raw)throws Exception{
        if(raw==null)return new JSONArray();
        if(!(raw instanceof String))throw new IllegalArgumentException("Invalid stored rows");
        return new JSONArray((String)raw);
    }
    private static boolean eligible(JSONObject row){
        Object title=row.opt("title"),when=row.opt("when"),source=row.opt("sourceKey");
        if(!(title instanceof String)||((String)title).trim().isEmpty())return false;
        if(!(when instanceof Integer||when instanceof Long)||((Number)when).longValue()<=0)return false;
        if(source!=null&&(!(source instanceof String)||!((String)source).isEmpty()))return false;
        for(String key:new String[]{"active","done"})if(row.has(key)&&!(row.opt(key) instanceof Boolean))return false;
        for(String key:new String[]{"category","icon","note","recurrence","offsets","completedDueDates","customSoundUri","doctorName","doctorFileNumber","doctorCenter","doctorPhone","doctorAddress"})
            if(row.has(key)&&!(row.opt(key) instanceof String))return false;
        if(row.has("repeat")&&!(row.opt("repeat") instanceof Integer))return false;
        // An explicitly paused record can be reviewed and enabled by the owner later.
        return true;
    }
    static ReminderRecoveryPlan prepare(Object source,String before,long token,boolean plaintext)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        JSONArray incoming=parse(source),current=parse(before);
        Map<String,Integer> counts=new HashMap<>();Set<String> existing=new HashSet<>();
        for(int i=0;i<incoming.length();i++){String k=id(incoming.getJSONObject(i));counts.put(k,counts.getOrDefault(k,0)+1);}
        for(int i=0;i<current.length();i++)existing.add(id(current.getJSONObject(i)));
        List<JSONObject> chosen=new ArrayList<>();
        for(int i=0;i<incoming.length();i++){
            JSONObject row=incoming.getJSONObject(i);String k=id(row);
            if(k.isEmpty()||counts.get(k)!=1||existing.contains(k)||!eligible(row))continue;
            JSONObject copy=new JSONObject(row.toString());copy.put("active",false);chosen.add(copy);
        }
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return new ReminderRecoveryPlan(before,chosen,token,plaintext);
    }
    synchronized int count(){return additions==null?0:additions.size();}
    synchronized void discard(){before=null;additions=null;}
    /** User explicitly confirms after inspection. Single-key atomic commit. Stale/expired plan fails. */
    synchronized int apply(Context c){
        if(additions==null||additions.isEmpty())return -1;
        try{
            synchronized(NexaStore.class){
                if(!SecurityGate.matches(token))return -1;
                SharedPreferences p=NexaStore.portableStore(c,0);
                if(!Objects.equals(before,p.getString("reminders",null)))return -1;
                JSONArray merged=parse(before);
                for(JSONObject row:additions)merged.put(row);
                String raw=merged.toString();
                if(raw.length()>VaultBackupUtil.MAX_FILE_CHARS||!SecurityGate.matches(token))return -1;
                int added=additions.size();
                if(!NexaStore.commitChanges(p,Collections.singletonMap("reminders",raw)))return -1;
                return added;
            }
        }catch(Exception e){return -1;}
        finally{discard();}
    }
}
