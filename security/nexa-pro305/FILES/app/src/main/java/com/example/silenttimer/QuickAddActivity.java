package com.example.silenttimer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.text.TextWatcher;
import android.text.Editable;
import java.util.ArrayList;
import java.util.List;

/** Action-first registration menu. Existing routes, local recents and intent extras remain explicit. */
public class QuickAddActivity extends Activity {
    private static final String RECENT_PREFS="nexa_quick_routes",RECENT_KEY="recent_v1",STATE_QUERY="quick_task_query";
    private EditText filter;
    private LinearLayout routeList,recentHost;
    private TextView count;
    private boolean recentsExpanded=false;
    private int shownAppearance=-1;
    private ScrollView pageScroll;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);R03OrbitHomeUi.applyWindow(this);build(b==null?"":b.getString(STATE_QUERY,""));
    }
    @Override protected void onResume(){super.onResume();
        if(shownAppearance!=R03Appearance.signature(this)&&filter!=null){
            String q=filter.getText().toString();int y=pageScroll==null?0:pageScroll.getScrollY();
            build(q);if(pageScroll!=null)pageScroll.post(()->pageScroll.scrollTo(0,y));
        }else redrawRecents();
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString(STATE_QUERY,filter==null?"":filter.getText().toString());super.onSaveInstanceState(b);}
    private void build(String prior){
        shownAppearance=R03Appearance.signature(this);R03OrbitHomeUi.applyWindow(this);
        LinearLayout screen=new LinearLayout(this);screen.setOrientation(LinearLayout.VERTICAL);screen.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        screen.setBackgroundColor(R03OrbitHomeUi.bg(this));screen.setPadding(UiKit.dp(this,12),UiKit.dp(this,10),UiKit.dp(this,12),0);
        screen.addView(R03OrbitInternalUi.header(this,"ثبت سریع",v->finish()),UiKit.matchWrap(this,0,8));
        filter=R03OrbitFocusUi.field(this,new EditText(this),"چه چیزی می‌خواهی ثبت کنی؟");
        filter.setSingleLine(true);filter.setContentDescription("جستجوی نام فرم‌های ثبت سریع؛ نه اطلاعات شخصی");screen.addView(filter,UiKit.matchWrap(this,0,8));
        ScrollView sc=new ScrollView(this);pageScroll=sc;sc.setFillViewport(true);sc.setClipToPadding(false);
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);page.setPadding(0,0,0,UiKit.dp(this,16));sc.addView(page);
        screen.addView(sc,new LinearLayout.LayoutParams(-1,0,1f));
        recentHost=new LinearLayout(this);recentHost.setOrientation(LinearLayout.VERTICAL);page.addView(recentHost,UiKit.matchWrap(this,0,6));
        count=R03OrbitInternalUi.note(this,"");count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);page.addView(count,UiKit.matchWrap(this,0,6));
        routeList=new LinearLayout(this);routeList.setOrientation(LinearLayout.VERTICAL);page.addView(routeList);
        page.addView(R03OrbitInternalUi.heading(this,"مشاهدهٔ اطلاعات موجود"),UiKit.matchWrap(this,10,5));
        LinearLayout all=R03OrbitFocusUi.route(this,"همهٔ بخش‌ها","ابزارها و مدیریت اطلاعات");all.setOnClickListener(v->open(ModulesActivity.class,null));page.addView(all,UiKit.matchWrap(this,0,6));
        LinearLayout find=R03OrbitFocusUi.route(this,"جست‌وجوی سراسری","پیدا کردن اطلاعات ثبت‌شده");find.setOnClickListener(v->open(SearchActivity.class,null));page.addView(find,UiKit.matchWrap(this,0,6));
        LinearLayout timeline=R03OrbitFocusUi.route(this,"خط زمانی","موعدها و سوابق");timeline.setOnClickListener(v->open(TimelineActivity.class,null));page.addView(timeline,UiKit.matchWrap(this,0,6));
        LinearLayout nav=NexaPrimaryNav.render(this);LinearLayout.LayoutParams np=UiKit.matchWrap(this);np.setMargins(0,UiKit.dp(this,4),0,UiKit.dp(this,8));screen.addView(nav,np);
        setContentView(screen);
        filter.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int d){}
            public void onTextChanged(CharSequence s,int a,int b,int c){renderRoutes(s.toString());redrawRecents();}
            public void afterTextChanged(Editable e){}
        });
        filter.setText(prior);renderRoutes(prior);redrawRecents();screen.setFocusableInTouchMode(true);screen.requestFocus();
    }
    private void renderRoutes(String query){
        if(routeList==null)return;routeList.removeAllViews();int total=0;
        for(int g=1;g<=4;g++){
            boolean title=false;
            for(Item item:routes()){
                if(item.group!=g||!QuickRouteFilter.matches(item.id,item.label,item.detail,groupName(g),query))continue;
                if(!title){routeList.addView(R03OrbitInternalUi.heading(this,groupName(g)),UiKit.matchWrap(this,6,6));title=true;}
                routeList.addView(row(item),UiKit.matchWrap(this,0,6));total++;
            }
        }
        count.setText(R03HomeUi.faDigits(String.valueOf(total))+" مسیر از "+R03HomeUi.faDigits(String.valueOf(routes().length)));
        if(total==0)routeList.addView(R03OrbitInternalUi.note(this,"مسیر موردنظر پیدا نشد؛ عبارت دیگری را امتحان کن."),UiKit.matchWrap(this,5,4));
    }
    private static String groupName(int group){switch(group){case 1:return "مالی و پرداخت";case 2:return "برنامه و کارها";case 3:return "زندگی و پرونده‌ها";default:return "راه دیگر ثبت";}}
    private LinearLayout row(Item item){
        LinearLayout line=R03OrbitFocusUi.route(this,item.label,item.detail);
        line.setOnClickListener(v->open(item));return line;
    }
    static Item[] routes(){
        return new Item[]{
            new Item("personal_finance","ledger","ثبت درآمد یا هزینه","مبلغ، حساب و دستهٔ تراکنش",PersonalFinanceActivity.class,"bool",1),
            new Item("bills","bills","ثبت قبض یا قسط","مبلغ و سررسید پرداخت",BillsActivity.class,"bool",1),
            new Item("ledger","ledger","بدهی یا طلب","انتخاب طرف‌حساب و ورود مستقیم به فرم ثبت",LedgerActivity.class,"ledger",1),
            new Item("assets","assets","ثبت دارایی","اضافه کردن سرمایه و اموال",AssetsActivity.class,"bool",1),
            new Item("reminder","reminders","یادآور جدید","تاریخ، ساعت و تکرار",ReminderEditActivity.class,null,2),
            new Item("todo","lists","کار جدید","افزودن کار انجام‌دادنی",NexaListActivity.class,"todo",2),
            new Item("shopping","lists","قلم خرید جدید","افزودن به فهرست خرید",NexaListActivity.class,"shopping",2),
            new Item("occasion","occasions","مناسبت جدید","تولد و سالگرد",OccasionEditActivity.class,null,2),
            new Item("medicine","medicine","داروی جدید","باز کردن فرم دارو و هشدار مصرف",MedicineActivity.class,"medicine",3),
            new Item("docs","docs","مدرک جدید","اسناد و انقضا",DocsActivity.class,"bool",3),
            new Item("case","case","پرونده جدید","امور حقوقی",CaseActivity.class,"bool",3),
            new Item("homecare","home","سرویس خانه","نگهداری دوره‌ای",HomeCareActivity.class,"bool",3),
            new Item("vehicle","vehicle","وسیله نقلیه جدید","ثبت خودرو؛ سرویس و سوخت از دفترچه خودرو",GarageActivity.class,"bool",3),
            new Item("voice","voice","ثبت صوتی","ثبت فرمان با گفتار",VoiceQuickAddActivity.class,null,4)
        };
    }
    private void redrawRecents(){
        if(recentHost==null||filter==null)return;recentHost.removeAllViews();
        if(filter.length()>0){recentHost.setVisibility(View.GONE);return;}
        List<String> recent=QuickAccessRecentPolicy.recent(getSharedPreferences(RECENT_PREFS,MODE_PRIVATE).getString(RECENT_KEY,""));
        if(recent.isEmpty()){recentHost.setVisibility(View.GONE);return;}
        Button recentToggle=R03OrbitFocusUi.secondary(this,recentsExpanded?"بستن ثبت‌های اخیر":"ثبت‌های اخیر ("+R03HomeUi.faDigits(String.valueOf(recent.size()))+")  ⌄");recentToggle.setOnClickListener(v->{recentsExpanded=!recentsExpanded;redrawRecents();});recentHost.addView(recentToggle,UiKit.matchWrap(this,0,5));recentHost.setVisibility(View.VISIBLE);if(!recentsExpanded)return;
        LinearLayout header=new LinearLayout(this);header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.addView(R03OrbitInternalUi.heading(this,"ثبت‌های اخیر"),new LinearLayout.LayoutParams(0,-2,1f));
        Button clear=R03OrbitFocusUi.secondary(this,"پاک کردن");clear.setContentDescription("پاک کردن فقط فهرست مسیرهای اخیر");
        clear.setOnClickListener(v->R03QuickAddUi.dialog(this).setTitle("پاک کردن مسیرهای اخیر؟").setMessage("فقط فهرست دسترسی‌های اخیر پاک می‌شود؛ اطلاعات شما باقی می‌ماند.").setNegativeButton("انصراف",null).setPositiveButton("پاک کردن",(dialog,which)->{getSharedPreferences(RECENT_PREFS,MODE_PRIVATE).edit().remove(RECENT_KEY).apply();redrawRecents();}).show());
        header.addView(clear);recentHost.addView(header,UiKit.matchWrap(this,0,5));
        for(String id:recent)for(Item item:routes())if(item.id.equals(id)){recentHost.addView(row(item),UiKit.matchWrap(this,0,6));break;}
        recentHost.setVisibility(recentHost.getChildCount()>1?View.VISIBLE:View.GONE);
    }
    private void open(Item item){
        String saved=getSharedPreferences(RECENT_PREFS,MODE_PRIVATE).getString(RECENT_KEY,"");
        getSharedPreferences(RECENT_PREFS,MODE_PRIVATE).edit().putString(RECENT_KEY,QuickAccessRecentPolicy.remember(saved,item.id)).apply();
        Intent launch=intentFor(this,item.target,item.quick);
        // Only the visible "قلم خرید جدید" action requests a direct item. Legacy/voice shopping remains list creation.
        if("shopping".equals(item.id)&&item.target==NexaListActivity.class&&"shopping".equals(item.quick))
            launch.putExtra(NexaListActivity.EXTRA_DIRECT_SHOPPING_ITEM,true);
        startActivity(launch);
    }
    private void open(Class<?> cls,String quick){startActivity(intentFor(this,cls,quick));}
    static Intent intentFor(Context context,Class<?> cls,String quick){
        Intent intent=new Intent(context,cls);
        if("shopping".equals(quick)||"todo".equals(quick))intent.putExtra("quick_add",quick);
        else if("bool".equals(quick))intent.putExtra("quick_add",true);
        else if("medicine".equals(quick)&&cls==MedicineActivity.class){intent.putExtra("quick_add",true);intent.putExtra("nexa_direct_medicine_form",true);}
        else if("ledger".equals(quick)&&cls==LedgerActivity.class)intent.putExtra(LedgerActivity.EXTRA_REGISTER_ENTRY,true);
        return intent;
    }
    static final class Item{
        final String id,icon,label,detail,quick;final Class<?> target;final int group;
        Item(String id,String icon,String label,String detail,Class<?> target,String quick,int group){this.id=id;this.icon=icon;this.label=label;this.detail=detail;this.target=target;this.quick=quick;this.group=group;}
    }
}
