package com.example.silenttimer;
import android.provider.Settings;
import android.os.PowerManager;
import android.app.NotificationManager;
import android.app.AlarmManager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.Manifest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQ_APP_UNLOCK=810;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean startupDone=false;
    private boolean permissionRepairShown=false;
    private boolean awaitingUnlock=false;
    private RingTimerView ring;
    private TextView heroTime,heroState,heroSub,todaySummary,attentionSummary,nextReminderSummary,nextOccasionSummary;
    private LinearLayout attentionCard;
    private android.widget.ProgressBar focusProgress;
    private TextView financeDebtValue,financeCreditValue,financeReceiptValue,financePaymentValue;
    private TextView personalExpenseValue,personalBudgetValue,orbitReminderCount,orbitTodoCount,orbitBudgetPercent;
    private android.widget.ProgressBar orbitBudgetProgress;
    private Button stopTimerButton;
    private long lastOverviewRefresh=0L;
    private long lastFinanceRefresh=0L;

    private final Runnable ticker=new Runnable(){
        @Override public void run(){
            long before=System.currentTimeMillis();
            refresh();
            handler.postDelayed(this,HomeRefreshGate.delay(before,AppPrefs.getEndAt(MainActivity.this),
                lastOverviewRefresh,lastFinanceRefresh));
        }
    };

    @Override
    protected void onCreate(Bundle b){
        super.onCreate(b);
        UiKit.applyWindow(this);
        R03HomeUi.applyWindow(this);
        AppPrefs.applyLaunchSafetyMigration(this);
        continueStartup();
    }

    boolean waitingForSecurityUnlock(){return awaitingUnlock;}
    private void continueStartup(){
        if(startupDone||isFinishing())return;
        if(NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked()){
            getWindow().getDecorView().setVisibility(android.view.View.INVISIBLE);
            if(!awaitingUnlock){
                awaitingUnlock=true;
                startActivityForResult(new Intent(this,UnlockActivity.class),REQ_APP_UNLOCK);
            }
            return;
        }
        startupDone=true;
        boolean first=!AppPrefs.isSetupCompleted(this);
        if(!first)ensureMonitor();
        build();
        if(!NexaStore.accountConfigured(this)){
            startActivityForResult(new Intent(this,AccountSetupActivity.class),811);
        }else if(first){
            startPermissionSetup();
        }
    }

    private void startPermissionSetup(){
        Intent i=new Intent(this,SettingsActivity.class);
        i.putExtra(SettingsActivity.EXTRA_START_SETUP,true);
        startActivity(i);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==REQ_APP_UNLOCK){
            awaitingUnlock=false;
            if(result==RESULT_OK&&SecurityGate.isUnlocked()){getWindow().getDecorView().setVisibility(android.view.View.VISIBLE);continueStartup();}
            else finish();
            return;
        }
        if(request==811){
            if(!NexaStore.accountConfigured(this)){
                // Keep setup mandatory without saving an incomplete/invalid profile.
                finish();return;
            }
            if(!AppPrefs.isSetupCompleted(this))startPermissionSetup();
        }
    }

    private boolean watchingTimer;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener timerListener=(prefs,key)->{
        if(watchingTimer&&(key==null||"end_at".equals(key))){
            handler.removeCallbacks(ticker);
            handler.post(ticker);
        }
    };

    @Override protected void onResume(){
        super.onResume();
        if(startupDone&&NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked()){getWindow().getDecorView().setVisibility(android.view.View.INVISIBLE);if(!awaitingUnlock){awaitingUnlock=true;startActivityForResult(new Intent(this,UnlockActivity.class),REQ_APP_UNLOCK);}return;}
        if(awaitingUnlock)return;
        if(schedule!=null){
            schedule=HomeSchedule.load(this);
            syncHome(true);
        }
        watchingTimer=true;
        AppPrefs.prefs(this).registerOnSharedPreferenceChangeListener(timerListener);
        lastFinanceRefresh=0;
        lastOverviewRefresh=0;
        handler.removeCallbacks(ticker);
        checkedMinute=Long.MIN_VALUE;
        handler.post(ticker);
        TodayNotificationManager.refresh(this);
        handler.removeCallbacks(updateBadge);
        handler.post(updateBadge);
        handler.postDelayed(this::checkCriticalPermissions,450);
    }

    /**
     * Special Android permissions cannot legally be made permanent by an app.
     * Nexa therefore verifies the real OS state on every foreground entry and,
     * if Android/One UI has revoked one, opens the existing guided repair flow.
     */
    private void checkCriticalPermissions(){
        if(isFinishing()||!AppPrefs.isSetupCompleted(this)||permissionRepairShown)return;
        NotificationManager nm=(NotificationManager)getSystemService(android.content.Context.NOTIFICATION_SERVICE);
        AlarmManager am=(AlarmManager)getSystemService(android.content.Context.ALARM_SERVICE);
        PowerManager pm=(PowerManager)getSystemService(android.content.Context.POWER_SERVICE);
        boolean notifications=Build.VERSION.SDK_INT<33||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED;
        boolean exact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms();
        boolean full=Build.VERSION.SDK_INT<34||nm.canUseFullScreenIntent();
        boolean battery=pm.isIgnoringBatteryOptimizations(getPackageName());
        boolean dnd=nm.isNotificationPolicyAccessGranted();
        if(notifications&&exact&&full&&battery&&dnd)return;
        permissionRepairShown=true;
        new android.app.AlertDialog.Builder(this)
            .setTitle("یک دسترسی Nexa غیرفعال شده")
            .setMessage("Android یا One UI یکی از دسترسی‌های ضروری هشدارها را غیرفعال کرده است. Nexa خودش هیچ دسترسی تأییدشده‌ای را حذف نمی‌کند. برای حفظ هشدار دارو، یادآورها و Lock Screen، وضعیت واقعی سیستم را دوباره تأیید کن.")
            .setPositiveButton("بررسی و فعال‌سازی",(d,w)->{Intent i=new Intent(this,SettingsActivity.class);i.putExtra(SettingsActivity.EXTRA_START_SETUP,true);startActivity(i);})
            .setNegativeButton("بعداً",null)
            .show();
    }

    private Button inboxBadge;
    static String badgeLabel(int count){
        return count<=0?"اعلان‌ها":String.format(new Locale("fa"),"اعلان‌ها • %d",count);
    }
    private final Runnable updateBadge=new Runnable(){
        @Override public void run(){
            if(inboxBadge==null||awaitingUnlock||isFinishing()||isDestroyed())return;
            int count=-1;
            try{
                AlertInbox.Snapshot snap=AlertInbox.active(MainActivity.this);
                android.content.SharedPreferences p=getSharedPreferences(AlertInbox.STORE,0);
                snap.clearAbsent(p);
                count=snap.totalNew(p);
            }catch(RuntimeException ignored){}
            inboxBadge.setText(badgeLabel(count));
            inboxBadge.setTextColor(count>0?R03OrbitHomeUi.actionColor(MainActivity.this):R03OrbitHomeUi.titleColor(MainActivity.this));
            String description=count<0?"مرکز اعلان‌ها، شمارش در دسترس نیست":
                String.format(new Locale("fa"),"مرکز اعلان‌ها، %d اعلان جدید",count);
            inboxBadge.setContentDescription(description);
            handler.postDelayed(this,30000L);
        }
    };
    @Override protected void onPause(){
        handler.removeCallbacks(updateBadge);
        if(inboxBadge!=null)inboxBadge.setText(badgeLabel(0));
        handler.removeCallbacks(ticker);
        watchingTimer=false;
        AppPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(timerListener);
        super.onPause();
    }

    /** Build 188: information-first home screen. All destinations and data sources are preserved.
     * Native layouts reflow for small screens and large Android font scales. */
    private void build(){
        LinearLayout screen=new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        screen.setBackgroundColor(R03OrbitHomeUi.bg(this));
        R03OrbitHomeUi.applyWindow(this);
        homeSections=null; sectionViews.clear(); shownMode=null;
        lastFinanceRefresh=0L; lastOverviewRefresh=0L;

        ScrollView sc=new ScrollView(this);
        homeScroll=sc;
        sc.setFillViewport(true);
        sc.setVerticalScrollBarEnabled(false);
        sc.setClipToPadding(false);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(UiKit.dp(this,12),UiKit.dp(this,10),UiKit.dp(this,12),UiKit.dp(this,10));
        sc.addView(root);

        // Premium masthead with genuine date and unchanged action routes.
        LinearLayout masthead=R03OrbitHomeUi.masthead(this);
        LinearLayout head=new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout brand=new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView logo=R03OrbitHomeUi.heroTitle(this,"نکسا پرو",23f);
        brand.addView(R03OrbitHomeUi.overline(this,R03Appearance.isOrbit(this)?"NEXA  /  ORBIT":"NEXA  /  CLASSIC"));
        brand.addView(logo);
        TextView brandCaption=R03OrbitHomeUi.heroDetail(this,"مدیریت هوشمند زندگی");
        brandCaption.setTextSize(11.5f);
        brand.addView(brandCaption);
        head.addView(brand,new LinearLayout.LayoutParams(0,-2,1f));
        android.widget.FrameLayout mic=R03OrbitHomeUi.heroAction(this,"voice","ثبت با صدا");
        mic.setOnClickListener(v->startActivity(new Intent(this,VoiceQuickAddActivity.class)));
        head.addView(mic,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        android.widget.FrameLayout globalSearch=R03OrbitHomeUi.heroAction(this,"search","جست‌وجوی سراسری");
        globalSearch.setOnClickListener(v->startActivity(new Intent(this,SearchActivity.class)));
        LinearLayout.LayoutParams searchParams=new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48));
        searchParams.setMargins(UiKit.dp(this,6),0,0,0);
        head.addView(globalSearch,searchParams);
        android.widget.FrameLayout alerts=R03OrbitHomeUi.heroAction(this,"reminders","یادآورها");
        alerts.setOnClickListener(v->startActivity(new Intent(this,RemindersActivity.class)));
        LinearLayout.LayoutParams alertParams=new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48));
        alertParams.setMargins(UiKit.dp(this,6),0,0,0);
        head.addView(alerts,alertParams);
        masthead.addView(head,UiKit.matchWrap(this,0,10));
        TextView refDate=R03OrbitHomeUi.heroDetail(this,PersianDateUtil.pretty(System.currentTimeMillis()));
        refDate.setTextSize(12f);
        LinearLayout dateRow=new LinearLayout(this);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        dateRow.addView(refDate,new LinearLayout.LayoutParams(0,-2,1f));
        inboxBadge=R03OrbitHomeUi.heroButton(this,"اعلان‌ها");
        inboxBadge.setTextSize(13f);
        inboxBadge.setMinHeight(UiKit.dp(this,48));
        inboxBadge.setMaxWidth(UiKit.dp(this,144));
        inboxBadge.setOnClickListener(v->startActivity(AlertInbox.intent(this)));
        dateRow.addView(inboxBadge,new LinearLayout.LayoutParams(-2,-2));
        masthead.addView(dateRow,UiKit.matchWrap(this,1,5));
        LinearLayout appearanceRow=new LinearLayout(this);
        appearanceRow.setOrientation(LinearLayout.HORIZONTAL);appearanceRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView todayTitle=R03OrbitHomeUi.heroTitle(this,"نمای امروز",25f);
        appearanceRow.addView(todayTitle,new LinearLayout.LayoutParams(0,-2,1f));
        Button switchTheme=R03OrbitHomeUi.heroButton(this,R03HomeUi.dark(this)?"نمای روشن":"نمای تیره");
        switchTheme.setContentDescription("تغییر ظاهر صفحه اصلی، "+(R03HomeUi.dark(this)?"نمای روشن":"نمای تیره"));
        switchTheme.setOnClickListener(v->{
            int oldY=sc.getScrollY();
            R03HomeUi.setDark(this,!R03HomeUi.dark(this));
            build();
            ScrollView replacement=homeScroll;
            replacement.post(()->replacement.scrollTo(0,oldY));
        });
        appearanceRow.addView(switchTheme);
        masthead.addView(appearanceRow,UiKit.matchWrap(this,4,0));
        Button visualStyle=R03OrbitHomeUi.heroButton(this,"سبک ظاهری: "+R03Appearance.label(this));
        visualStyle.setContentDescription("انتخاب سبک ظاهری، "+R03Appearance.label(this));
        visualStyle.setMinHeight(UiKit.dp(this,48));
        visualStyle.setOnClickListener(v->{
            final int[] pending={R03Appearance.isOrbit(this)?0:1};
            new AlertDialog.Builder(this).setTitle("سبک ظاهری نکسا")
                .setSingleChoiceItems(new String[]{"اوربیت مدرن","سرمه‌ای و طلایی"},pending[0],(dialog,which)->pending[0]=which)
                .setNegativeButton("انصراف",null)
                .setPositiveButton("اعمال",(dialog,which)->{
                    boolean orbit=pending[0]==0;
                    if(orbit==R03Appearance.isOrbit(this))return;
                    int oldY=sc.getScrollY();
                    R03Appearance.choose(this,orbit);
                    build();
                    ScrollView replacement=homeScroll;
                    replacement.post(()->replacement.scrollTo(0,oldY));
                }).show();
        });
        masthead.addView(visualStyle,UiKit.matchWrap(this,8,0));
        root.addView(masthead,UiKit.matchWrap(this,0,7));
        schedule=HomeSchedule.load(this);
        picker=new HomePresets.Picker(this,this::chosenHome);
        root.addView(picker.strip,UiKit.matchWrap(this,0,4));
        scheduleButton=R03HomeUi.button(this,"زمان‌بندی قالب‌ها",false);
        scheduleButton.setTextSize(13);
        scheduleButton.setOnClickListener(v->new HomeScheduleEditor(this).open(()->{
            schedule=HomeSchedule.load(this);
            syncHome(true);
        }));
        root.addView(scheduleButton,UiKit.matchWrap(this,0,8));

        // Put useful controls above decorative content. The reference illustration
        // is a visual language, never a source of invented income or balances.
        // Timer is a single complete interaction, not a giant empty status card.
        LinearLayout focus=R03OrbitHomeUi.panel(this,true);
        LinearLayout focusHeader=new LinearLayout(this);
        focusHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView focusTitle=R03HomeUi.heading(this,"◉  تمرکز و سکوت");
        focusHeader.addView(focusTitle,new LinearLayout.LayoutParams(0,-2,1f));
        heroState=R03HomeUi.badge(this,"آماده",UiKit.TEAL);
        focusHeader.addView(heroState);
        focus.addView(focusHeader,UiKit.matchWrap(this,0,5));
        heroTime=R03HomeUi.heading(this,"برای شروع یک زمان انتخاب کن");
        heroTime.setTextSize(15f);
        heroTime.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);heroTime.setGravity(Gravity.START);
        heroTime.setMaxLines(2);
        focus.addView(heroTime,UiKit.matchWrap(this,3,4));
        heroSub=R03HomeUi.secondary(this,"انتخاب زمان، حالت بی‌صدا را فعال می‌کند");
        heroSub.setTextSize(11.5f);
        focus.addView(heroSub,UiKit.matchWrap(this,0,8));
        focusProgress=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        focusProgress.setMax(1000);
        focusProgress.setVisibility(View.GONE);
        focusProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(R03HomeUi.accent(this)));
        focus.addView(focusProgress,new LinearLayout.LayoutParams(-1,UiKit.dp(this,3)));
        ring=new RingTimerView(this);
        ring.setVisibility(View.GONE);
        LinearLayout quickTimers=new LinearLayout(this);
        float screenWidthDp=getResources().getDisplayMetrics().widthPixels/
                getResources().getDisplayMetrics().density;
        float contentWidthDp=screenWidthDp-64f; // page and focus-card horizontal insets
        float fontScale=getResources().getConfiguration().fontScale;
        boolean verticalPresets=HomeTimerLayoutPolicy.stackPresets(contentWidthDp,fontScale);
        quickTimers.setOrientation(verticalPresets?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        quickTimers.setGravity(Gravity.CENTER_VERTICAL);
        quickTimers.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        addQuick(quickTimers,"۱۵ دقیقه",15);
        addQuick(quickTimers,"۳۰ دقیقه",30);
        addQuick(quickTimers,"۱ ساعت",60);
        focus.addView(quickTimers,UiKit.matchWrap(this,6,0));

        // Stop is only presented for a running timer, and never stops silently.
        stopTimerButton=R03HomeUi.button(this,"■ توقف تایمر فعال",false);
        stopTimerButton.setTextColor(R03HomeUi.negative(this));
        stopTimerButton.setContentDescription("توقف تایمر فعال و بازگرداندن حالت صدای قبلی");
        stopTimerButton.setVisibility(View.GONE);
        stopTimerButton.setOnClickListener(v->confirmStopTimer());
        focus.addView(stopTimerButton,UiKit.matchWrap(this,10,0));
        // The focus timer remains fully operational, but follows the financial
        // dashboard and quick tools instead of hiding them below the fold.

        // Today's overview: one tap to a complete, existing timeline.
        LinearLayout today=R03OrbitHomeUi.agenda(this);
        LinearLayout todayHeader=new LinearLayout(this);
        todayHeader.setGravity(Gravity.CENTER_VERTICAL);
        todayHeader.addView(R03OrbitHomeUi.agendaText(this,"مرکز فرمان امروز",true,20f),new LinearLayout.LayoutParams(0,-2,1));
        todayHeader.addView(R03OrbitHomeUi.agendaText(this,"جزئیات  ‹",false,12f));
        today.addView(todayHeader);
        LinearLayout metrics=new LinearLayout(this);
        metrics.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        metrics.setOrientation(R03HomeUi.compactGridNeedsStack(this)?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        orbitReminderCount=R03OrbitHomeUi.agendaText(this,"—",true,27f);
        orbitTodoCount=R03OrbitHomeUi.agendaText(this,"—",true,27f);
        boolean metricsStack=metrics.getOrientation()==LinearLayout.VERTICAL;
        metrics.addView(R03OrbitHomeUi.metric(this,orbitReminderCount,"یادآور تا ۲۴ ساعت آینده"),metricsStack?UiKit.matchWrap(this):new LinearLayout.LayoutParams(0,-2,1));
        metrics.addView(R03OrbitHomeUi.metric(this,orbitTodoCount,"کارهای انجام‌نشده"),metricsStack?UiKit.matchWrap(this):new LinearLayout.LayoutParams(0,-2,1));
        today.addView(metrics,UiKit.matchWrap(this,9,5));
        todaySummary=R03OrbitHomeUi.agendaText(this,"",false,12.5f);
        todaySummary.setTextSize(12.5f);
        todaySummary.setMaxLines(2);
        today.addView(todaySummary,UiKit.matchWrap(this,4,0));
        nextReminderSummary=R03OrbitHomeUi.agendaText(this,"",false,12f);
        nextReminderSummary.setTextSize(12f);
        nextReminderSummary.setMaxLines(3);
        nextReminderSummary.setVisibility(View.GONE);
        today.addView(nextReminderSummary,UiKit.matchWrap(this,2,0));
        // A tappable, unobtrusive link only when an active occasion exists.
        nextOccasionSummary=R03OrbitHomeUi.agendaText(this,"",false,12.5f);
        nextOccasionSummary.setTextSize(12.5f);
        nextOccasionSummary.setTextColor(R03OrbitHomeUi.heroAccent(this));
        nextOccasionSummary.setMaxLines(3);
        nextOccasionSummary.setMinHeight(UiKit.dp(this,48));
        nextOccasionSummary.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);nextOccasionSummary.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        nextOccasionSummary.setVisibility(View.GONE);
        nextOccasionSummary.setContentDescription("مشاهده نزدیک‌ترین مناسبت سالانه");
        nextOccasionSummary.setFocusable(true);
        UiKit.touchFeedback(this,nextOccasionSummary,UiKit.GOLD,12);
        nextOccasionSummary.setOnClickListener(v->startActivity(new Intent(this,AnnualOccasionsActivity.class)));
        today.addView(nextOccasionSummary,UiKit.matchWrap(this,2,0));
        R03HomeUi.destination(this,today,"خلاصه امروز؛ مشاهده جزئیات",UiKit.BLUE);
        today.setOnClickListener(v->startActivity(new Intent(this,TodayActivity.class)));
        // Keep the occasion shortcut independently reachable by accessibility services.
        nextOccasionSummary.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        // Today's overview appears immediately after the reference financial tiles.

        // Reference dashboard: four live, semantically colored financial tiles.
        // Unlike the visual mock-up, no sample balance is ever displayed.
        TextView personalHeading=R03HomeUi.sectionLabel(this,"درآمد و هزینه شخصی");
        sectionFor(root,"finance").addView(personalHeading,UiKit.matchWrap(this,0,5));
        LinearLayout personalGrid=new LinearLayout(this);personalGrid.setOrientation(LinearLayout.VERTICAL);personalGrid.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout expense=R03OrbitHomeUi.balanceCard(this,"هزینه‌های امروز","bills",R03HomeUi.accent(this),false);
        personalExpenseValue=R03HomeUi.money(this,"در حال خواندن",R03OrbitHomeUi.titleColor(this));
        expense.addView(personalExpenseValue,UiKit.matchWrap(this,6,0));
        R03HomeUi.destination(this,expense,"هزینه‌های امروز؛ دفتر درآمد و هزینه",R03HomeUi.accent(this));
        expense.setOnClickListener(v->startActivity(new Intent(this,PersonalFinanceActivity.class)));
        LinearLayout budget=R03OrbitHomeUi.balanceCard(this,"مانده بودجهٔ ماه","assets",R03HomeUi.positive(this),true);
        personalBudgetValue=R03HomeUi.money(this,"در حال خواندن",R03OrbitHomeUi.WHITE);
        personalBudgetValue.setAutoSizeTextTypeUniformWithConfiguration(13,25,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        budget.addView(personalBudgetValue,UiKit.matchWrap(this,8,0));
        orbitBudgetProgress=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        orbitBudgetProgress.setMax(1000);orbitBudgetProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(R03OrbitHomeUi.heroAccent(this)));
        orbitBudgetProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF5965A3));
        orbitBudgetProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams=new LinearLayout.LayoutParams(-1,UiKit.dp(this,6));
        progressParams.topMargin=UiKit.dp(this,9);budget.addView(orbitBudgetProgress,progressParams);
        orbitBudgetPercent=R03OrbitHomeUi.agendaText(this,"",false,11);
        orbitBudgetPercent.setVisibility(View.GONE);budget.addView(orbitBudgetPercent,UiKit.matchWrap(this,4,0));
        R03HomeUi.destination(this,budget,"مانده بودجه ماه؛ دفتر درآمد و هزینه",R03HomeUi.accent(this));
        budget.setOnClickListener(v->startActivity(new Intent(this,PersonalFinanceActivity.class)));
        R03OrbitHomeUi.personalPair(this,personalGrid,budget,expense);
        sectionFor(root,"finance").addView(personalGrid,UiKit.matchWrap(this,0,7));
        TextView financeHeading=R03HomeUi.sectionLabel(this,"حسابداری بدهی و طلب");
        sectionFor(root,"finance").addView(financeHeading,UiKit.matchWrap(this,0,5));
        LinearLayout financeGrid=new LinearLayout(this);
        financeGrid.setOrientation(LinearLayout.VERTICAL);
        financeGrid.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout receiptCard=R03OrbitHomeUi.balanceCard(this,"دریافت","ledger",R03HomeUi.positive(this),false);
        financeReceiptValue=R03HomeUi.money(this,"۰",R03HomeUi.positive(this));
        receiptCard.addView(R03HomeUi.compactAmount(this,financeReceiptValue),UiKit.matchWrap(this,3,0));
        R03HomeUi.destination(this,receiptCard,"کل دریافت‌ها؛ مشاهده حسابداری",UiKit.GREEN);
        receiptCard.setOnClickListener(v->startActivity(new Intent(this,LedgerActivity.class)));
        LinearLayout paymentCard=R03OrbitHomeUi.balanceCard(this,"پرداخت","bills",R03HomeUi.accent(this),false);
        financePaymentValue=R03HomeUi.money(this,"۰",R03HomeUi.accent(this));
        paymentCard.addView(R03HomeUi.compactAmount(this,financePaymentValue),UiKit.matchWrap(this,3,0));
        R03HomeUi.destination(this,paymentCard,"کل پرداخت‌ها؛ مشاهده حسابداری",UiKit.PURPLE);
        paymentCard.setOnClickListener(v->startActivity(new Intent(this,LedgerActivity.class)));
        LinearLayout creditCard=R03OrbitHomeUi.balanceCard(this,"طلب من","stocks",R03HomeUi.positive(this),false);
        financeCreditValue=R03HomeUi.money(this,"۰",R03HomeUi.positive(this));
        creditCard.addView(R03HomeUi.compactAmount(this,financeCreditValue),UiKit.matchWrap(this,3,0));
        R03HomeUi.destination(this,creditCard,"طلب من؛ مشاهده جزئیات",UiKit.GOLD);
        creditCard.setOnClickListener(v->startActivity(new Intent(this,LedgerActivity.class)));
        LinearLayout debtCard=R03OrbitHomeUi.balanceCard(this,"بدهی من","docs",R03HomeUi.negative(this),false);
        financeDebtValue=R03HomeUi.money(this,"۰",R03HomeUi.negative(this));
        debtCard.addView(R03HomeUi.compactAmount(this,financeDebtValue),UiKit.matchWrap(this,3,0));
        R03HomeUi.destination(this,debtCard,"بدهی من؛ مشاهده جزئیات",UiKit.RED);
        debtCard.setOnClickListener(v->startActivity(new Intent(this,LedgerActivity.class)));
        addFinancialPair(financeGrid,receiptCard,paymentCard);
        addFinancialPair(financeGrid,creditCard,debtCard);
        sectionFor(root,"finance").addView(financeGrid,UiKit.matchWrap(this,0,5));
        Button quickAdd=R03OrbitHomeUi.quickAction(this);
        quickAdd.setOnClickListener(v->startActivity(new Intent(this,QuickAddActivity.class)));
        
        sectionFor(root,"day").addView(today,UiKit.matchWrap(this,0,6));

        // An empty alert block should never waste space on the main screen.
        attentionCard=R03OrbitHomeUi.panel(this,false);
        attentionCard.addView(R03HomeUi.heading(this,"نیازمند توجه"));
        attentionSummary=R03HomeUi.secondary(this,"");
        attentionSummary.setTextSize(12f);
        attentionSummary.setMaxLines(3);
        attentionCard.addView(attentionSummary,UiKit.matchWrap(this,3,0));
        R03HomeUi.destination(this,attentionCard,"موارد نیازمند توجه؛ مشاهده در صفحه امروز",UiKit.RED);
        attentionCard.setOnClickListener(v->startActivity(new Intent(this,TodayActivity.class)));
        sectionFor(root,"attention").addView(attentionCard,UiKit.matchWrap(this,0,7));

        // Four short, reference-style accessible destinations on the first page.
        LinearLayout shortcutsHeading=R03HomeUi.headerRow(this,"دسترسی سریع","همه بخش‌ها  ‹");
        shortcutsHeading.setContentDescription("نمایش تمام بخش‌ها و ابزارهای نکسا");
        shortcutsHeading.setClickable(true);shortcutsHeading.setFocusable(true);
        shortcutsHeading.setOnClickListener(v->showAllFeatures());
        sectionFor(root,"links").addView(shortcutsHeading,UiKit.matchWrap(this,1,5));
        shortcutRows=new LinearLayout(this);
        shortcutRows.setOrientation(LinearLayout.VERTICAL);
        sectionFor(root,HomeLayout.QUICK).addView(shortcutRows,UiKit.matchWrap(this));
        // All modules remain accessible from the header, shortcuts and bottom navigation.
        // Keep silence/timer functionality as a complete working panel below the
        // overview so it never gets dropped while matching the visual reference.
        sectionFor(root,"timer").addView(focus,UiKit.matchWrap(this,0,6));

        syncHome(true);
        Button editHome=R03HomeUi.button(this,"ویرایش چیدمان من",false);
        editHome.setOnClickListener(v->new HomeLayout.Editor(this).open(value->{
            chosenHome(value);
            sc.post(()->sc.scrollTo(0,0));
        }));
        root.addView(editHome,UiKit.matchWrap(this,6,10));

        LinearLayout bottom=R03OrbitHomeUi.bottomNav(this);
        LinearLayout.LayoutParams bp=UiKit.matchWrap(this);
        bp.setMargins(UiKit.dp(this,16),0,UiKit.dp(this,16),UiKit.dp(this,9));
        attachHomeContent(screen,sc,bottom,bp);
        LinearLayout.LayoutParams quickParams=UiKit.matchWrap(this,0,6);
        quickParams.setMargins(UiKit.dp(this,16),0,UiKit.dp(this,16),UiKit.dp(this,6));
        screen.addView(quickAdd,1,quickParams);
        setContentView(screen);
        refresh();
    }

    // Package-private for an Android instrumentation regression test.  The
    // content MUST be added before navigation, otherwise the app opens empty.
    static void attachHomeContent(LinearLayout screen, ScrollView sc, View bottom,
                                  LinearLayout.LayoutParams bottomParams){
        if(screen==null || sc==null || bottom==null || bottomParams==null)
            throw new IllegalArgumentException("Home layout is incomplete");
        if(screen.getOrientation()!=LinearLayout.VERTICAL)
            throw new IllegalArgumentException("Home needs vertical layout");
        if(sc.getChildCount()==0)
            throw new IllegalArgumentException("Home dashboard has no content");
        screen.addView(sc,new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,0,1f));
        screen.addView(bottom,bottomParams);
    }

    /** Full-screen directory replaces the cramped nested popup; all 22 entries remain reachable. */
    private void showAllFeatures(){
        startActivity(new Intent(this,ModulesActivity.class));
    }

    private static final class Feature{
        String icon,title,sub;
        Class<?> cls;
        int v;
        Feature(String i,String t,String s,Class<?>c,int x){
            icon=i;title=t;sub=s;cls=c;v=x;
        }
    }

    private LinearLayout homeSections,shortcutRows;
    private ScrollView homeScroll;
    private HomeLayout homeLayout;
    private HomePresets.Picker picker;
    private HomePresets.Mode shownMode;
    private HomeSchedule schedule;
    private Button scheduleButton;
    private long checkedMinute=Long.MIN_VALUE;
    private void chosenHome(HomeLayout value){
        schedule.override(this,java.time.LocalDateTime.now());
        syncHome(true);
    }
    private void syncHome(boolean force){
        if(schedule==null||homeSections==null)return;
        long minute=System.currentTimeMillis()/60000L;
        if(!force&&minute==checkedMinute)return;
        checkedMinute=minute;
        java.time.LocalDateTime now=java.time.LocalDateTime.now();
        HomePresets.Mode mode=schedule.effective(HomePresets.active(this),now);
        if(force||shownMode!=mode){
            shownMode=mode;
            picker.mark(mode);
            applyHome(mode.resolve(this));
        }
        HomeSchedule.Rule r=schedule.current(now);
        String status=!schedule.enabled()?"خاموش":r==null?"روشن، بیرون از بازه":
            (schedule.overridden(now)?"دستی":"خودکار")+" تا "+HomeScheduleEditor.clock(r.end);
        String label="زمان‌بندی قالب‌ها • "+status;
        scheduleButton.setText(label);
    }
    private final java.util.Map<String,LinearLayout> sectionViews=new java.util.HashMap<>();
    private LinearLayout sectionFor(LinearLayout root,String key){
        if(homeSections==null){
            homeSections=new LinearLayout(this);
            homeSections.setOrientation(LinearLayout.VERTICAL);
            root.addView(homeSections,UiKit.matchWrap(this));
        }
        LinearLayout section=sectionViews.get(key);
        if(section==null){
            section=new LinearLayout(this);
            section.setOrientation(LinearLayout.VERTICAL);
            sectionViews.put(key,section);
        }
        return section;
    }
    private void applyHome(HomeLayout value){
        homeLayout=value;
        homeSections.removeAllViews();
        boolean running=AppPrefs.getEndAt(this)>System.currentTimeMillis();
        for(String key:value.cards.ids){
            LinearLayout section=sectionViews.get(key);
            section.setVisibility(value.showCard(key,running)?View.VISIBLE:View.GONE);
            homeSections.addView(section,UiKit.matchWrap(this));
        }
        shortcutRows.removeAllViews();
        int columns=R03HomeUi.compactGridNeedsStack(this)?2:4;
        LinearLayout row=null;
        for(String key:value.links.ids){
            if(!value.links.shown(key))continue;
            if(row==null||row.getChildCount()==columns){
                row=new LinearLayout(this);
                row.setGravity(Gravity.CENTER);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                shortcutRows.addView(row,UiKit.matchWrap(this,0,6));
            }
            int i=java.util.Arrays.asList(HomeLayout.ICONS).indexOf(key);
            addMini(row,key,HomeLayout.TITLES[i],HomeLayout.TARGETS[i]);
        }
    }

    private void addMini(LinearLayout row,String kind,String title,Class<?> target){
        LinearLayout tile=R03OrbitHomeUi.miniShortcut(this,kind,title);
        tile.setOnClickListener(v->startActivity(new Intent(this,target)));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1f);
        params.setMargins(UiKit.dp(this,3),0,UiKit.dp(this,3),0);
        row.addView(tile,params);
    }

    /** Two balanced reference cards unless font scaling requires a single column. */
    private void addFinancialPair(LinearLayout root,View first,View second){
        boolean stacked=R03HomeUi.compactGridNeedsStack(this);
        LinearLayout row=new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setOrientation(stacked?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        if(stacked){
            row.addView(first,UiKit.matchWrap(this,0,6));
            row.addView(second,UiKit.matchWrap(this));
        }else{
            LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-2,1f);
            a.setMargins(0,0,UiKit.dp(this,4),0);
            row.addView(first,a);
            LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,-2,1f);
            b.setMargins(UiKit.dp(this,4),0,0,0);
            row.addView(second,b);
        }
        root.addView(row,UiKit.matchWrap(this,0,7));
    }

    private void addFeatureRow(LinearLayout root,Feature a,Feature b){
        if(a==null&&b==null)return;
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(R03HomeUi.compactGridNeedsStack(this)?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if(R03HomeUi.compactGridNeedsStack(this)){
            if(a!=null)row.addView(tile(a),UiKit.matchWrap(this,0,8));
            if(b!=null)row.addView(tile(b),UiKit.matchWrap(this));
        }else{
            if(a!=null){
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);
                p.setMargins(0,0,UiKit.dp(this,5),0);
                row.addView(tile(a),p);
            }
            if(b!=null){
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);
                p.setMargins(UiKit.dp(this,5),0,0,0);
                row.addView(tile(b),p);
            }
        }
        root.addView(row,UiKit.matchWrap(this,0,9));
    }

    private View tile(Feature f){
        LinearLayout tile=R03HomeUi.shortcut(this,f.icon,f.title,f.sub);
        // Make dashboard shortcuts accessible with TalkBack and keyboard navigation.
        tile.setContentDescription("باز کردن "+f.title+"، "+f.sub);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setMinimumHeight(UiKit.dp(this,116));
        tile.setOnClickListener(v->startActivity(new Intent(this,f.cls)));
        return tile;
    }

    private void addQuick(LinearLayout row,String text,int min){
        TextView chip=R03HomeUi.button(this,text,false);
        chip.setMinHeight(UiKit.dp(this,46));
        chip.setTextSize(13.5f);
        chip.setContentDescription("شروع تایمر "+text);
        chip.setMinimumHeight(UiKit.dp(this,48));
        chip.setClickable(true);
        chip.setFocusable(true);
        UiKit.touchFeedback(this,chip,UiKit.TEAL,18);
        LinearLayout.LayoutParams p;
        if(row.getOrientation()==LinearLayout.VERTICAL){
            p=new LinearLayout.LayoutParams(-1,UiKit.dp(this,48));
            p.setMargins(0,row.getChildCount()==0?0:UiKit.dp(this,6),0,0);
        }else{
            p=new LinearLayout.LayoutParams(0,UiKit.dp(this,48),1f);
            p.setMargins(UiKit.dp(this,4),0,UiKit.dp(this,4),0);
        }
        row.addView(chip,p);

        chip.setOnClickListener(v->{
            if(!AppPrefs.isSetupCompleted(this)){
                Intent i=new Intent(this,SettingsActivity.class);
                i.putExtra(SettingsActivity.EXTRA_START_SETUP,true);
                startActivity(i);
                return;
            }

            Intent i=new Intent(this,SilentTimerService.class);
            i.setAction(SilentTimerService.ACTION_START);
            i.putExtra(SilentTimerService.EXTRA_MINUTES,min);
            i.putExtra(SilentTimerService.EXTRA_TARGET_MODE,AudioManager.RINGER_MODE_SILENT);

            try{
                startForegroundService(i);
                // Starting a service is asynchronous: never claim it is active until refresh confirms it.
                Toast.makeText(this,"درخواست شروع تایمر ارسال شد.",Toast.LENGTH_SHORT).show();
            }catch(Exception startError){
                Toast.makeText(this,"شروع تایمر انجام نشد؛ دسترسی‌های برنامه را بررسی کن.",Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmStopTimer(){
        if(AppPrefs.getEndAt(this)<=System.currentTimeMillis())return;
        new AlertDialog.Builder(this)
                .setTitle("توقف تایمر؟")
                .setMessage("تایمر فعال متوقف می‌شود و Nexa برای بازگرداندن حالت صدای قبلی تلاش می‌کند.")
                .setNegativeButton("انصراف",null)
                .setPositiveButton("توقف تایمر",(dialog,which)->{
                    if(AppPrefs.getEndAt(this)<=System.currentTimeMillis())return;
                    Intent stop=new Intent(this,SilentTimerService.class);
                    stop.setAction(SilentTimerService.ACTION_STOP);
                    stop.putExtra(SilentTimerService.EXTRA_RESTORE_PREVIOUS,true);
                    try{
                        // Foreground Activity: dispatch to the existing service, which
                        // remains solely responsible for restoring the audio state.
                        startService(stop);
                        Toast.makeText(this,"درخواست توقف تایمر ارسال شد.",Toast.LENGTH_SHORT).show();
                        handler.postDelayed(this::refresh,650);
                    }catch(RuntimeException e){
                        Toast.makeText(this,"توقف تایمر انجام نشد؛ دوباره تلاش کن.",Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void refresh(){
        if(heroTime==null)return;
        syncHome(false);

        long now=System.currentTimeMillis();
        long end=AppPrefs.getEndAt(this);
        long start=AppPrefs.getStartAt(this);

        if(homeLayout!=null)sectionViews.get(HomeLayout.TIMER).setVisibility(
            homeLayout.showCard(HomeLayout.TIMER,end>now)?View.VISIBLE:View.GONE);
        if(stopTimerButton!=null)
            stopTimerButton.setVisibility(end>now?View.VISIBLE:View.GONE);
        if(end>now){
            long rem=end-now,sec=rem/1000,h=sec/3600,m=(sec%3600)/60,s=sec%60;
            if(!"● فعال".contentEquals(heroState.getText()))heroState.setText("● فعال");
            heroTime.setTextDirection(View.TEXT_DIRECTION_LTR);
            heroTime.setTypeface(android.graphics.Typeface.MONOSPACE,android.graphics.Typeface.BOLD);
            heroTime.setTextSize(27f);
            heroTime.setText(h>0
                    ?String.format(Locale.US,"%02d:%02d:%02d",h,m,s)
                    :String.format(Locale.US,"%02d:%02d",m,s));
            heroSub.setText(
                    (AppPrefs.getTargetRingerMode(this)==AudioManager.RINGER_MODE_VIBRATE?"لرزش":"بی‌صدا")+
                            " • پایان "+
                            new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(end))
            );
            float prog=0;
            if(start>0&&end>start)prog=1f-(float)rem/(float)(end-start);
            ring.setProgress(prog);
            if(focusProgress!=null){focusProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(R03HomeUi.accent(this)));focusProgress.setVisibility(View.VISIBLE);focusProgress.setProgress(Math.round(Math.max(0,Math.min(1,prog))*1000));}
        }else{
            if(!"آماده".contentEquals(heroState.getText()))heroState.setText("آماده");
            if(!"برای شروع یک زمان انتخاب کن".contentEquals(heroTime.getText()))
                heroTime.setText("برای شروع یک زمان انتخاب کن");
            heroTime.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
            heroTime.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
            heroTime.setTextSize(15f);
            if(!"انتخاب زمان، حالت بی‌صدا را فعال می‌کند".contentEquals(heroSub.getText()))
                heroSub.setText("انتخاب زمان، حالت بی‌صدا را فعال می‌کند");
            if(focusProgress!=null)focusProgress.setVisibility(View.GONE);
            ring.setProgress(0);
        }

        // Timer changes every second, but the dashboard's stored collections do not.
        // Re-read them on foreground entry and at a modest interval to avoid jank.
        if(!HomeRefreshGate.due(now,lastOverviewRefresh,HomeRefreshGate.OVERVIEW_MS))return;
        lastOverviewRefresh=now;
        int upcoming=0;
        NexaStore.Reminder closest=null;
        long closestDue=Long.MAX_VALUE;
        List<NexaStore.Reminder> storedReminders=NexaStore.reminders(this);
        for(NexaStore.Reminder r:storedReminders){
            if(!r.active || r.done || r.whenMillis<=0)continue;
            // Recurring reminders with a historical original date can have
            // future occurrences even before their original record is advanced.
            long due=r.whenMillis;
            if(due<=now && ReminderRecurrence.isRecurring(r.recurrence))
                due=ReminderRecurrence.after(r.whenMillis,r.recurrence,now);
            if(due>now){
                if(due<=now+24L*60L*60L*1000L)upcoming++;
                if(due<closestDue){closest=r;closestDue=due;}
            }
        }
        // Preview is calculated from original annual dates; the preview never
        // re-schedules alarms and never edits any stored records.
        if(nextOccasionSummary!=null){
            HomeOccasionPolicy.Match next=HomeOccasionPolicy.closest(OccasionStore.all(this),now);
            if(next==null){
                nextOccasionSummary.setVisibility(View.GONE);
            }else{
                nextOccasionSummary.setText(getString(R.string.nx_next_event,next.occasion.icon(),next.occasion.title,PersianDateUtil.pretty(next.due)));
                nextOccasionSummary.setVisibility(View.VISIBLE);
            }
        }
        if(nextReminderSummary!=null){
            if(closest==null){
                nextReminderSummary.setVisibility(View.GONE);
            }else{
                nextReminderSummary.setText(getString(R.string.nx_next_reminder,closest.title,PersianDateUtil.pretty(closestDue)));
                nextReminderSummary.setVisibility(View.VISIBLE);
            }
        }

        int meds=0;
        for(NexaStore.Medicine m:NexaStore.medicines(this))if(m.active)meds++;

        int tasks=0;
        for(NexaStore.TodoItem t:NexaStore.todos(this))if(!t.done)tasks++;

        int bills=0;
        for(NexaStore.BillItem b:NexaStore.bills(this))if(!b.paid)bills++;

        if(orbitReminderCount!=null)orbitReminderCount.setText(translateDigits(upcoming));
        if(orbitTodoCount!=null)orbitTodoCount.setText(translateDigits(tasks));
        todaySummary.setText(getString(R.string.nx_summary,translateDigits(upcoming),translateDigits(meds),translateDigits(tasks),translateDigits(bills)));
        if(financeDebtValue!=null && financeCreditValue!=null
                && HomeRefreshGate.due(now,lastFinanceRefresh,HomeRefreshGate.FINANCE_MS)){
            lastFinanceRefresh=now;
            long owed=0,receivable=0;
            for(NexaStore.LedgerParty p:NexaStore.ledgerParties(this)){
                long balance=NexaStore.ledgerBalance(this,p.id);
                if(balance<0)owed+=balance==Long.MIN_VALUE?Long.MAX_VALUE:-balance;
                else if(balance>0)receivable+=balance;
            }
            financeDebtValue.setText(PersianFinancialDisplay.amount(owed));
            financeCreditValue.setText(PersianFinancialDisplay.amount(receivable));
            long receipts=0,payments=0;
            for(NexaStore.LedgerEntry entry:NexaStore.ledgerEntries(this)){
                if("RECEIPT".equals(entry.kind))receipts+=Math.max(0,entry.amount);
                if("PAYMENT".equals(entry.kind))payments+=Math.max(0,entry.amount);
            }
            financeReceiptValue.setText(PersianFinancialDisplay.amount(receipts));
            financePaymentValue.setText(PersianFinancialDisplay.amount(payments));
            // New journal is deliberately separate from legacy debt/credit and assets.
            if(personalExpenseValue!=null&&personalBudgetValue!=null){
                try{
                    PersonalFinance.Book personal=PersonalFinanceStore.load(this);
                    java.util.Calendar day=java.util.Calendar.getInstance();day.setTimeInMillis(now);
                    day.set(java.util.Calendar.HOUR_OF_DAY,0);day.set(java.util.Calendar.MINUTE,0);day.set(java.util.Calendar.SECOND,0);day.set(java.util.Calendar.MILLISECOND,0);
                    long startDay=day.getTimeInMillis();day.add(java.util.Calendar.DAY_OF_MONTH,1);long endDay=day.getTimeInMillis();
                    long expenseToday=0L;
                    for(PersonalFinance.Entry entry:personal.entries)if(PersonalFinance.EXPENSE.equals(entry.kind)&&entry.when>=startDay&&entry.when<endDay)expenseToday=Math.addExact(expenseToday,entry.rial);
                    String month=PersonalFinance.month(now);long monthlyBudget=personal.budget(month);
                    personalExpenseValue.setText(R03HomeUi.faDigits(PersonalFinance.toman(expenseToday)));
                    if(monthlyBudget<=0){personalBudgetValue.setText("تعیین نشده");personalBudgetValue.setTextColor(R03OrbitHomeUi.PALE);updateOrbitBudget(0,0);}
                    else{long monthlyExpense=personal.totals(month,null,null).expense;long remaining=Math.subtractExact(monthlyBudget,monthlyExpense);personalBudgetValue.setText(R03HomeUi.faDigits(PersonalFinance.toman(remaining)));personalBudgetValue.setTextColor(remaining<0?R03OrbitHomeUi.budgetNegative():R03OrbitHomeUi.WHITE);updateOrbitBudget(monthlyBudget,monthlyExpense);}
                }catch(Exception e){personalExpenseValue.setText("در دسترس نیست");personalBudgetValue.setText("در دسترس نیست");personalBudgetValue.setTextColor(R03OrbitHomeUi.PALE);updateOrbitBudget(0,0);}
            }
        }

        if(attentionSummary!=null){
            int overdueReminders=0, overdueBills=0, expiringDocs=0, dueHome=0, dueTodos=0;
            long next30=now+30L*24L*60L*60L*1000L;
            for(NexaStore.Reminder r:storedReminders)
                if(r.active&&!r.done&&AgendaDuePolicy.overdueForAttention(
                        r.whenMillis,r.recurrence,now))overdueReminders++;
            for(NexaStore.BillItem b:NexaStore.bills(this))
                if(!b.paid&&b.dueDate>0&&b.dueDate<now)overdueBills++;
            for(NexaStore.DocumentItem d:NexaStore.documents(this))
                if(d.expiryDate>0&&d.expiryDate<=next30)expiringDocs++;
            for(NexaStore.HomeItem h:NexaStore.homeItems(this))
                if(h.nextDueDate>0&&h.nextDueDate<=next30)dueHome++;
            for(NexaStore.TodoItem t:NexaStore.todos(this))
                if(!t.done&&t.dueMillis>0&&t.dueMillis<now)dueTodos++;
            int total=overdueReminders+overdueBills+expiringDocs+dueHome+dueTodos;
            // No empty warning card on a healthy dashboard; save vertical space.
            if(attentionCard!=null)attentionCard.setVisibility(total==0?View.GONE:View.VISIBLE);
            if(total==0) attentionSummary.setText("✓ مورد فوری یا نزدیک به سررسید وجود ندارد.");
            else attentionSummary.setText(DashboardAttentionSummary.compact(
                    overdueReminders,overdueBills,expiringDocs,dueHome,dueTodos));
        }
    }

    private void updateOrbitBudget(long cap,long expense){
        if(orbitBudgetProgress==null||orbitBudgetPercent==null)return;
        String percent=R03OrbitHomeUi.budgetPercent(cap,expense);
        boolean visible=!percent.isEmpty();
        orbitBudgetProgress.setVisibility(visible?View.VISIBLE:View.GONE);
        orbitBudgetPercent.setVisibility(visible?View.VISIBLE:View.GONE);
        orbitBudgetProgress.setProgress(R03OrbitHomeUi.budgetProgress(cap,expense));
        orbitBudgetPercent.setText(percent);
    }

    private static String translateDigits(int value){
        return String.valueOf(value).replace('0','۰').replace('1','۱').replace('2','۲')
                .replace('3','۳').replace('4','۴').replace('5','۵').replace('6','۶')
                .replace('7','۷').replace('8','۸').replace('9','۹');
    }

    private void ensureMonitor(){
        if(!AppPrefs.isMonitoringEnabled(this))return;

        Intent i=new Intent(this,SilentTimerService.class);
        i.setAction(SilentTimerService.ACTION_MONITOR);

        try{
            startForegroundService(i);
        }catch(Exception ignored){}

        ReminderScheduler.rescheduleAll(this);
        EmergencyCardManager.refresh(this);
    }
}
