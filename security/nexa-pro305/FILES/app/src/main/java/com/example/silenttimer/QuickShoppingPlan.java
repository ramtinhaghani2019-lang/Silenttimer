package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** One transient, direct-item-only plan. Existing normal/voice shopping writes
 * and the portable schema are unchanged. Never schedules anything. */
final class QuickShoppingPlan {
    private static final String LISTS="shopping_lists",ITEMS="shopping";
    private static final long TTL_MS=600_000L;
    private static final int MAX_NAME=256,MAX_ROWS=50_000,MAX_CHOICES=1_000;
    enum Result { SAVED, INVALID, STALE, LOCKED, WRITE_FAILED }
    static final class Choice {
        final String id,name; final boolean legacy;
        private Choice(String id,String name,boolean legacy){this.id=id;this.name=name;this.legacy=legacy;}
    }
    private final boolean authRequired;private final long token,openedAt;
    private String beforeLists,beforeItems;private List<Choice> choices;private Set<String> itemIds;
    private boolean active=true;
    private QuickShoppingPlan(String lists,String items,List<Choice> available,Set<String> seen,boolean required,long token,long opened){
        beforeLists=lists;beforeItems=items;choices=Collections.unmodifiableList(new ArrayList<>(available));itemIds=new HashSet<>(seen);
        authRequired=required;this.token=token;openedAt=opened;
    }
    synchronized List<Choice> choices(){return active?choices:Collections.emptyList();}
    synchronized boolean createsFirstList(){return active&&choices.isEmpty();}
    synchronized void discard(){active=false;beforeLists=null;beforeItems=null;choices=Collections.emptyList();itemIds=Collections.emptySet();}

