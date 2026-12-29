package com.example.silenttimer;

import org.json.*;
import java.util.*;

/** Lot-local record of real sale dates. Legacy aggregates remain explicitly undetailed. */
final class AssetSaleHistory {
    static final String FIELD="saleHistoryV1";
    static final class RestoreConflict extends IllegalArgumentException {
        RestoreConflict(){super("Detailed sale history would be lost");}
    }
    static boolean key(String key){return key.startsWith("saleHistoryV");}
    static boolean present(JSONObject row){
        Iterator<String> keys=row.keys();while(keys.hasNext())if(key(keys.next()))return true;return false;
    }
    private static void exactKeys(JSONObject row,String... keys)throws JSONException{
        if(row.length()!=keys.length)throw new IllegalArgumentException("sale fields");
        for(String k:keys)if(!row.has(k))throw new IllegalArgumentException("missing "+k);
    }
    private static String text(JSONObject row,String key)throws JSONException{
        Object value=row.get(key);if(!(value instanceof String))throw new IllegalArgumentException("text");return (String)value;
    }
    private static long time(JSONObject row,String key)throws JSONException{
        String raw=text(row,key);
        if(!raw.matches("0|[1-9][0-9]{0,14}"))throw new IllegalArgumentException("date");
        long n=Long.parseLong(raw);if(n>253402300799999L)throw new IllegalArgumentException("date");return n;
    }
    private static double number(JSONObject row,String key)throws JSONException{
        String raw=text(row,key);double value=Double.parseDouble(raw);
        if(!Double.isFinite(value)||!Double.toString(value).equals(raw))throw new IllegalArgumentException("number");
        return value;
    }
    private static void equal(double x,double y){
        if(Double.compare(x,y)!=0)throw new IllegalArgumentException("history reconciliation");
    }
    private static JSONObject snapshot(NexaStore.AssetEntry x)throws JSONException{
        return new JSONObject().put("amount",Double.toString(x.amount)).put("buy",Double.toString(x.buyUnitPrice))
            .put("fee",Double.toString(x.fee)).put("sold",Double.toString(x.soldAmount))
            .put("profit",Double.toString(x.realizedProfit)).put("proceeds",Double.toString(x.saleProceeds))
            .put("last",Long.toString(x.lastSaleDate)).put("buyDate",Long.toString(x.buyDate));
    }
    private static NexaStore.AssetEntry baseline(JSONObject b)throws JSONException{
        exactKeys(b,"amount","buy","fee","sold","profit","proceeds","last","buyDate");
        NexaStore.AssetEntry x=new NexaStore.AssetEntry();
        x.amount=number(b,"amount");x.buyUnitPrice=number(b,"buy");x.fee=number(b,"fee");
        x.soldAmount=number(b,"sold");x.realizedProfit=number(b,"profit");x.saleProceeds=number(b,"proceeds");
        x.lastSaleDate=time(b,"last");x.buyDate=time(b,"buyDate");
        if(x.amount<0||x.buyUnitPrice<0||x.fee<0||x.soldAmount<0||x.saleProceeds<0||x.buyDate==0)throw new IllegalArgumentException("legacy basis");
        return x;
    }
    static final class Event {
        final String id;
        final long actual,entered;
        final double quantity,price,gross,profit,fee,remaining,remainingFee;
        Event(JSONObject e)throws JSONException{
            exactKeys(e,"id","saleAt","enteredAt","quantity","unitPriceStored","grossStored","profitDeltaStored","feeAllocatedStored","remaining","remainingFeeStored");
            id=text(e,"id");if(!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IllegalArgumentException("event id");
            actual=time(e,"saleAt");entered=time(e,"enteredAt");quantity=number(e,"quantity");price=number(e,"unitPriceStored");
            gross=number(e,"grossStored");profit=number(e,"profitDeltaStored");fee=number(e,"feeAllocatedStored");remaining=number(e,"remaining");remainingFee=number(e,"remainingFeeStored");
        }
    }
    static final class History {
        final JSONObject raw,legacy;
        final NexaStore.AssetEntry before;
        final List<Event> records;
        History(JSONObject raw,JSONObject legacy,NexaStore.AssetEntry before,List<Event> records){
            this.raw=raw;this.legacy=legacy;this.before=before;this.records=Collections.unmodifiableList(records);
        }
        boolean legacyUndetailed(){return before.soldAmount!=0||before.saleProceeds!=0||before.realizedProfit!=0||before.lastSaleDate!=0;}
        List<Event> byDate(){List<Event> out=new ArrayList<>(records);out.sort((a,b)->{int date=Long.compare(b.actual,a.actual);return date!=0?date:Long.compare(b.entered,a.entered);});return out;}
    }
    static History history(JSONObject row)throws Exception{
        if(!present(row))return null;
        Iterator<String> keys=row.keys();while(keys.hasNext()){String k=keys.next();if(key(k)&&!FIELD.equals(k))throw new IllegalArgumentException("Unknown unit-sale version");}
        JSONObject h=row.getJSONObject(FIELD);exactKeys(h,"v","legacy","records");
        Object v=h.get("v");if(!(v instanceof Integer)||((Integer)v)!=1)throw new IllegalArgumentException("version");
        JSONObject b=h.getJSONObject("legacy");NexaStore.AssetEntry old=baseline(b),x=baseline(b);
        JSONArray records=h.getJSONArray("records");
        if(records.length()<1||records.length()>10000)throw new IllegalArgumentException("record count");
        List<Event> result=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(int i=0;i<records.length();i++){
            Event e=new Event(records.getJSONObject(i));if(!ids.add(e.id))throw new IllegalArgumentException("duplicate sale");
            AssetSaleInput.Result r=AssetSaleInput.sell(x,e.quantity,e.price,e.actual,e.entered);
            equal(r.gross,e.gross);equal(r.profit,e.profit);equal(r.feeShare,e.fee);
            equal(x.amount,e.remaining);equal(x.fee,e.remainingFee);result.add(e);
        }
        for(String k:new String[]{"amount","buy","fee","soldAmount","saleProceeds","realizedProfit","lastSaleDate","date"})
            if(!(row.get(k) instanceof Number))throw new IllegalArgumentException("row shape");
        for(String k:new String[]{"date","lastSaleDate"})if(!(row.get(k) instanceof Long||row.get(k) instanceof Integer))throw new IllegalArgumentException("timestamp type");
        NexaStore.AssetEntry lot=NexaStore.AssetEntry.from(row);
        equal(lot.amount,x.amount);equal(lot.buyUnitPrice,x.buyUnitPrice);equal(lot.fee,x.fee);equal(lot.soldAmount,x.soldAmount);
        equal(lot.saleProceeds,x.saleProceeds);equal(lot.realizedProfit,x.realizedProfit);
        if(lot.buyDate!=x.buyDate||lot.lastSaleDate!=x.lastSaleDate)throw new IllegalArgumentException("date reconciliation");
        return new History(h,b,old,result);
    }
    static JSONArray array(Object value)throws Exception{
        if(value==null)return new JSONArray();
        if(!(value instanceof String))throw new IllegalArgumentException("asset payload");
        JSONTokener t=new JSONTokener((String)value);Object parsed=t.nextValue();
        if(!(parsed instanceof JSONArray)||t.nextClean()!=0)throw new IllegalArgumentException("asset payload");
        JSONArray rows=(JSONArray)parsed;
        for(int i=0;i<rows.length();i++)rows.getJSONObject(i);return rows;
    }
    static int validateAll(Object value)throws Exception{
        JSONArray rows=array(value);Map<String,Integer> ids=new HashMap<>();Set<String> eventIds=new HashSet<>();int count=0;
        for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String id=row.optString("id","");ids.put(id,ids.getOrDefault(id,0)+1);}
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);History h=history(row);
            if(h==null)continue;
            String id=text(row,"id");if(id.isEmpty()||ids.get(id)!=1)throw new IllegalArgumentException("lot identity");
            for(Event e:h.records){if(!eventIds.add(e.id))throw new IllegalArgumentException("duplicate global sale");count++;}
        }
        return count;
    }
    private static int find(JSONArray rows,String id)throws JSONException{
        int found=-1;
        for(int i=0;i<rows.length();i++)if(id.equals(rows.getJSONObject(i).optString("id",""))){
            if(found!=-1)throw new IllegalArgumentException("duplicate lot");found=i;
        }
        if(found<0)throw new IllegalArgumentException("missing lot");return found;
    }
    static boolean hasDetails(Object raw,String id)throws Exception{
        JSONArray rows=array(raw);for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);if(id.equals(row.optString("id",""))&&present(row))return true;
        }return false;
    }
    static NexaStore.AssetEntry lot(String raw,String id)throws Exception{
        validateAll(raw);JSONArray rows=array(raw);return NexaStore.AssetEntry.from(rows.getJSONObject(find(rows,id)));
    }
    static final class Plan {
        final String expected,replacement; final long date; final NexaStore.AssetEntry lot;
        final double quantity,price,gross,profit,remaining;
        Plan(String expected,String replacement,long date,NexaStore.AssetEntry lot,double q,double p,AssetSaleInput.Result r){
            this.expected=expected;this.replacement=replacement;this.date=date;this.lot=lot;
            quantity=q;price=p;gross=r.gross;profit=r.profit;remaining=lot.amount;
        }
    }
    static Plan plan(String expected,String id,String rawQty,String rawRial,long date,long now)throws Exception{
        double qty=AssetSaleInput.parse(rawQty),price=AssetSaleInput.storedPrice(rawRial);
        validateAll(expected);JSONArray rows=array(expected);JSONObject row=rows.getJSONObject(find(rows,id));
        NexaStore.AssetEntry x=NexaStore.AssetEntry.from(row);
        History old=history(row);
        JSONObject h=old==null?new JSONObject().put("v",1).put("legacy",snapshot(x)).put("records",new JSONArray()):old.raw;
        AssetSaleInput.Result r=AssetSaleInput.sell(x,qty,price,date,now);
        JSONObject e=new JSONObject().put("id",UUID.randomUUID().toString()).put("saleAt",Long.toString(date)).put("enteredAt",Long.toString(now))
            .put("quantity",Double.toString(qty)).put("unitPriceStored",Double.toString(price))
            .put("grossStored",Double.toString(r.gross)).put("profitDeltaStored",Double.toString(r.profit))
            .put("feeAllocatedStored",Double.toString(r.feeShare)).put("remaining",Double.toString(x.amount)).put("remainingFeeStored",Double.toString(x.fee));
        h.getJSONArray("records").put(e);
        row.put("amount",x.amount).put("fee",x.fee).put("soldAmount",x.soldAmount).put("saleProceeds",x.saleProceeds)
           .put("realizedProfit",x.realizedProfit).put("lastSaleDate",x.lastSaleDate).put(FIELD,h);
        String next=rows.toString();validateAll(next);return new Plan(expected,next,date,x,qty,price,r);
    }
    /** Never let a legacy restore or stale generic asset write drop recorded events. */
    static void preserve(Object existing,Object incoming)throws Exception{
        if(validateAll(existing)==0){validateAll(incoming);return;}
        validateAll(incoming);
        JSONArray old=array(existing),next=array(incoming);
        for(int i=0;i<old.length();i++){
            JSONObject row=old.getJSONObject(i);History h=history(row);if(h==null)continue;
            History dest;
            try{dest=history(next.getJSONObject(find(next,text(row,"id"))));}catch(IllegalArgumentException e){throw new RestoreConflict();}
            if(dest==null||!h.legacy.toString().equals(dest.legacy.toString())||dest.records.size()<h.records.size())throw new RestoreConflict();
            JSONArray a=h.raw.getJSONArray("records"),b=dest.raw.getJSONArray("records");
            for(int j=0;j<a.length();j++)if(!a.getJSONObject(j).toString().equals(b.getJSONObject(j).toString()))throw new RestoreConflict();
        }
    }
}
