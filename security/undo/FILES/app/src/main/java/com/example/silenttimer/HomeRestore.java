package com.example.silenttimer;

import android.content.Context;
import java.util.*;
import org.json.JSONObject;

/** Single-use selection. No general records or passwords retained after preview. */
final class HomeRestore {
    static final int ORDER=1,MODE=2,TIMES=4,ALL=7;
    static final class Missing extends Exception {}
    private final long token;
    private final Map<String,?> beforeLayout,beforeSchedule;
    private HomeTransfer incoming;
    final String[] options;
    private HomeRestore(Context c,long session,HomeTransfer home){
        token=session;incoming=home;
        beforeLayout=snapshot(c,3);beforeSchedule=snapshot(c,4);
        String title="";
        for(HomePresets.Mode mode:HomePresets.Mode.values())if(mode.id.equals(home.layout.get(HomePresets.KEY)))title=mode.title;
        String rows=(String)home.schedule.get("rows");
        int count=0,on=0;
        if(!rows.isEmpty())for(String row:rows.split(";")){count++;if(row.endsWith(",1"))on++;}
        HomeLayout h=new HomeLayout((String)home.layout.get("cards"),(String)home.layout.get("links"));
        options=new String[]{"چیدمان من • "+(h.cards.ids.size()-h.cards.hidden.size())+" کارت و "+(h.links.ids.size()-h.links.hidden.size())+" میان‌بر",
            "قالب دستی • "+title,"زمان‌بندی • "+on+" بازه روشن از "+count};
    }
    static HomeRestore review(Context c,String raw,String pass,long token)throws Exception{
        if(!SecurityGate.matches(token)||!PortableBackupUtil.encrypted(raw))throw new IllegalArgumentException();
        JSONObject root=new JSONObject(PortableBackupUtil.open(raw,pass));
        HomeTransfer home=HomeTransfer.read(root);
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        if(home==null)throw new Missing();
        return new HomeRestore(c,token,home);
    }
    private static Map<String,?> snapshot(Context c,int i){
        return PortableBackupPolicy.portable(i,NexaStore.portableStore(c,i).getAll());
    }
    synchronized void discard(){incoming=null;}
    synchronized boolean apply(Context c,int mask){
        HomeTransfer h=incoming;discard();
        if(h==null||mask<1||mask>ALL||!SecurityGate.matches(token))return false;
        synchronized(NexaStore.class){
            if(RestoreJournal.file(c).exists())return false;
            boolean layout=(mask&(ORDER|MODE))!=0,times=(mask&TIMES)!=0;
            if(layout&&!beforeLayout.equals(snapshot(c,3)))return false;
            if(times&&!beforeSchedule.equals(snapshot(c,4)))return false;
            Map<String,Object> changes=new HashMap<>(beforeLayout);
            if((mask&ORDER)!=0){
                changes.put("cards",h.layout.get("cards"));
                changes.put("links",h.layout.get("links"));
            }
            if((mask&MODE)!=0)changes.put(HomePresets.KEY,h.layout.get(HomePresets.KEY));
            try{
                if(!SecurityGate.matches(token))return false;
                RestoreJournal.prepareHome(c,layout?beforeLayout:null,times?beforeSchedule:null);
                if(!SecurityGate.matches(token))throw new IllegalStateException();
                if(layout&&!NexaStore.replacePortablePrefs(NexaStore.portableStore(c,3),3,changes))throw new IllegalStateException();
                if(times&&!NexaStore.replacePortablePrefs(NexaStore.portableStore(c,4),4,h.schedule))throw new IllegalStateException();
                if(!SecurityGate.matches(token))throw new IllegalStateException();
                HomeUndo.record(c,mask,beforeLayout,beforeSchedule);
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
