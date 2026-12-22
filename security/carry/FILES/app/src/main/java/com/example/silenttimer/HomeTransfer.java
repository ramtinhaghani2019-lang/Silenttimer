package com.example.silenttimer;

import android.content.Context;
import java.util.*;
import org.json.JSONObject;

/** Optional home section of the general backup. Never copy transient manual overrides. */
final class HomeTransfer {
    static final String KEY="home";
    final Map<String,Object> layout=new HashMap<>(),schedule=new HashMap<>();
    final String summary;
    private static String text(JSONObject o,String key,int limit)throws Exception{
        Object value=o.get(key);
        if(!(value instanceof String)||((String)value).length()>limit)throw new IllegalArgumentException();
        return (String)value;
    }
    static JSONObject export(Context c)throws Exception{
        HomeLayout h=HomeLayout.load(c);
        HomeSchedule s=HomeSchedule.load(c);
        List<String> rows=new ArrayList<>();
        for(HomeSchedule.Rule rule:s.rules)rows.add(rule.encode());
        JSONObject json=new JSONObject().put("version",1).put("cards",h.cards.encode())
            .put("links",h.links.encode()).put("mode",HomePresets.active(c).id)
            .put("rows",android.text.TextUtils.join(";",rows));
        new HomeTransfer(json);
        return json;
    }
    static HomeTransfer read(JSONObject root)throws Exception{
        if(!root.has(KEY))return null;
        if(!Integer.valueOf(2).equals(root.get("schema"))||!root.has("annual_occasions"))
            throw new IllegalArgumentException();
        return new HomeTransfer(root.getJSONObject(KEY));
    }
    private HomeTransfer(JSONObject o)throws Exception{
        if(o.length()!=5||!Integer.valueOf(1).equals(o.get("version")))throw new IllegalArgumentException();
        String cards=text(o,"cards",512),links=text(o,"links",1024),mode=text(o,"mode",40);
        HomeLayout h=new HomeLayout(cards,links);
        if(!cards.equals(h.cards.encode())||!links.equals(h.links.encode()))throw new IllegalArgumentException();
        HomePresets.Mode selected=null;
        for(HomePresets.Mode m:HomePresets.Mode.values())if(m.id.equals(mode))selected=m;
        if(selected==null)throw new IllegalArgumentException();
        String rows=text(o,"rows",65536);
        HomeSchedule s=new HomeSchedule();
        int active=0;
        if(!rows.isEmpty())for(String raw:rows.split(";",-1)){
            HomeSchedule.Rule r=HomeSchedule.Rule.parse(raw);
            if(r==null||!r.valid()||!raw.equals(r.encode()))throw new IllegalArgumentException();
            if(r.on)active++;
            s.rules.add(r);
        }
        if(s.error()!=null)throw new IllegalArgumentException();
        layout.put("cards",cards);layout.put("links",links);layout.put(HomePresets.KEY,mode);
        schedule.put("rows",rows);
        summary="چیدمان و میان‌برهای مقصد جایگزین می‌شوند. قالب دستی «"+selected.title+"»، بازه‌های فعال "+active+" از "+s.rules.size()+" بر اساس ساعت گوشی مقصد.";
    }
}
