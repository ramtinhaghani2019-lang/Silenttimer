package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Annual occasions; invalid historical rows are retained, never silently rewritten. */
public final class OccasionStore {
    private static final String PREF="nexa_annual_occasions",KEY="items";
    private OccasionStore(){}
    public static final class Occasion {
        public String id,title="",type="birthday",calendar="jalali",note="";
        public int year=1400,month=1,day=1,hour=9,minute=0;
        public boolean active=true,oneDay=true,threeDays=false,sevenDays=false;
        private String reviewedHash;
        /** Generate an identity only for a newly authored record, never while decoding. */
        public Occasion(){this(UUID.randomUUID().toString());}
        private Occasion(String identity){id=identity;}
        public String icon(){return "birthday".equals(type)?"🎂":"marriage".equals(type)?"💍":"memorial".equals(type)?"🕯️":"📅";}
        public String typeLabel(){return "birthday".equals(type)?"تولد":"marriage".equals(type)?"سالگرد ازدواج":"memorial".equals(type)?"سالگرد فوت":"مناسبت شخصی";}
        JSONObject json()throws Exception{
            JSONObject o=new JSONObject();o.put("id",id);o.put("title",title);o.put("type",type);o.put("calendar",calendar);
            o.put("note",note);o.put("year",year);o.put("month",month);o.put("day",day);o.put("hour",hour);o.put("minute",minute);
            o.put("active",active);o.put("oneDay",oneDay);o.put("threeDays",threeDays);o.put("sevenDays",sevenDays);return o;
        }
        private static Occasion from(OccasionRawCodec.Row row)throws Exception{
            OccasionRawCodec.Data d=row.data();Occasion e=new Occasion(d.id);
            e.title=d.title;e.type=d.type;e.calendar=d.calendar;e.note=d.note;
            e.year=d.year;e.month=d.month;e.day=d.day;e.hour=d.hour;e.minute=d.minute;
            e.active=d.active;e.oneDay=d.oneDay;e.threeDays=d.threeDays;e.sevenDays=d.sevenDays;
            e.reviewedHash=hash(row.raw);return e;
        }
        Occasion copy(){
            Occasion e=new Occasion(id);e.title=title;e.type=type;e.calendar=calendar;e.note=note;
            e.year=year;e.month=month;e.day=day;e.hour=hour;e.minute=minute;
            e.active=active;e.oneDay=oneDay;e.threeDays=threeDays;e.sevenDays=sevenDays;e.reviewedHash=reviewedHash;
            return e;
        }
        String reviewHash(){return reviewedHash;}
    }
    static final class Scan {
        final List<Occasion> valid;
        final int hidden;
        final boolean unreadable;
        Scan(List<Occasion> valid,int hidden,boolean unreadable){this.valid=valid;this.hidden=hidden;this.unreadable=unreadable;}
    }
    private static String hash(String raw)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        for(int i=0;i<raw.length();i++){char ch=raw.charAt(i);digest.update((byte)(ch>>>8));digest.update((byte)ch);}
        byte[] bytes=digest.digest();
        StringBuilder text=new StringBuilder();for(byte b:bytes)text.append(String.format(java.util.Locale.US,"%02x",b&255));return text.toString();
    }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    private static List<OccasionRawCodec.Row> rawRows(SharedPreferences p){
        return OccasionRawCodec.rows(p.getString(KEY,"[]"));
    }
    private static Map<String,Integer> ids(List<OccasionRawCodec.Row> rows){
        Map<String,Integer> ids=new HashMap<>();
        for(OccasionRawCodec.Row row:rows)for(String id:row.ids())ids.put(id,ids.getOrDefault(id,0)+1);
        return ids;
    }
    static Scan scan(Context c){
        synchronized(NexaStore.class){
            List<Occasion> valid=new ArrayList<>();
            try{
                List<OccasionRawCodec.Row> rows=rawRows(prefs(c));Map<String,Integer> ids=ids(rows);
                for(OccasionRawCodec.Row row:rows)try{
                    Occasion e=Occasion.from(row);if(ids.getOrDefault(e.id,0)==1)valid.add(e);
                }catch(Exception invalid){/* original row is retained in the raw store */}
                return new Scan(valid,rows.size()-valid.size(),false);
            }catch(Exception invalid){return new Scan(valid,0,true);}
        }
    }
    public static List<Occasion> all(Context c){return scan(c).valid;}
    public static Occasion find(Context c,String id){
        if(id==null)return null;for(Occasion e:all(c))if(id.equals(e.id))return e;return null;
    }
    private enum Change{ADD,UPDATE,DELETE}
    /** New record creation cannot overwrite any existing/ambiguous identity. */
    public static boolean save(Context c,Occasion e){return e!=null&&mutate(c,e.id,e,e.reviewHash(),e.reviewHash()==null?Change.ADD:Change.UPDATE);}
    static boolean add(Context c,Occasion e){return e!=null&&mutate(c,e.id,e,null,Change.ADD);}
    static boolean update(Context c,Occasion e){return e!=null&&e.reviewHash()!=null&&mutate(c,e.id,e,e.reviewHash(),Change.UPDATE);}
    static boolean delete(Context c,Occasion e){return e!=null&&e.reviewHash()!=null&&mutate(c,e.id,null,e.reviewHash(),Change.DELETE);}
    /** Compatibility entry for a unique valid current identity (not used by the reviewed UI). */
    public static boolean delete(Context c,String id){
        synchronized(NexaStore.class){Occasion e=find(c,id);return e!=null&&delete(c,e);}
    }
    private static boolean mutate(Context c,String id,Occasion replacement,String expected,Change change){
        if(id==null||id.trim().isEmpty())return false;
        synchronized(NexaStore.class){
            try{
                SharedPreferences p=prefs(c);List<OccasionRawCodec.Row> rows=rawRows(p);
                Map<String,Integer> identities=ids(rows);
                int count=identities.getOrDefault(id,0),target=-1;
                if(change==Change.ADD){if(count!=0)return false;}
                else{
                    if(count!=1||expected==null)return false;
                    for(int i=0;i<rows.size();i++)if(rows.get(i).ids().contains(id)){
                        OccasionRawCodec.Row row=rows.get(i);if(!id.equals(row.data().id)||!expected.equals(hash(row.raw)))return false;target=i;break;
                    }
                    if(target<0)return false;
                }
                List<String> next=new ArrayList<>();
                String revised=null;
                if(change!=Change.DELETE){
                    OccasionRawCodec.Row fresh=new OccasionRawCodec.Row(replacement.json().toString());
                    if(!id.equals(fresh.data().id))return false;
                    revised=change==Change.ADD?fresh.raw:rows.get(target).mergeKnown(fresh);
                }
                for(int i=0;i<rows.size();i++){
                    if(i==target){if(change!=Change.DELETE)next.add(revised);}
                    else next.add(rows.get(i).raw);
                }
                if(change==Change.ADD)next.add(revised);
                String encoded=OccasionRawCodec.array(next);
                String nextHash=revised==null?null:hash(revised);
                // Commit receipt and rollback semantics are shared with other portable writes.
                if(!NexaStore.commitChanges(p,java.util.Collections.singletonMap(KEY,encoded)))return false;
                if(replacement!=null)replacement.reviewedHash=nextHash;
                return true;
            }catch(Exception invalid){return false;}
        }
    }
}
