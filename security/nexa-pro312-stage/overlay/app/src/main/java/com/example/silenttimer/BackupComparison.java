package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Compare only the owner's selected general backup with current local records.
 * No merge, store writes, alarm actions, personal values or credentials in the report. */
final class BackupComparison {
    private BackupComparison(){}
    private static final String[] KEYS={"reminders","ledger_parties","ledger_entries","assets","documents","cases","todos","vehicles","services","fuels","bills","bank_cards","shopping","shopping_lists","shopping_receipts","shopping_sellers","home_items","medicines","medicine_dose_logs","doctors","profiles","schedules",CashValueFundCodec.KEY};
    private static final String[] LABELS={"یادآورها","طرف‌های حساب","ثبت‌های دفتر حساب","دارایی‌ها","اسناد","پرونده‌ها","کارها","خودروها","سرویس خودرو","سوخت","قبض‌ها","کارت‌های بانکی","اقلام خرید","فهرست‌های خرید","ثبت فاکتور (نه تصویر)","فروشنده‌ها","نگهداری خانه","داروها","سابقه مصرف دارو","پزشکان","پروفایل‌ها","برنامه‌ها","صندوق‌های مبلغی"};
    static final class Result {
        final String detail,summary;
        final boolean annualRestoreBlocked;
        final ReminderRecoveryPlan reminders;
        final LedgerRecoveryPlan ledger;
        final MedicineHistoryArchive.Plan medicineArchive;
        Result(String detail,String summary,ReminderRecoveryPlan reminders,LedgerRecoveryPlan ledger,MedicineHistoryArchive.Plan medicineArchive,boolean annualRestoreBlocked){this.detail=detail;this.summary=summary;this.reminders=reminders;this.ledger=ledger;this.medicineArchive=medicineArchive;this.annualRestoreBlocked=annualRestoreBlocked;}
        void discard(){reminders.discard();ledger.discard();medicineArchive.discard();}
    }
    static final class RecordStats {
        final int source,current,missing,identical,review,currentOnly,ambiguous,currentAmbiguous;
        RecordStats(int s,int c,int m,int i,int r,int d,int a,int ca){source=s;current=c;missing=m;identical=i;review=r;currentOnly=d;ambiguous=a;currentAmbiguous=ca;}
    }
    private static final String ANNUAL_BLOCKED="مناسبت‌های ناسازگار در فایل محفوظ‌اند؛ بازیابی کامل این فایل ممکن نیست.";
    private static String rawAnnualCount(Object value){
        if(value==null)return "0";
        if(value instanceof String)try{return String.valueOf(OccasionRawCodec.rows((String)value).size());}catch(OccasionRawCodec.Invalid ignored){}
        return "نامشخص";
    }
    private static JSONArray rows(Object value)throws Exception{
        if(value==null)return new JSONArray();
        if(!(value instanceof String))throw new IllegalArgumentException("Invalid stored rows");
        return new JSONArray((String)value);
    }
    private static String identity(JSONObject row){
        Object id=row.opt("id");if(!(id instanceof String))return "";
        String s=(String)id;return s.trim().isEmpty()?"":s;
    }
    private static Map<String,List<JSONObject>> index(JSONArray rows)throws Exception{
        Map<String,List<JSONObject>> result=new HashMap<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            String key=identity(row);
            if(!result.containsKey(key))result.put(key,new ArrayList<>());
            result.get(key).add(row);
        }
        return result;
    }
    /** Order of JSON object keys is not meaningful. Array ordering is preserved.
     * Different field sets/values are review items, not evidence that either edit is wrong. */
    private static boolean same(Object a,Object b)throws Exception{
        if(a==b)return true;if(a==null||b==null)return false;
        if(a instanceof JSONObject&&b instanceof JSONObject){
            JSONObject x=(JSONObject)a,y=(JSONObject)b;if(x.length()!=y.length())return false;
            Iterator<String> keys=x.keys();while(keys.hasNext()){String k=keys.next();if(!y.has(k)||!same(x.get(k),y.get(k)))return false;}return true;
        }
        if(a instanceof JSONArray&&b instanceof JSONArray){
            JSONArray x=(JSONArray)a,y=(JSONArray)b;if(x.length()!=y.length())return false;
            for(int i=0;i<x.length();i++)if(!same(x.get(i),y.get(i)))return false;
            return true;
        }
        return a.equals(b);
    }
    static RecordStats compareRows(Object source,Object current)throws Exception{
        JSONArray a=rows(source),b=rows(current);Map<String,List<JSONObject>> ai=index(a),bi=index(b);
        int missing=0,identical=0,review=0,currentOnly=0,ambiguous=0,currentAmbiguous=0;
        for(Map.Entry<String,List<JSONObject>> e:ai.entrySet()){
            String id=e.getKey();List<JSONObject> ar=e.getValue(),br=bi.get(id);
            if(id.isEmpty()||ar.size()!=1||(br!=null&&br.size()!=1)){ambiguous+=ar.size();continue;}
            if(br==null){missing++;continue;}
            if(same(ar.get(0),br.get(0)))identical++;else review++;
        }
        for(Map.Entry<String,List<JSONObject>> e:bi.entrySet()){
            if(e.getKey().isEmpty()||e.getValue().size()!=1)currentAmbiguous+=e.getValue().size();
            else if(!ai.containsKey(e.getKey()))currentOnly++;
        }
        return new RecordStats(a.length(),b.length(),missing,identical,review,currentOnly,ambiguous,currentAmbiguous);
    }
    static Result compare(Context c,String raw,String password,long token)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        boolean encrypted=PortableBackupUtil.encrypted(raw);
        String plain=encrypted?PortableBackupUtil.open(raw,password):raw;
        JSONObject root=new JSONObject(plain);
        if(root.has("schema")){Object v=root.get("schema");if(!(v instanceof Integer)||(((Integer)v)!=1&&((Integer)v)!=2))throw new IllegalArgumentException();}
        JSONObject nexa=root.getJSONObject("nexa"),silent=root.getJSONObject("silent");
        Map<String,Object> current=new HashMap<>();
        SharedPreferences currentStore=NexaStore.portableStore(c,0);
        // Only the known record keys are read. Device credentials and Vault are never requested.
        for(String k:KEYS)if(currentStore.contains(k))current.put(k,currentStore.getString(k,null));
        for(String k:new String[]{"history","iran_market_history",PersonalFinanceStore.KEY,MedicineHistoryArchive.KEY,ReceiptLotCodec.KEY})
            if(currentStore.contains(k))current.put(k,currentStore.getString(k,null));
        SharedPreferences annual=NexaStore.portableStore(c,2),calls=NexaStore.portableStore(c,1);
        StringBuilder text=new StringBuilder("مقایسه فقط خواندنی\n");
        if(!encrypted)text.append("فایل قدیمی بدون رمز است؛ این بررسی اصالت فایل را تأیید نمی‌کند و بازیابی کامل انجام نمی‌دهد.\n");
        text.append("شناسه‌های یکسان با محتوای متفاوت نیازمند بررسی‌اند؛ این مقایسه تضمین سلامت تمام بخش‌های فایل نیست و هیچ اطلاعاتی تغییر نمی‌کند.\n\n");
        int sourceSales=AssetSaleHistory.validateAll(nexa.opt("assets")),localSales=AssetSaleHistory.validateAll(current.get("assets"));
        text.append("فروش‌های دارای جزئیات تاریخ واقعی: فایل ").append(sourceSales).append("، فعلی ").append(localSales).append(". فقط مقایسه؛ هیچ فروش جدیدی افزوده نمی‌شود.\n");
        try{AssetSaleHistory.preserve(current.get("assets"),nexa.opt("assets"));}catch(AssetSaleHistory.RestoreConflict blocked){text.append("این فایل سابقهٔ فروش کامل مقصد را ندارد؛ بازیابی کامل برای جلوگیری از حذف سابقه پذیرفته نمی‌شود.\n");}
        Object localReceipts=current.get(ReceiptLotCodec.KEY);
        Object fileReceipts=nexa.has(ReceiptLotCodec.KEY)?nexa.get(ReceiptLotCodec.KEY):null;
        try{
            List<String> fileKeys=new ArrayList<>();
            for(Iterator<String> it=nexa.keys();it.hasNext();)fileKeys.add(it.next());
            ReceiptLotCodec.knownKeys(fileKeys);
            List<ReceiptLotCodec.Entry> existingReceipts=ReceiptLotCodec.decode(localReceipts==null?ReceiptLotCodec.EMPTY:ReceiptLotCodec.validate(localReceipts));
            List<ReceiptLotCodec.Entry> incomingReceipts=ReceiptLotCodec.decode(nexa.has(ReceiptLotCodec.KEY)?ReceiptLotCodec.validate(fileReceipts):ReceiptLotCodec.EMPTY);
            int localReceiptSales=0,fileReceiptSales=0,localMarks=0,fileMarks=0;
            for(ReceiptLotCodec.Entry e:existingReceipts){localReceiptSales+=e.lot.events.size();localMarks+=e.marks.size();}
            for(ReceiptLotCodec.Entry e:incomingReceipts){fileReceiptSales+=e.lot.events.size();fileMarks+=e.marks.size();}
            text.append("خریدهای مطابق رسید: فعلی ").append(existingReceipts.size()).append("، فایل ")
                .append(nexa.has(ReceiptLotCodec.KEY)?String.valueOf(incomingReceipts.size()):"ندارد")
                .append("؛ فروش‌ها: فعلی ").append(localReceiptSales).append("، فایل ")
                .append(nexa.has(ReceiptLotCodec.KEY)?String.valueOf(fileReceiptSales):"ندارد")
                .append("؛ ارزش‌های دستی: فعلی ").append(localMarks).append("، فایل ")
                .append(nexa.has(ReceiptLotCodec.KEY)?String.valueOf(fileMarks):"ندارد").append(". فقط مقایسه؛ هیچ اطلاعاتی تغییر نمی‌کند.\n");
            ReceiptLotCodec.restore(localReceipts,nexa.has(ReceiptLotCodec.KEY),fileReceipts);
        }catch(IllegalArgumentException blocked){
            text.append("خرید و فروش مطابق رسید: فایل یا سابقه فعلی نامعتبر یا ناقص است؛ بازیابی برای حفظ سابقه پذیرفته نمی‌شود.\n");
        }
        int missing=0,review=0,ambiguous=0;
        for(int i=0;i<KEYS.length;i++){
            String k=KEYS[i];
            if(CashValueFundCodec.KEY.equals(k)){
                if(nexa.has(k))CashValueFundCodec.validate(nexa.get(k));
                if(current.get(k)!=null)CashValueFundCodec.validate(current.get(k));
                if(!nexa.has(k))text.append("صندوق‌های مبلغی: در فایل نیست؛ بازیابی صندوق‌های فعلی را حفظ می‌کند.\n");
            }
            RecordStats s=compareRows(nexa.opt(k),current.get(k));
            if(s.source+s.current==0)continue;
            append(text,LABELS[i],nexa.has(k),s);
            missing+=s.missing;review+=s.review;ambiguous+=s.ambiguous;
        }
        boolean annualRestoreBlocked=false;
        if(root.has("annual_occasions")){
            JSONObject source=root.getJSONObject("annual_occasions");
            Object incomingAnnual=source.opt("items");String currentAnnual=annual.getString("items",null);
            annualRestoreBlocked=source.has("items")&&!OccasionRawCodec.portableValid(incomingAnnual);
            if(annualRestoreBlocked)text.append(ANNUAL_BLOCKED).append('\n');
            try{
                RecordStats s=compareRows(incomingAnnual,currentAnnual);
                append(text,"مناسبت‌های سالانه",true,s);
                missing+=s.missing;review+=s.review;ambiguous+=s.ambiguous;
            }catch(Exception invalidAnnual){
                // Only malformed incoming annual data gets a count-only comparison here.
                if(!annualRestoreBlocked)throw invalidAnnual;
                text.append("مناسبت‌های سالانه — تعداد خام فایل ").append(rawAnnualCount(incomingAnnual))
                    .append("، مقصد ").append(rawAnnualCount(currentAnnual)).append("؛ مقایسه شناسه‌ها ممکن نیست.\n");
            }
        }else text.append("مناسبت‌های سالانه: این بخش در فایل نیست؛ فعلی ").append(rows(annual.getString("items",null)).length()).append('\n');
        String currentFinance=(String)current.get(PersonalFinanceStore.KEY);
        if(currentFinance==null)currentFinance=PersonalFinanceStore.empty();
        PersonalFinanceStore.decode(currentFinance);
        JSONObject destFinance=new JSONObject(currentFinance);
        if(nexa.has(PersonalFinanceStore.KEY)){
            String sourceFinance=nexa.getString(PersonalFinanceStore.KEY);
            PersonalFinanceStore.decode(sourceFinance);JSONObject fileFinance=new JSONObject(sourceFinance);
            for(String key:new String[]{"entries","accounts","categories"}){
                RecordStats s=compareRows(fileFinance.getJSONArray(key).toString(),destFinance.getJSONArray(key).toString());
                append(text,key.equals("entries")?"تراکنش‌های دفتر درآمد و هزینه":key.equals("accounts")?"حساب‌های دفتر درآمد و هزینه":"دسته‌های دفتر درآمد و هزینه",true,s);
                missing+=s.missing;review+=s.review;ambiguous+=s.ambiguous;
            }
            text.append("بودجه‌های دفتر جدید: فایل ").append(fileFinance.getJSONObject("budgets").length()).append("، فعلی ").append(destFinance.getJSONObject("budgets").length()).append(" (فقط تعداد)\n");
        }else text.append("دفتر مستقل درآمد و هزینه در فایل نیست؛ فعلی ").append(destFinance.getJSONArray("entries").length()).append(" تراکنش. در بازیابی عمومی نسخه‌های قدیمی این دفتر حفظ می‌شود.\n");
        text.append("یادآور مرتبط با تولد و مناسبت: فایل ").append(LegacyOccasionView.count(nexa.opt("reminders"))).append("، فعلی ").append(LegacyOccasionView.count(current.get("reminders"))).append('\n');
        text.append("مخاطبان مجاز: فایل ").append(rows(silent.opt("allowed_contacts_json")).length()).append("، فعلی ").append(rows(calls.getString("allowed_contacts_json",null)).length()).append(" (فقط تعداد)\n");
        text.append("تاریخچه و سابقه بازار: فقط تعداد؛ بدون شناسه یکتا مقایسه رکوردی نمی‌شوند.\n");
        for(String k:new String[]{"history","iran_market_history"})text.append(k.equals("history")?"تاریخچه: ":"سابقه بازار: ").append(rows(nexa.opt(k)).length()).append(" / ").append(rows(current.get(k)).length()).append('\n');
        text.append("صندوق امن و عکس‌های واقعی به فایل‌های مستقل نیاز دارند.\nهیچ داده یا زمان‌بندی تغییر نکرد.");
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        ReminderRecoveryPlan reminders=ReminderRecoveryPlan.prepare(nexa.opt("reminders"),(String)current.get("reminders"),token,!encrypted);
        text.append("\nیادآور عادی غایب و قابل افزودن به حالت متوقف: ").append(reminders.count()).append(". رکوردهای وابسته، مبهم و موجود افزوده نمی‌شوند.");
        LedgerRecoveryPlan ledger=LedgerRecoveryPlan.prepare(nexa.opt("ledger_parties"),nexa.opt("ledger_entries"),
            (String)current.get("ledger_parties"),(String)current.get("ledger_entries"),token,!encrypted);
        text.append("\nدفتر بدهی و طلب (تومان): قابل افزودن بدون جایگزینی ").append(ledger.partyCount()).append(" طرف حساب و ").append(ledger.entryCount()).append(" تراکنش. مورد مبهم یا دارای اختلاف هویت و تراکنش مشکوک به تکرار اضافه نمی‌شود. دفتر مستقل درآمد و هزینه جدا است.");
        MedicineHistoryArchive.Plan medicineArchive;
        int sourceArchiveCount;
        try{
            sourceArchiveCount=nexa.has(MedicineHistoryArchive.KEY)?MedicineHistoryArchive.count(nexa.opt(MedicineHistoryArchive.KEY)):0;
            medicineArchive=MedicineHistoryArchive.prepare(nexa.opt("medicines"),nexa.opt("medicine_dose_logs"),
                (String)current.get("medicines"),(String)current.get("medicine_dose_logs"),(String)current.get(MedicineHistoryArchive.KEY),token,!encrypted);
        }catch(Exception e){reminders.discard();ledger.discard();throw e;}
        text.append("\nآرشیو جداگانهٔ سوابق تاریخی دارو: ").append(medicineArchive.archiveCount).append(" موجود، ")
            .append(medicineArchive.sourceCount).append(" سابقهٔ مصرف در فایل، ").append(medicineArchive.count())
            .append(" قابل افزودن به آرشیو (نه سابقهٔ فعال). موارد موجود، مبهم و ناسازگار افزوده نمی‌شوند.");
        if(nexa.has(MedicineHistoryArchive.KEY))text.append(" آرشیو مستقل در فایل: ").append(sourceArchiveCount).append(" رکورد؛ ادغام فقط در بازیابی عمومیِ بررسی‌شده.");
        if(medicineArchive.capacityBlocked)text.append(" ظرفیت اجازه افزودن کامل نمی‌دهد؛ هیچ سابقه‌ای حذف یا بریده نمی‌شود.");
        if(!SecurityGate.matches(token)){reminders.discard();ledger.discard();medicineArchive.discard();throw new IllegalStateException();}
        return new Result(text.toString(),(annualRestoreBlocked?ANNUAL_BLOCKED+" ":"")+"در فایل ولی شناسه در مقصد نیست: "+missing+"، نیازمند بررسی: "+review+"، شناسه نامعتبر/مبهم: "+ambiguous,reminders,ledger,medicineArchive,annualRestoreBlocked);
    }
    private static void append(StringBuilder out,String label,boolean present,RecordStats s){
        out.append(label).append(" — فایل ").append(present?String.valueOf(s.source):"ندارد").append("، مقصد ").append(s.current);
        out.append("؛ غایب در مقصد ").append(s.missing).append("، یکسان ").append(s.identical).append("، نیازمند بررسی ").append(s.review);
        out.append("، فقط مقصد ").append(s.currentOnly).append("، مبهم فایل ").append(s.ambiguous).append("، مبهم مقصد ").append(s.currentAmbiguous).append('\n');
    }
}
