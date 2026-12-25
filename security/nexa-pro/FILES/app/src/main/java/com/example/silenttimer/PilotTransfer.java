package com.example.silenttimer;

import android.content.Context;
import java.util.*;
import org.json.*;

/** Single-use review of the exact authenticated payload. No cleartext file or saved state. */
final class PilotTransfer {
    private static final String[] SECTIONS={"nexa","silent","annual_occasions"};
    private static final String[] KEYS={"assets","reminders","documents","cases","ledger_entries","todos","vehicles"};
    private static final String[] LABELS={"دارایی‌ها","یادآورها","اسناد","پرونده‌ها","ثبت‌های دفتر حساب","کارها","خودروها"};
    private final long token;
    private String plain;
    private final List<Map<String,?>> before=new ArrayList<>();
    final String summary;
    final int keyCount;
    private PilotTransfer(Context c,String decrypted,long session)throws Exception{
        token=session;
        JSONObject root=new JSONObject(decrypted);
        if(!Integer.valueOf(2).equals(root.get("schema")))throw new IllegalArgumentException();
        StringBuilder message=new StringBuilder("تعداد رکوردها در مقصد و پشتیبان\n");
        int incoming=0,removed=0;
        for(int i=0;i<3;i++){
            Map<String,?> current=PortableBackupPolicy.portable(i,NexaStore.portableStore(c,i).getAll());
            before.add(current);
            if(i==2&&!root.has(SECTIONS[i]))continue;
            Map<String,Object> next=NexaStore.decodePortable(i,root.getJSONObject(SECTIONS[i]),current);
            incoming+=next.size();
            for(String key:current.keySet())if(!next.containsKey(key))removed++;
            if(i==0){
                boolean hasFinance=root.getJSONObject(SECTIONS[i]).has(PersonalFinanceStore.KEY);
                if(!hasFinance)message.append("دفتر درآمد و هزینه در این فایل نیست و در مقصد حفظ می‌شود.\n");
                else{int from=financeCount(current.get(PersonalFinanceStore.KEY)),to=financeCount(next.get(PersonalFinanceStore.KEY));message.append("دفتر درآمد و هزینه • فعلی ").append(from).append("، ورودی ").append(to).append('\n');}
            }
            if(i==0)for(int k=0;k<KEYS.length;k++){
                int from=count(current.get(KEYS[k])),to=count(next.get(KEYS[k]));
                if(from+to>0||k<2)message.append(LABELS[k]).append("  •  فعلی ").append(from).append("، ورودی ").append(to).append('\n');
            }
        }
        HomeTransfer home=HomeTransfer.read(root);
        if(home!=null){
            for(int i=3;i<=4;i++)before.add(PortableBackupPolicy.portable(i,NexaStore.portableStore(c,i).getAll()));
            message.append(home.summary).append('\n');
        }else message.append("این فایل چیدمان ندارد. تنظیمات صفحه اصلی مقصد حفظ می‌شود.\n");
        if(incoming==0)throw new IllegalArgumentException();
        keyCount=incoming;
        summary=message.append("\nتعداد کلیدهای عمومی ورودی ").append(incoming)
            .append("\nکلیدهای فعلی که در فایل نیستند و حذف می‌شوند ").append(removed)
            .append("\n\nتمام داده‌های عمومی مقصد جایگزین می‌شوند. اگر در پایلوت اطلاعات داری، ابتدا از آن پشتیبان بگیر. برنامه قبلی تغییر نمی‌کند. صندوق امن، تصاویر، رمز ورود و تنظیمات بازیابی منتقل نمی‌شوند.").toString();
        plain=decrypted;
    }
    private static int financeCount(Object value)throws Exception{return value==null?0:PersonalFinanceStore.decode((String)value).entries.size();}
    private static int count(Object value)throws Exception{
        return value==null?0:new JSONArray((String)value).length();
    }
    static PilotTransfer review(Context c,String raw,String password,long token)throws Exception{
        if(!SecurityGate.matches(token)||!PortableBackupUtil.encrypted(raw))throw new IllegalArgumentException();
        String plain=PortableBackupUtil.open(raw,password);
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return new PilotTransfer(c,plain,token);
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
