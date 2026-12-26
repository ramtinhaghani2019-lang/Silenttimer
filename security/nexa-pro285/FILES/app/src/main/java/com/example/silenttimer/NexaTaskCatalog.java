package com.example.silenttimer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A task-oriented presentation of the immutable 23-route ModulesCatalog. */
final class NexaTaskCatalog {
    private NexaTaskCatalog(){}
    static final String[] GROUPS={"همه","مالی و پرداخت","برنامه و کارها","زندگی روزمره","اسناد و پرونده‌ها","گوشی و حریم خصوصی"};
    static final String[] DETAILS={"تمام ابزارهای نکسا","خرج، بدهی، قسط و سرمایه","موعدها، یادآورها و کارها","سلامت، خودرو، خانه و هوا","مدارک، مخاطبان و فایل‌ها","تمرکز، امنیت و تنظیمات"};
    static final class Entry {
        final ModulesCatalog.Item source;final int group;final String title,detail,icon;
        Entry(ModulesCatalog.Item source,int group,String title,String detail,String icon){this.source=source;this.group=group;this.title=title;this.detail=detail;this.icon=icon;}
    }
    // Explicit per-route definitions; adding a module without a task group fails loudly.
    private static Entry map(ModulesCatalog.Item i){
        Class<?> c=i.destination;
        if(c==PersonalFinanceActivity.class)return new Entry(i,1,"درآمد و هزینه","ثبت پول ورودی و خروجی، بودجه و حساب‌ها","ledger");
        if(c==AssetsActivity.class)return new Entry(i,1,"دارایی‌ها","سرمایه، طلا و اموال","assets");
        if(c==LedgerActivity.class)return new Entry(i,1,"بدهی و طلب","دفتر اشخاص، دریافت و پرداخت","ledger");
        if(c==BillsActivity.class)return new Entry(i,1,"قبض و قسط","پرداخت‌ها، سررسید و یادآوری","bills");
        if(c==RemindersActivity.class)return new Entry(i,2,"یادآورها","هشدارهای زمان‌دار و تکرارشونده","reminders");
        if(c==AnnualOccasionsActivity.class)return new Entry(i,2,"مناسبت‌ها","تولد، سالگرد و رویداد سالانه","occasions");
        if(c==NexaListActivity.class)return new Entry(i,2,"کارها و خرید","فهرست کارهای انجام‌دادنی و خرید","lists");
        if(c==TimelineActivity.class)return new Entry(i,2,"خط زمانی","موعدهای گذشته و آینده در یک مسیر","timeline");
        if(c==MedicineActivity.class)return new Entry(i,3,"دارو و سلامت","ثبت دارو، پزشک و پیگیری مصرف","medicine");
        if(c==GarageActivity.class)return new Entry(i,3,"خودرو و سرویس","وسایل نقلیه، کیلومتر، سوخت و سرویس","vehicle");
        if(c==HomeCareActivity.class)return new Entry(i,3,"نگهداری خانه","تعمیرات و کارهای دوره‌ای","home");
        if(c==WeatherActivity.class)return new Entry(i,3,"هواشناسی","وضعیت و پیش‌بینی هوا","weather");
        if(c==DocsActivity.class)return new Entry(i,4,"مدارک و انقضا","گواهینامه، سند و تاریخ پایان اعتبار","docs");
        if(c==SharedEntitiesActivity.class)return new Entry(i,4,"اشخاص و حساب‌ها","فروشنده، بانک، مخاطب و کارت","shared");
        if(c==CaseActivity.class)return new Entry(i,4,"پرونده‌های حقوقی","پرونده، دادگاه و موعد جلسه","case");
        if(c==FileCenterActivity.class)return new Entry(i,4,"فایل و فاکتور","پیوست، عکس و فاکتورهای ذخیره‌شده","files");
        if(c==SearchActivity.class)return new Entry(i,4,"جست‌وجوی سراسری","پیدا کردن اطلاعات در بخش‌های مختلف","search");
        if(c==SilentHubActivity.class)return new Entry(i,5,"سکوت و تمرکز","تایمر، پروفایل و تماس‌های مجاز","silent");
        if(c==BatteryGuardActivity.class)return new Entry(i,5,"باتری و شارژ","هشدار شارژ و باتری","battery");
        if(c==EmergencyActivity.class)return new Entry(i,5,"کارت اضطراری","مخاطبان ضروری و نمایش اختیاری","emergency");
        if(c==VaultActivity.class)return new Entry(i,5,"خزانهٔ امن","حریم خصوصی و اطلاعات محرمانه","vault");
        if(c==HistoryActivity.class)return new Entry(i,5,"تاریخچهٔ فعالیت","سوابق فعالیت‌های ثبت‌شده","history");
        if(c==SettingsActivity.class)return new Entry(i,5,"تنظیمات","ظاهر، پشتیبان‌گیری و تنظیمات برنامه","settings");
        throw new IllegalStateException("Task category missing for "+c.getSimpleName());
    }
    static List<Entry> all(){
        List<Entry> list=new ArrayList<>();
        for(ModulesCatalog.Item i:ModulesCatalog.ALL)list.add(map(i));
        return Collections.unmodifiableList(list);
    }
    static List<Entry> filter(String query,int group){
        List<Entry> result=new ArrayList<>();
        for(Entry entry:all())if((group==0||entry.group==group)&&FeatureSearch.matches(entry.title,entry.source.title+" "+entry.source.aliases+" "+entry.detail,GROUPS[entry.group],query))result.add(entry);
        return Collections.unmodifiableList(result);
    }
    static Entry byClassName(String name){
        for(Entry entry:all())if(entry.source.destination.getName().equals(name))return entry;
        return null;
    }
}
