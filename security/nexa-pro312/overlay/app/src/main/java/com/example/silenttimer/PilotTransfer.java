package com.example.silenttimer;

import android.content.Context;
import java.util.*;
import org.json.*;

/** Single-use review of the exact authenticated payload. No cleartext file or saved state. */
final class PilotTransfer {
    private static final String[] SECTIONS={"nexa","silent","annual_occasions"};
    private static final String[] KEYS={"assets","reminders","documents","cases","ledger_entries","todos","vehicles","ledger_parties","bills","bank_cards","shopping","shopping_lists","shopping_receipts","shopping_sellers","home_items","services","fuels","medicines","medicine_dose_logs","doctors","profiles","schedules","history","iran_market_history",CashValueFundCodec.KEY};
    private static final String[] LABELS={"دارایی‌ها","یادآورها","اسناد","پرونده‌ها","ثبت‌های دفتر حساب","کارها","خودروها","طرف‌های حساب","قبض‌ها","کارت‌های بانکی","اقلام خرید","فهرست‌های خرید","ثبت فاکتور (نه تصویر)","فروشنده‌ها","نگهداری خانه","سرویس خودرو","سوخت","داروها","سابقه مصرف دارو","پزشکان","پروفایل‌ها","برنامه‌ها","تاریخچه","سوابق بازار","صندوق‌های مبلغی"};
    private final long token;
    private String plain;
    private final List<Map<String,?>> before=new ArrayList<>();
    final String summary;
    final int keyCount;
    final String healthSummary;
    private PilotTransfer(Context c,String decrypted,long session,boolean general,boolean unencrypted)throws Exception{
        token=session;
        JSONObject root=new JSONObject(decrypted);
        if(!general&&!Integer.valueOf(2).equals(root.get("schema")))throw new IllegalArgumentException();
        if(general&&root.has("schema")&&!Integer.valueOf(1).equals(root.get("schema"))&&!Integer.valueOf(2).equals(root.get("schema")))throw new IllegalArgumentException();
        StringBuilder message=new StringBuilder("تعداد رکوردها در مقصد و پشتیبان\n");
        int incoming=0,removed=0;
        String financeHealth="";
        if(unencrypted)message.append("هشدار: فایل قدیمی بدون رمز است؛ اصالت فایل با رمزگذاری تأیید نمی‌شود.\n");
        for(int i=0;i<3;i++){
            Map<String,?> current=PortableBackupPolicy.portable(i,NexaStore.portableStore(c,i).getAll());
            before.add(current);
            if(i==2&&!root.has(SECTIONS[i])){message.append("فایل مناسبت‌های سالانه ندارد؛ داده فعلی این بخش حفظ می‌شود.\n");continue;}
            JSONObject section=root.getJSONObject(SECTIONS[i]);
            boolean hasFinance=i==0&&section.has(PersonalFinanceStore.KEY);
            FinanceBackupStats archive=i==0?stats(section.opt(PersonalFinanceStore.KEY),section.opt("reminders")):null;
            Map<String,Object> next=NexaStore.decodePortable(i,section,current);
            incoming+=next.size();
            for(String key:current.keySet())if(!next.containsKey(key))removed++;
            if(i==0){
                FinanceBackupStats currentFinance=stats(current.get(PersonalFinanceStore.KEY),current.get("reminders"));
                FinanceBackupStats afterFinance=stats(next.get(PersonalFinanceStore.KEY),next.get("reminders"));
                message.append("دفتر درآمد و هزینه فعلی: ").append(currentFinance.ledgerSummary()).append('\n');
                if(!hasFinance){
                    message.append("دفتر درآمد و هزینه در این فایل نیست و در مقصد حفظ می‌شود؛ یادآورهای وابستهٔ معتبر نیز حفظ می‌شوند.\n");
                    financeHealth="دفتر مالی در فایل نیست (داده موجود حفظ می‌شود)";
                }else{
                    message.append("دفتر مالی فایل: ").append(archive.ledgerSummary()).append('\n');
                    financeHealth=archive.entries+" تراکنش مالی، "+archive.links+" یادآور وابسته";
                    if(archive.entries==0&&currentFinance.entries>0)message.append("هشدار: دفتر مالی ورودی خالی است؛ تراکنش‌های فعلی جایگزین می‌شوند.\n");
                }
                message.append("یادآور مالی فعلی: ").append(currentFinance.reminderSummary()).append('\n');
                message.append("یادآور مالی پس از بازیابی: ").append(afterFinance.reminderSummary()).append('\n');
                int removedLinks=archive.links-(hasFinance?afterFinance.links:0);
                if(removedLinks>0){message.append("یادآورهای فاقد تراکنش در فایل که وارد نمی‌شوند: ").append(removedLinks).append('\n');financeHealth+="، "+removedLinks+" پیوند فاقد تراکنش";}
                if(afterFinance.duplicates>0){message.append("هشدار: ").append(afterFinance.duplicates).append(" پیوند تکراری در نتیجه نیازمند بررسی است.\n");financeHealth+="، پیوند تکراری نیازمند بررسی";}
                message.append("زمان آینده به معنی تضمین تحویل اعلان نیست. اعلان گذشته بازپخش نمی‌شود.\n");
            }
            if(i==0){
                message.append("\nجزئیات تعداد رکوردها: فعلی ← فایل ← پس از بازیابی\n");
                for(int k=0;k<KEYS.length;k++){
                    String key=KEYS[k];
                    int from=count(current.get(key)),file=count(section.opt(key)),to=count(next.get(key));
                    if(from+file+to>0||k<2||CashValueFundCodec.KEY.equals(key)){
                        message.append(LABELS[k]).append("  •  فعلی ").append(from).append("، ورودی ");
                        if(!section.has(key))message.append("در فایل نیست");else message.append(file);
                        message.append("، پس از بازیابی ").append(to).append('\n');
                        if(from>to)message.append("هشدار: تعداد مقصد کاهش می‌یابد.\n");
                    }
                }
                message.append("صندوق‌های مبلغی: در نبود این کلید، صندوق‌های مقصد حفظ می‌شوند. در صورت وجود کلید (حتی خالی)، داده‌ها پس از تأیید بازیابی جایگزین می‌شوند.\n");
                Object receiptBefore=current.get(ReceiptLotCodec.KEY),receiptFile=section.opt(ReceiptLotCodec.KEY),receiptAfter=next.get(ReceiptLotCodec.KEY);
                message.append("خریدهای مطابق رسید: فعلی ").append(receiptCount(receiptBefore))
                    .append("، فایل ").append(section.has(ReceiptLotCodec.KEY)?String.valueOf(receiptCount(receiptFile)):"ندارد")
                    .append("، پس از بازیابی ").append(receiptCount(receiptAfter)).append(". حذف سابقه یا تغییر خرید قبلی پذیرفته نمی‌شود.\n");
                message.append("فروش‌های مطابق رسید: فعلی ").append(receiptSaleCount(receiptBefore))
                    .append("، فایل ").append(section.has(ReceiptLotCodec.KEY)?String.valueOf(receiptSaleCount(receiptFile)):"ندارد")
                    .append("، پس از بازیابی ").append(receiptSaleCount(receiptAfter)).append(".\n");
                message.append("ثبت‌های ارزش دستی: فعلی ").append(receiptMarkCount(receiptBefore))
                    .append("، فایل ").append(section.has(ReceiptLotCodec.KEY)?String.valueOf(receiptMarkCount(receiptFile)):"ندارد")
                    .append("، پس از بازیابی ").append(receiptMarkCount(receiptAfter)).append(".\n");
                int saleBefore=AssetSaleHistory.validateAll(current.get("assets")),saleFile=AssetSaleHistory.validateAll(section.opt("assets")),saleAfter=AssetSaleHistory.validateAll(next.get("assets"));
                message.append("فروش‌های دارای تاریخ واقعی: فعلی ").append(saleBefore).append("، فایل ").append(saleFile)
                    .append("، پس از بازیابی ").append(saleAfter).append(". حذف یا جایگزینی سابقهٔ ثبت‌شده با نسخه ناقص پذیرفته نمی‌شود.\n");
                int archiveFrom=count(current.get(MedicineHistoryArchive.KEY)),archiveFile=count(section.opt(MedicineHistoryArchive.KEY)),archiveTo=count(next.get(MedicineHistoryArchive.KEY));
                message.append("آرشیو سابقهٔ تاریخی دارو (جدا از گزارش و اعلان): فعلی ").append(archiveFrom)
                    .append("، فایل ").append(section.has(MedicineHistoryArchive.KEY)?String.valueOf(archiveFile):"ندارد")
                    .append("، پس از بازیابی ").append(archiveTo).append(". فقط ادغام بدون حذف یا جایگزینی؛ فایل قدیمی یا خالی آرشیو فعلی را حفظ می‌کند.\n");
                int legacyFile=LegacyOccasionView.count(section.opt("reminders")),legacyAfter=LegacyOccasionView.count(next.get("reminders"));
                if(legacyFile+legacyAfter>0)message.append("یادآورهای مرتبط با تولد و مناسبت (جدا از مناسبت سالانه): فایل ").append(legacyFile).append("، پس از بازیابی ").append(legacyAfter).append(". موعد و تکرار اصلی حفظ می‌شود.\n");
            }else if(i==1){
                int from=count(current.get("allowed_contacts_json")),file=count(section.opt("allowed_contacts_json")),to=count(next.get("allowed_contacts_json"));
                message.append("مخاطبان مجاز: فعلی ").append(from).append("، فایل ").append(section.has("allowed_contacts_json")?String.valueOf(file):"ندارد").append("، پس از بازیابی ").append(to).append('\n');
                if(from>to)message.append("هشدار: مخاطبان مجاز مقصد کاهش می‌یابند.\n");
            }else if(i==2){
                int from=count(current.get("items")),file=count(section.opt("items")),to=count(next.get("items"));
                message.append("مناسبت‌های سالانه: فعلی ").append(from).append("، فایل ").append(file).append("، پس از بازیابی ").append(to).append('\n');
                if(file==0)message.append("بخش مناسبت‌های سالانه فایل خالی است؛ یادآورهای عادی جداگانه بررسی می‌شوند.\n");
                if(from>to)message.append("هشدار: مناسبت‌های سالانه فعلی جایگزین می‌شوند.\n");
            }
        }
        HomeTransfer home=HomeTransfer.read(root);
        if(home!=null){
            for(int i=3;i<=4;i++)before.add(PortableBackupPolicy.portable(i,NexaStore.portableStore(c,i).getAll()));
            message.append(home.summary).append('\n');
        }else message.append("این فایل چیدمان ندارد. تنظیمات صفحه اصلی مقصد حفظ می‌شود.\n");
        if(incoming==0&&!general)throw new IllegalArgumentException();
        keyCount=incoming;
        healthSummary=incoming+" کلید عمومی پس از بررسی • "+financeHealth;
        summary=message.append("\nتعداد کلیدهای عمومی پس از بررسی ").append(incoming)
            .append("\nکلیدهای فعلی که در فایل نیستند و حذف می‌شوند ").append(removed)
            .append("\n\nداده‌های عمومی مقصد جایگزین می‌شوند (به‌جز آرشیو تاریخی دارو و سوابق خرید و فروش مطابق رسید که با قواعد حفظ تاریخچه بررسی می‌شوند). اگر اطلاعاتی داری، ابتدا از آن پشتیبان بگیر. فقط اطلاعات همین برنامه تغییر می‌کند. صندوق امن، تصاویر، رمز ورود و تنظیمات بازیابی منتقل نمی‌شوند.").toString();
        plain=decrypted;
    }
    private static FinanceBackupStats stats(Object book,Object reminders)throws Exception{
        PersonalFinance.Book b=book==null?new PersonalFinance.Book():PersonalFinanceStore.decode((String)book);
        JSONArray array=new JSONArray(reminders==null?"[]":(String)reminders);
        List<FinanceBackupStats.Link> links=new ArrayList<>();
        for(int i=0;i<array.length();i++){
            JSONObject row=array.getJSONObject(i);
            String source=row.optString("sourceKey");
            if(FinanceReminderPolicy.owned(source))links.add(new FinanceBackupStats.Link(source,row.optBoolean("active",true)&&!row.optBoolean("done",false),row.optLong("when",0)));
        }
        return new FinanceBackupStats(b,links,System.currentTimeMillis());
    }
    private static int receiptCount(Object raw){
        return raw==null?0:ReceiptLotCodec.decode(ReceiptLotCodec.validate(raw)).size();
    }
    private static int receiptSaleCount(Object raw){
        if(raw==null)return 0;int n=0;
        for(ReceiptLotCodec.Entry e:ReceiptLotCodec.decode(ReceiptLotCodec.validate(raw)))n+=e.lot.events.size();
        return n;
    }
    private static int receiptMarkCount(Object raw){
        if(raw==null)return 0;int n=0;
        for(ReceiptLotCodec.Entry e:ReceiptLotCodec.decode(ReceiptLotCodec.validate(raw)))n+=e.marks.size();
        return n;
    }
    private static int count(Object value)throws Exception{
        return value==null?0:new JSONArray((String)value).length();
    }
    static PilotTransfer review(Context c,String raw,String password,long token)throws Exception{
        if(!SecurityGate.matches(token)||!PortableBackupUtil.encrypted(raw))throw new IllegalArgumentException();
        String plain=PortableBackupUtil.open(raw,password);
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return new PilotTransfer(c,plain,token,false,false);
    }
    static PilotTransfer reviewGeneral(Context c,String raw,String password,long token)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalArgumentException();
        boolean sealed=PortableBackupUtil.encrypted(raw);
        String plain=sealed?PortableBackupUtil.open(raw,password):raw;
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return new PilotTransfer(c,plain,token,true,!sealed);
    }
    synchronized void discard(){plain=null;before.clear();}
    synchronized boolean apply(Context c){
        if(plain==null)return false;
        try{
            synchronized(NexaStore.class){
                if(!SecurityGate.matches(token))return false;
                for(int i=0;i<before.size();i++)
                    if(!before.get(i).equals(PortableBackupPolicy.portable(i,NexaStore.portableStore(c,i).getAll())))return false;
                return NexaStore.importJson(c,plain,token,true);
            }
        }finally{discard();}
    }
}