    /** Conservative visual-collision key for validation only. Never store this or rewrite a name. */
    private static String visual(String value){
        String n=Normalizer.normalize(value,Normalizer.Form.NFKC);StringBuilder b=new StringBuilder();
        for(int i=0;i<n.length();){int cp=n.codePointAt(i);i+=Character.charCount(cp);if(Character.getType(cp)!=Character.FORMAT)b.appendCodePoint(cp);}
        return FeatureSearch.normalize(b.toString()).toLowerCase(Locale.ROOT);
    }
    private static String required(JSONObject row,String field,int max)throws Exception{
        Object value=row.opt(field);
        if(!(value instanceof String))throw new IllegalArgumentException("Invalid stored identity");
        String s=(String)value;if(s.trim().isEmpty()||s.length()>max||visual(s).isEmpty())throw new IllegalArgumentException("Invalid stored identity");
        return s;
    }
    private static String raw(Map<String,?> all,String key){
        if(!all.containsKey(key))return null;
        Object v=all.get(key);if(!(v instanceof String))throw new IllegalArgumentException("Invalid stored list data");
        return (String)v;
    }
    private static JSONArray parse(String value)throws Exception{
        if(value==null)return new JSONArray();
        if(value.length()>VaultBackupUtil.MAX_FILE_CHARS)throw new IllegalArgumentException("List data too large");
        JSONTokener t=new JSONTokener(value);Object x=t.nextValue();
        if(!(x instanceof JSONArray)||t.nextClean()!=0)throw new IllegalArgumentException("Invalid list data");
        JSONArray a=(JSONArray)x;if(a.length()>MAX_ROWS)throw new IllegalArgumentException("Too many stored rows");
        for(int i=0;i<a.length();i++)if(!(a.get(i) instanceof JSONObject))throw new IllegalArgumentException("Invalid stored row");
        return a;
    }
    private static void addChoice(TreeMap<String,Choice> byModel,Set<String> names,List<Choice> choices,Choice c){
        if(choices.size()>=MAX_CHOICES||byModel.containsKey(c.name)||!names.add(visual(c.name)))
            throw new IllegalArgumentException("Ambiguous lists");
        byModel.put(c.name,c);choices.add(c);
    }
    static QuickShoppingPlan prepare(Context c)throws Exception{
        synchronized(NexaStore.class){
            boolean required=NexaStore.lockEnabled(c);long token=SecurityGate.token(),opened=SystemClock.elapsedRealtime();
            if(required&&!SecurityGate.matches(token))throw new IllegalStateException("Unlock required");
            Map<String,?> state=NexaStore.portableStore(c,0).getAll();String rl=raw(state,LISTS),ri=raw(state,ITEMS);
            JSONArray lists=parse(rl),items=parse(ri);TreeMap<String,Choice> byModel=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            Set<String> names=new HashSet<>(),listIds=new HashSet<>(),itemIds=new HashSet<>();List<Choice> available=new ArrayList<>();
            for(int i=0;i<lists.length();i++){
                JSONObject row=lists.getJSONObject(i);String id=required(row,"id",256),name=required(row,"name",MAX_NAME);
                if(!listIds.add(visual(id)))throw new IllegalArgumentException("Ambiguous list identifiers");
                addChoice(byModel,names,available,new Choice(id,name,false));
            }
            // Items refer to listName, not list id. A unique inferred legacy name
            // may be used without creating/persisting a fabricated list identity.
            for(int i=0;i<items.length();i++){
                JSONObject row=items.getJSONObject(i);String id=required(row,"id",256),name=required(row,"list",MAX_NAME);
                if(!itemIds.add(visual(id)))throw new IllegalArgumentException("Ambiguous item identifiers");
                Choice existing=byModel.get(name);
                if(existing==null)addChoice(byModel,names,available,new Choice(null,name,true));
                else if(existing.legacy&&!existing.name.equals(name))throw new IllegalArgumentException("Ambiguous legacy list names");
            }
            if(NexaStore.lockEnabled(c)!=required||(required&&!SecurityGate.matches(token)))throw new IllegalStateException("Unlock required");
            return new QuickShoppingPlan(rl,ri,available,itemIds,required,token,opened);
        }
    }
    private boolean authorized(Context c){
        long now=SystemClock.elapsedRealtime();
        return active&&now>=openedAt&&now-openedAt<TTL_MS&&NexaStore.lockEnabled(c)==authRequired
            &&(!authRequired||SecurityGate.matches(token));
    }
    /** Strict append retains the exact original bytes, including extension fields,
     * whitespace and row order; no tolerant decode/re-encode of historical rows. */
    private static String append(String before,JSONObject row)throws Exception{
        JSONArray parsed=parse(before);if(parsed.length()>=MAX_ROWS)throw new IllegalArgumentException("List row limit");
        String value=row.toString();if(value==null)throw new IllegalArgumentException("Invalid row");
        String after;
        if(before==null)after="["+value+"]";
        else {
            int close=before.lastIndexOf(']');if(close<0)throw new IllegalArgumentException("Invalid array");
            after=before.substring(0,close)+(parsed.length()==0?"":",")+value+before.substring(close);
        }
        if(after.length()>VaultBackupUtil.MAX_FILE_CHARS||parse(after).length()!=parsed.length()+1)
            throw new IllegalArgumentException("List data limit");
        return after;
    }
    private static boolean validDraft(NexaStore.ShoppingItem d){
        return d!=null&&d.id!=null&&!visual(d.id).isEmpty()&&d.name!=null&&!visual(d.name).isEmpty()&&d.name.length()<=MAX_NAME
            &&d.quantity!=null&&d.quantity.length()<=128&&Double.isFinite(d.quantityValue)&&d.quantityValue>=0
            &&d.unit!=null&&java.util.Arrays.asList("عدد","کیلو","گرم","لیتر","میلی‌لیتر","بسته","متر","سایر").contains(d.unit)
            &&d.category!=null&&d.category.length()<=MAX_NAME&&!d.done&&d.purchasedAt==0&&d.price==0&&d.unitPrice==0
            &&d.calculatedTotal==0&&d.sellerQuotedTotal==0&&"".equals(d.store)&&"".equals(d.sellerId)
            &&"".equals(d.paymentMethod)&&"".equals(d.bankCardId)&&"".equals(d.receiptUri);
    }
    synchronized Result save(Context c,Choice choice,String firstListName,NexaStore.ShoppingItem draft){
        if(!active)return Result.STALE;
        if(!authorized(c)){discard();return Result.LOCKED;}
        if(!validDraft(draft)||itemIds.contains(visual(draft.id)))return Result.INVALID;
        final boolean create=choices.isEmpty();
        if(create){
            if(choice!=null||firstListName==null||visual(firstListName).isEmpty()||firstListName.trim().length()>MAX_NAME)return Result.INVALID;
        }else if(choice==null||!choices.contains(choice)||firstListName!=null)return Result.INVALID;
        try{
            synchronized(NexaStore.class){
                if(!authorized(c)){discard();return Result.LOCKED;}
                SharedPreferences prefs=NexaStore.portableStore(c,0);Map<String,?> state=prefs.getAll();
                if(!Objects.equals(beforeLists,raw(state,LISTS))||!Objects.equals(beforeItems,raw(state,ITEMS))){
                    discard();return Result.STALE;
                }
                Map<String,Object> changes=new LinkedHashMap<>();
                String listName;
                if(create){
                    NexaStore.ShoppingList list=new NexaStore.ShoppingList();
                    list.name=firstListName.trim();list.dueMillis=0;list.recurrence="none";listName=list.name;
                    changes.put(LISTS,append(beforeLists,list.json()));
                }else listName=choice.name;
                JSONObject item=draft.json();item.put("list",listName);
                changes.put(ITEMS,append(beforeItems,item));
                // No UI event or asynchronous task between the stale check and
                // this checked atomic editor commit. Both keys change together for first list.
                if(!authorized(c)){discard();return Result.LOCKED;}
                Map<String,?> latest=prefs.getAll();
                if(!Objects.equals(beforeLists,raw(latest,LISTS))||!Objects.equals(beforeItems,raw(latest,ITEMS))){
                    discard();return Result.STALE;
                }
                if(!NexaStore.commitChanges(prefs,changes)){discard();return Result.WRITE_FAILED;}
                Map<String,?> after=prefs.getAll();
                for(Map.Entry<String,Object> e:changes.entrySet())if(!Objects.equals(e.getValue(),after.get(e.getKey()))){discard();return Result.WRITE_FAILED;}
                discard();return Result.SAVED;
            }
        }catch(Exception e){discard();return Result.WRITE_FAILED;}
    }
}
