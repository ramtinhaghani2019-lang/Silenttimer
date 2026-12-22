package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.*;

/** One local checkpoint, limited to home keys actually changed by the most recent restore. */
final class HomeUndo {
    static final String STORE="nexa_home_undo_v1";
    private static final String[] KEYS={"cards","links","active_preset","rows","manual"};
    private static final int[] MASK={1,1,2,4,4};
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(STORE,0);}
    static String packed(Context c){return prefs(c).getString("checkpoint","");}
    static void store(Context c,String value)throws Exception{
        SharedPreferences.Editor e=prefs(c).edit();
        if(value.isEmpty())e.remove("checkpoint");else e.putString("checkpoint",value);
        if(!e.commit())throw new java.io.IOException("Home checkpoint unavailable");
    }
    private static int section(int i){return i<3?3:4;}
    private static Object value(Map<String,?> map,String key){
        Object v=map.get(key);
        if(v==null)return JSONObject.NULL;
        if(!(v instanceof String))throw new IllegalArgumentException();
        return v;
    }
    static void record(Context c,int mask,Map<String,?> layout,Map<String,?> times)throws Exception{
        JSONObject prior=new JSONObject(),after=new JSONObject();
        int changed=0;
        for(int i=0;i<KEYS.length;i++)if((mask&MASK[i])!=0){
            String key=KEYS[i];
            Object a=value(i<3?layout:times,key);
            Object b=value(NexaStore.portableStore(c,section(i)).getAll(),key);
            prior.put(key,a);after.put(key,b);
            if(!a.equals(b))changed|=MASK[i];
        }
        if(changed==0)return;
        JSONObject data=new JSONObject().put("v",1).put("mask",changed).put("before",prior).put("after",after);
        store(c,RestoreJournal.sealHome(data.toString()));
    }
    static int available(Context c){
        synchronized(NexaStore.class){
            if(RestoreJournal.file(c).exists())return 0;
            try{return new Plan(c).mask;}catch(Exception e){return 0;}
        }
    }
    private static final class Plan {
        final int mask;
        final Map<String,?> layout,times;
        final Map<String,Object> nextLayout,nextTimes;
        Plan(Context c)throws Exception{
            String encoded=packed(c);
            if(encoded.isEmpty())throw new IllegalStateException();
            JSONObject data=new JSONObject(RestoreJournal.openHome(encoded));
            mask=data.getInt("mask");
            if(mask<1||mask>7||data.getInt("v")!=1)throw new IllegalArgumentException();
            JSONObject before=data.getJSONObject("before"),after=data.getJSONObject("after");
            layout=PortableBackupPolicy.portable(3,NexaStore.portableStore(c,3).getAll());
            times=PortableBackupPolicy.portable(4,NexaStore.portableStore(c,4).getAll());
            nextLayout=new HashMap<>(layout);nextTimes=new HashMap<>(times);
            for(int i=0;i<KEYS.length;i++)if((mask&MASK[i])!=0){
                String k=KEYS[i];
                Map<String,Object> target=i<3?nextLayout:nextTimes;
                if(!value(target,k).equals(after.get(k)))throw new IllegalStateException();
                Object old=before.get(k);
                if(old==JSONObject.NULL)target.remove(k);
                else if(old instanceof String)target.put(k,old);
                else throw new IllegalArgumentException();
            }
        }
    }
    static boolean apply(Context c,long token){
        synchronized(NexaStore.class){
            if(!SecurityGate.matches(token)||RestoreJournal.file(c).exists())return false;
            final Plan plan;
            try{plan=new Plan(c);}catch(Exception e){return false;}
            boolean layout=(plan.mask&3)!=0,times=(plan.mask&4)!=0;
            try{
                RestoreJournal.prepareHome(c,layout?plan.layout:null,times?plan.times:null);
                if(!SecurityGate.matches(token))throw new IllegalStateException();
                if(layout&&!NexaStore.replacePortablePrefs(NexaStore.portableStore(c,3),3,plan.nextLayout))throw new IllegalStateException();
                if(times&&!NexaStore.replacePortablePrefs(NexaStore.portableStore(c,4),4,plan.nextTimes))throw new IllegalStateException();
                store(c,"");
                if(!SecurityGate.matches(token))throw new IllegalStateException();
                RestoreJournal.complete(c);
                return true;
            }catch(Exception e){
                if(!RestoreJournal.recover(c))SecurityGate.lock();
                return false;
            }
        }
    }
}
