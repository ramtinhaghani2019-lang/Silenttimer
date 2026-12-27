package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.Set;

/** Separate, non-clinical historical file records. Never read by dose scheduling,
 * active medication records, ordinary dose logging, Today or adherence reports. */
final class MedicineHistoryArchive {
    static final String KEY="medicine_history_archive_v1";
    private static final String MEDS="medicines",LOGS="medicine_dose_logs";
    static final int CAPACITY=4000,MAX_CHARS=2*1024*1024;
    private static final long LOOKUP=60000L,TTL=120000L;
    private static final Pattern ID=Pattern.compile("[A-Za-z0-9._:-]{1,128}");
    private MedicineHistoryArchive(){}

    private static JSONArray parse(Object raw,int limit)throws Exception{
        if(raw==null)return new JSONArray();
        if(!(raw instanceof String)||((String)raw).length()>limit)throw new IllegalArgumentException("Invalid historical records");
        return new JSONArray((String)raw);
    }
    private static String text(JSONObject row,String k){Object v=row.opt(k);return v instanceof String?(String)v:"";}
    private static String id(JSONObject row,String k){String s=text(row,k);return ID.matcher(s).matches()?s:"";}
    private static long n(JSONObject row,String k){Object v=row.opt(k);return v instanceof Integer||v instanceof Long?((Number)v).longValue():Long.MIN_VALUE;}
    private static boolean labelValid(String x){
        if(x.length()>256||SearchQueryPolicy.normalize(x).isEmpty())return false;
        for(int i=0;i<x.length();i++){
            char ch=x.charAt(i);
            if(Character.isISOControl(ch)||(ch>=0x202a&&ch<=0x202e)||(ch>=0x2066&&ch<=0x2069))return false;
        }
        return true;
    }
    private static boolean timesValid(JSONObject row,long now){
        long s=n(row,"scheduledAt"),t=n(row,"takenAt");String status=text(row,"status");
        if(id(row,"id").isEmpty()||id(row,"medicineId").isEmpty()||s<=0||s>=now-LOOKUP||t<0||t>=now)return false;
        if("skipped".equals(status))return t==0;
        if("taken_on_time".equals(status))return s==t;
        return ("taken_now".equals(status)||"taken".equals(status))&&t>0;
    }
    private static boolean parentValid(JSONObject p,long now){
        if(p==null||id(p,"id").isEmpty()||!labelValid(text(p,"name"))||!labelValid(text(p,"dose")))return false;
        long first=n(p,"firstDose"),end=n(p,"end"),interval=n(p,"interval");
        return first>0&&first<now&&end>=0&&(end==0||end>=first)&&interval>0&&interval<=Integer.MAX_VALUE
            &&p.opt("intervalFromActual") instanceof Boolean&&(!p.has("doctor")||p.opt("doctor") instanceof String)
            &&(!p.has("prescriptionDate")||n(p,"prescriptionDate")>=0);
    }
    private static boolean sameCourse(JSONObject a,JSONObject b,long now){
        return parentValid(a,now)&&parentValid(b,now)&&id(a,"id").equals(id(b,"id"))
            &&text(a,"name").equals(text(b,"name"))&&text(a,"dose").equals(text(b,"dose"))
            &&n(a,"firstDose")==n(b,"firstDose")&&n(a,"interval")==n(b,"interval")
            &&Objects.equals(a.opt("intervalFromActual"),b.opt("intervalFromActual"))
            &&Objects.equals(a.opt("doctor"),b.opt("doctor"))&&Objects.equals(a.opt("prescriptionDate"),b.opt("prescriptionDate"));
    }
    private static boolean inCourse(JSONObject row,JSONObject parent,long now){
        long s=n(row,"scheduledAt"),t=n(row,"takenAt"),first=n(parent,"firstDose"),end=n(parent,"end");
        return row.length()==5&&timesValid(row,now)&&s>=first&&(t==0||t>=first)&&(end==0||(s<=end&&(t==0||t<=end)));
    }
    private static boolean near(long a,long b,long window){return a>0&&b>0&&(a>=b?a-b:b-a)<window;}
    private static boolean sameEvent(JSONObject a,JSONObject b){
        return text(a,"medicineId").equals(text(b,"medicineId"))
            &&(near(n(a,"scheduledAt"),n(b,"scheduledAt"),2*LOOKUP)||near(n(a,"takenAt"),n(b,"takenAt"),LOOKUP));
    }
    private static final class ConflictIndex {
        private final Map<String,NavigableSet<Long>> scheduled=new HashMap<>(),taken=new HashMap<>();
        private static boolean close(NavigableSet<Long> values,long t,long window){
            if(values==null||t<=0)return false;Long lo=values.floor(t),hi=values.ceiling(t);
            return lo!=null&&near(t,lo,window)||hi!=null&&near(t,hi,window);
        }
        boolean contains(JSONObject row){
            String parent=text(row,"medicineId");
            return close(scheduled.get(parent),n(row,"scheduledAt"),2*LOOKUP)
                ||close(taken.get(parent),n(row,"takenAt"),LOOKUP);
        }
        void add(JSONObject row){
            String parent=text(row,"medicineId");long s=n(row,"scheduledAt"),t=n(row,"takenAt");
            if(s>0)scheduled.computeIfAbsent(parent,k->new TreeSet<>()).add(s);
            if(t>0)taken.computeIfAbsent(parent,k->new TreeSet<>()).add(t);
        }
    }
    private static boolean sameRow(JSONObject a,JSONObject b){
        for(String k:new String[]{"id","medicineId","name","dose","status"})if(!text(a,k).equals(text(b,k)))return false;
        for(String k:new String[]{"firstDose","scheduledAt","takenAt"})if(n(a,k)!=n(b,k))return false;
        return true;
    }
    private static Map<String,List<JSONObject>> index(JSONArray a)throws Exception{
        Map<String,List<JSONObject>> out=new HashMap<>();
        for(int i=0;i<a.length();i++){JSONObject row=a.getJSONObject(i);out.computeIfAbsent(id(row,"id"),k->new ArrayList<>()).add(row);}
        return out;
    }
    private static JSONObject unique(Map<String,List<JSONObject>> rows,String k){
        List<JSONObject> a=rows.get(k);return !k.isEmpty()&&a!=null&&a.size()==1?a.get(0):null;
    }
    private static boolean ambiguous(JSONArray parents,JSONObject p)throws Exception{
        for(int i=0;i<parents.length();i++){JSONObject other=parents.getJSONObject(i);
            if(other!=p&&SearchQueryPolicy.normalize(text(p,"name")).equals(SearchQueryPolicy.normalize(text(other,"name")))
                &&SearchQueryPolicy.normalize(text(p,"dose")).equals(SearchQueryPolicy.normalize(text(other,"dose"))))return true;
        }
        return false;
    }
    private static JSONObject archiveRow(JSONObject log,JSONObject parent)throws Exception{
        // Intentionally do not copy clinical instructions, active flags, next dose or clinician fields.
        return new JSONObject().put("id",id(log,"id")).put("medicineId",id(log,"medicineId"))
            .put("name",text(parent,"name")).put("dose",text(parent,"dose")).put("firstDose",n(parent,"firstDose"))
            .put("scheduledAt",n(log,"scheduledAt")).put("takenAt",n(log,"takenAt")).put("status",text(log,"status"));
    }
    private static boolean validArchiveRow(JSONObject row,long now){
        long first=n(row,"firstDose"),taken=n(row,"takenAt");
        return row.length()==8&&timesValid(row,now)&&labelValid(text(row,"name"))&&labelValid(text(row,"dose"))
            &&first>0&&first<=n(row,"scheduledAt")&&(taken==0||taken>=first);
    }
    private static JSONArray checked(Object raw,long now)throws Exception{
        JSONArray a=parse(raw,MAX_CHARS);if(a.length()>CAPACITY)throw new IllegalArgumentException("Archive exceeds limit");
        Set<String> ids=new HashSet<>();
        ConflictIndex events=new ConflictIndex();
        for(int i=0;i<a.length();i++){
            JSONObject row=a.getJSONObject(i);if(!validArchiveRow(row,now)||!ids.add(id(row,"id")))throw new IllegalArgumentException("Invalid archive row");
            if(events.contains(row))throw new IllegalArgumentException("Conflicting archive event");
            events.add(row);
        }
        return a;
    }
    /** Explicit portable schema; validated with no guessing/clinical mutation. */
    static String validate(Object raw)throws Exception{
        if(!(raw instanceof String))throw new IllegalArgumentException("Invalid archive");
        checked(raw,System.currentTimeMillis());return (String)raw;
    }
    static int count(Object raw)throws Exception{return checked(raw,System.currentTimeMillis()).length();}
    static String empty(){return "[]";}
    /** Reviewed general backup never deletes/replaces historical archive, even for an
     * explicitly empty incoming archive. Old files lacking KEY retain original raw. */
    static String merge(Object previous,Object incoming)throws Exception{
        long now=System.currentTimeMillis();JSONArray current=checked(previous,now),source=checked(incoming,now);
        Map<String,List<JSONObject>> index=index(current);int added=0;ConflictIndex events=new ConflictIndex();
        for(int i=0;i<current.length();i++)events.add(current.getJSONObject(i));
        for(int i=0;i<source.length();i++){
            JSONObject row=source.getJSONObject(i),existing=unique(index,id(row,"id"));
            if(existing!=null){
                if(!sameRow(existing,row))throw new IllegalArgumentException("Conflicting archive identity");
                continue;
            }
            if(events.contains(row))throw new IllegalArgumentException("Conflicting archive event");events.add(row);
            current.put(row);index.computeIfAbsent(id(row,"id"),k->new ArrayList<>()).add(row);added++;
            if(current.length()>CAPACITY)throw new IllegalArgumentException("Archive capacity");
        }
        if(added==0&&previous instanceof String)return (String)previous;
        String raw=current.toString();if(raw.length()>MAX_CHARS)throw new IllegalArgumentException("Archive capacity");
        return raw;
    }
    static final class Plan {
        private String beforeMed,beforeLogs,beforeArchive,after;
        final boolean plaintext,capacityBlocked;final int sourceCount,archiveCount,eligible;
        private int additions;private final long token,openedAt;
        Plan(String med,String logs,String archive,String after,int additions,int source,int current,int eligible,boolean cap,long token,long opened,boolean plaintext){
            beforeMed=med;beforeLogs=logs;beforeArchive=archive;this.after=after;this.additions=additions;sourceCount=source;archiveCount=current;this.eligible=eligible;capacityBlocked=cap;this.token=token;openedAt=opened;this.plaintext=plaintext;
        }
        synchronized int count(){return additions;}
        synchronized void discard(){beforeMed=null;beforeLogs=null;beforeArchive=null;after=null;additions=0;}
        synchronized int apply(Context c){
            try{
                if(additions<=0||after==null||Looper.myLooper()!=Looper.getMainLooper())return -1;
                synchronized(NexaStore.class){
                    long elapsed=SystemClock.elapsedRealtime();
                    if(elapsed<openedAt||elapsed-openedAt>=TTL||!SecurityGate.matches(token))return -1;
                    SharedPreferences p=NexaStore.portableStore(c,0);
                    if(!Objects.equals(beforeMed,p.getString(MEDS,null))||!Objects.equals(beforeLogs,p.getString(LOGS,null))||!Objects.equals(beforeArchive,p.getString(KEY,null)))return -1;
                    validate(after);
                    if(!SecurityGate.matches(token)||!NexaStore.commitChanges(p,Collections.singletonMap(KEY,after)))return -1;
                    return additions;
                }
            }catch(Exception e){return -1;}finally{discard();}
        }
    }
    static Plan prepare(Object sourceMed,Object sourceLogs,String beforeMed,String beforeLogs,String beforeArchive,long token,boolean plaintext)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        long opened=SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
        JSONArray sp=parse(sourceMed,VaultBackupUtil.MAX_FILE_CHARS),sl=parse(sourceLogs,VaultBackupUtil.MAX_FILE_CHARS),
            dp=parse(beforeMed,VaultBackupUtil.MAX_FILE_CHARS),dl=parse(beforeLogs,VaultBackupUtil.MAX_FILE_CHARS),archive=checked(beforeArchive,now);
        int current=archive.length();
        if(sp.length()>1000||dp.length()>1000||sl.length()>1000||dl.length()>1000)
            return new Plan(beforeMed,beforeLogs,beforeArchive,null,0,sl.length(),current,0,true,token,opened,plaintext);
        Map<String,List<JSONObject>> spi=index(sp),dpi=index(dp),si=index(sl),di=index(dl),ai=index(archive);
        // Unknown parent identity could hide a conflicting record; fail closed.
        boolean uncertain=false;Set<String> blocked=new HashSet<>();
        for(JSONArray group:new JSONArray[]{sl,dl})for(int i=0;i<group.length();i++){
            JSONObject row=group.getJSONObject(i);String parent=id(row,"medicineId");
            if(parent.isEmpty())uncertain=true;
            else if(row.length()!=5||!timesValid(row,now)||unique(group==sl?si:di,id(row,"id"))==null)blocked.add(parent);
        }
        ConflictIndex liveEvents=new ConflictIndex(),archivedEvents=new ConflictIndex();
        for(int i=0;i<dl.length();i++)liveEvents.add(dl.getJSONObject(i));
        for(int i=0;i<archive.length();i++)archivedEvents.add(archive.getJSONObject(i));
        List<JSONObject> chosen=new ArrayList<>();
        if(!uncertain)for(int i=0;i<sl.length();i++){
            JSONObject row=sl.getJSONObject(i);String k=id(row,"id"),parent=id(row,"medicineId");
            if(unique(si,k)==null||di.containsKey(k)||ai.containsKey(k)||blocked.contains(parent))continue;
            JSONObject src=unique(spi,parent),dest=unique(dpi,parent);
            if(!sameCourse(src,dest,now)||ambiguous(sp,src)||ambiguous(dp,dest)||!inCourse(row,src,now)||!inCourse(row,dest,now))continue;
            boolean conflict=false;
            for(int j=0;j<sl.length()&&!conflict;j++)if(j!=i&&sameEvent(row,sl.getJSONObject(j)))conflict=true;
            if(liveEvents.contains(row)||archivedEvents.contains(row))conflict=true;
            if(!conflict)chosen.add(archiveRow(row,src));
        }
        int eligible=chosen.size();boolean cap=current+eligible>CAPACITY;String merged=null;
        if(!cap&&eligible>0){
            for(JSONObject row:chosen)archive.put(row);
            merged=archive.toString();cap=merged.length()>MAX_CHARS;
            if(!cap)validate(merged);
        }
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return new Plan(beforeMed,beforeLogs,beforeArchive,cap?null:merged,cap?0:eligible,sl.length(),current,eligible,cap,token,opened,plaintext);
    }
    /** Read-only presentation. The text is a historical claim from a file, not proof.
     * Raw identifiers and private clinical fields are not disclosed outside this local dialog. */
    static List<String> labels(Context c)throws Exception{
        JSONArray a=checked(NexaStore.portableStore(c,0).getString(KEY,null),System.currentTimeMillis());
        List<JSONObject> ordered=new ArrayList<>();for(int i=0;i<a.length();i++)ordered.add(a.getJSONObject(i));
        ordered.sort((x,y)->Long.compare(n(y,"scheduledAt"),n(x,"scheduledAt")));
        List<String> out=new ArrayList<>();
        for(JSONObject row:ordered){
            String status=text(row,"status"),claim="skipped".equals(status)?"مصرف‌نشدن ثبت‌شده در فایل":"زمان مصرف ثبت‌شده در فایل";
            String detail="سابقهٔ تاریخی واردشده\nنام ثبت‌شده: "+text(row,"name")+"\nمقدارِ متنیِ فایل: "+text(row,"dose")
                +"\nموعد ثبت‌شده: "+PersianDateUtil.pretty(n(row,"scheduledAt"))+"\n"+claim;
            if(!"skipped".equals(status))detail+=": "+PersianDateUtil.pretty(n(row,"takenAt"));
            out.add(detail);
        }
        return out;
    }
}
