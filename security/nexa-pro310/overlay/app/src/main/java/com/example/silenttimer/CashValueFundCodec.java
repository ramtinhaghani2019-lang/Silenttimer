package com.example.silenttimer;

import org.json.*;
import java.util.*;

final class CashValueFundCodec {
    static final String KEY="cash_value_funds_v1";
    private static final int MAX_CHARS=1000000;
    static String validate(Object raw)throws JSONException{
        if(!(raw instanceof String))throw new IllegalArgumentException("fund format");
        decode((String)raw);return (String)raw;
    }
    static List<CashValueFund> decode(String raw)throws JSONException{
        if(raw==null)throw new IllegalArgumentException("missing payload");
        if(raw.length()>MAX_CHARS)throw new IllegalArgumentException("fund size");
        JSONTokener tokener=new JSONTokener(raw);
        Object data=tokener.nextValue();
        if(!(data instanceof JSONArray)||tokener.nextClean()!=0)throw new IllegalArgumentException("fund data");
        JSONArray arr=(JSONArray)data;
        if(!arr.toString().equals(raw))throw new IllegalArgumentException("noncanonical payload");
        if(arr.length()>1000)throw new IllegalArgumentException("fund count");
        List<CashValueFund> result=new ArrayList<>();Set<String> ids=new HashSet<>(),eventIds=new HashSet<>();
        for(int i=0;i<arr.length();i++){
            JSONObject row=arr.getJSONObject(i);keys(row,"v","id","name","events");
            Object version=row.get("v");
            if(!(version instanceof Integer)||((Integer)version)!=1)throw new IllegalArgumentException("fund version");
            String id=str(row,"id");
            if(!ids.add(id))throw new IllegalArgumentException("fund duplicate");
            JSONArray history=row.getJSONArray("events");
            if(history.length()>10000)throw new IllegalArgumentException("event count");
            List<CashValueFund.Event> events=new ArrayList<>();
            for(int j=0;j<history.length();j++){
                JSONObject e=history.getJSONObject(j);keys(e,"id","kind","time","amountRial","valueRial");
                String eid=str(e,"id");
                if(!eventIds.add(eid))throw new IllegalArgumentException("duplicate event");
                events.add(new CashValueFund.Event(eid,CashValueFund.Kind.valueOf(str(e,"kind")),number(e,"time"),number(e,"amountRial"),number(e,"valueRial")));
            }
            result.add(new CashValueFund(id,str(row,"name"),events));
        }
        return result;
    }
    private static void keys(JSONObject row,String... allowed)throws JSONException{
        if(row.length()!=allowed.length)throw new IllegalArgumentException("unknown fields");
        for(String k:allowed)if(!row.has(k))throw new IllegalArgumentException("missing field");
    }
    private static String str(JSONObject row,String key)throws JSONException{
        Object v=row.get(key);
        if(!(v instanceof String))throw new IllegalArgumentException("string field");
        return (String)v;
    }
    private static long number(JSONObject row,String key)throws JSONException{
        String value=str(row,key);
        if(!value.matches("0|[1-9][0-9]{0,18}"))throw new IllegalArgumentException("noncanonical number");
        return Long.parseLong(value);
    }
    static String encode(List<CashValueFund> funds)throws JSONException{
        JSONArray arr=new JSONArray();
        for(CashValueFund f:funds){
            JSONArray events=new JSONArray();
            for(CashValueFund.Event event:f.events)events.put(new JSONObject().put("id",event.id).put("kind",event.kind.name()).put("time",Long.toString(event.time)).put("amountRial",Long.toString(event.amountRial)).put("valueRial",Long.toString(event.valueRial)));
            arr.put(new JSONObject().put("v",1).put("id",f.id).put("name",f.name).put("events",events));
        }
        return validate(arr.toString());
    }
}
