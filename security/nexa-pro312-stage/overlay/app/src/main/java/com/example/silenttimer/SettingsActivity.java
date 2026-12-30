package com.example.silenttimer;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.HorizontalScrollView;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;

public class SettingsActivity extends Activity {
    static String volumeLabel(android.content.Context c,int level,int minimum){
        String value=PersianFinancialDisplay.digits(String.valueOf(level));
        if(minimum<=0)return c.getString(R.string.nx_audio_level,value);
        return c.getString(R.string.nx_audio_floor,value,
            PersianFinancialDisplay.digits(String.valueOf(minimum)));
    }
    public static final String EXTRA_START_SETUP="start_setup";
    private static final int REQ_RUNTIME=7101,REQ_CALL_SCREENING=7102,REQ_EXPORT=7103,REQ_IMPORT=7104,REQ_UNLOCK=7190,REQ_SMS_CONTACT=7191,REQ_VAULT_EXPORT=7192,REQ_VAULT_IMPORT=7193,REQ_SOUND_DOCUMENT=7194,REQ_SOUND_SYSTEM=7195;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean setupInProgress=false,autoFirstRunSetup=false;private int waitingSpecialStep=0;
    private TextView biometricSetupStatus;
    private TextView overlayStatus,dndStatus,phoneStatus,screeningStatus,exactAlarmStatus,fullScreenStatus,batteryStatus,smsSavedStatus;private Button setupButton,saveSms;private EditText smsNumber,smsCode;private Switch smsSwitch,smsAnyone;
    private int pendingSoundProfile=NexaAudioController.SOUND_ALARM;
    private final java.util.Map<Integer,Button> soundButtons=new java.util.HashMap<>();
    private android.media.MediaPlayer activeSoundPreview;
    private final Runnable stopSoundPreview=()->stopPreview();
    private void stopPreview(){
        handler.removeCallbacks(stopSoundPreview);
        if(activeSoundPreview!=null){
            try{activeSoundPreview.stop();}catch(Exception ignored){}
            try{activeSoundPreview.release();}catch(Exception ignored){}
            activeSoundPreview=null;
        }
    }
    private void refreshSoundButton(int profile){
        Button b=soundButtons.get(profile);
        if(b!=null)b.setText("🎵 "+soundProfileLabel(profile)+"\n↳ "+AlarmSoundSelection.displayName(this,profile));
    }
    private void previewSound(int profile){
        if(!AlarmSoundSelection.canPreview(NexaAudioController.getActivePriority())){
            Toast.makeText(this,"برای پیش‌شنیدن ابتدا هشدار فعال را متوقف کنید",Toast.LENGTH_SHORT).show();
            return;
        }
        stopPreview();
        try{
            Uri uri=AlarmSoundSelection.readableOrFallback(this,profile);
            if(uri==null)throw new IllegalStateException("No preview sound");
            android.media.MediaPlayer preview=new android.media.MediaPlayer();
            try{
                preview.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(profile==NexaAudioController.SOUND_SILENT_EXIT?
                        android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT:
                        android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
                preview.setDataSource(this,uri);
                preview.setLooping(false);
                float gain=AlarmSoundSelection.volumeGain(this,profile);
                preview.setVolume(gain,gain);
                preview.prepare();
                activeSoundPreview=preview;
                preview.setOnCompletionListener(mp->{
                    if(activeSoundPreview==mp)stopPreview();
                });
                preview.start();
                handler.postDelayed(stopSoundPreview,5000L);
            }catch(Exception e){
                if(activeSoundPreview==preview)activeSoundPreview=null;
                try{preview.release();}catch(Exception ignored){}
                throw e;
            }
        }catch(Exception e){
            stopPreview();
            Toast.makeText(this,"پیش‌شنیدن این صدا ممکن نیست",Toast.LENGTH_LONG).show();
        }
    }
    private String soundProfileLabel(int p){
        if(p==NexaAudioController.SOUND_ALARM)return "دارو و هشدار عمومی";
        if(p==NexaAudioController.SOUND_REMINDER)return "یادآورها و قرارها";
        if(p==NexaAudioController.SOUND_BATTERY)return "باتری و شارژ";
        if(p==NexaAudioController.SOUND_THEFT)return "امنیت و ضدسرقت";
        return "پایان حالت سکوت";
    }
    @Override protected void onStop(){transferEpoch++;if(transferDialog!=null){transferDialog.dismiss();transferDialog=null;}stopPreview();super.onStop();}
    private boolean verifiedSettings=false,awaitingSettingsUnlock=false;
    boolean waitingForSecurityUnlock(){return awaitingSettingsUnlock;}
    @Override protected void onCreate(Bundle b){super.onCreate(b);UiKit.applyWindow(this);NexaQaCapturePolicy.protect(getWindow());
        boolean firstSetup=getIntent().getBooleanExtra(EXTRA_START_SETUP,false)&&!AppPrefs.isSetupCompleted(this);
        if(!NexaStore.pinConfigured(this)||SecurityGate.isUnlocked()){verifiedSettings=true;openSettings();}
        else if(!awaitingSettingsUnlock){awaitingSettingsUnlock=true;startActivityForResult(new Intent(this,UnlockActivity.class),REQ_UNLOCK);}
    }
    private void openSettings(){buildUi();
        if(getIntent().getBooleanExtra(AlertInbox.OPEN,false)){
            getIntent().removeExtra(AlertInbox.OPEN);
            openNamedSettings(AlertInbox.TITLE);
        }
        if(getIntent().getBooleanExtra(BackupSchedule.OPEN,false)){
            getIntent().removeExtra(BackupSchedule.OPEN);
            openNamedSettings("مرکز پشتیبان");
        }
        if(getIntent().getBooleanExtra(EXTRA_START_SETUP,false)){
        autoFirstRunSetup=!AppPrefs.isSetupCompleted(this);
        R03PlannerUi.plannerDialog(SettingsActivity.this)
            .setTitle("دسترسی‌های Nexa")
            .setMessage("برای اینکه تماس‌های مجاز، هشدارها، پیام اضطراری و زمان‌بندی‌ها درست کار کنند، Nexa فقط دسترسی‌های لازم را مرحله‌به‌مرحله درخواست می‌کند. اگر دسترسی‌ای را نخواهی، همان قابلیت محدود می‌شود و بعداً از تنظیمات می‌توانی فعالش کنی. اثر انگشت هم یک گزینهٔ اختیاری در پایان راه‌اندازی است.")
            .setPositiveButton("ادامه و بررسی دسترسی‌ها",(d,w)->{setupInProgress=true;handler.postDelayed(this::continueSetup,250);})
            .setNegativeButton("فعلاً نه",null).show();
    }}
    @Override protected void onResume(){super.onResume();if(awaitingSettingsUnlock)return;if(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()){pendingVaultPassword="";getWindow().getDecorView().setVisibility(View.INVISIBLE);if(!NexaApplication.resumeExpiredPage(this))finish();return;}if(appearanceDirectorySignature>=0&&appearanceDirectorySignature!=R03Appearance.signature(this)){appearanceDirectorySignature=R03Appearance.signature(this);Toast.makeText(this,"ظاهر جدید اعمال شد؛ برای تازه شدن رنگ این فهرست، تنظیمات را دوباره باز کنید.",Toast.LENGTH_LONG).show();}refreshStatuses();if(setupInProgress&&waitingSpecialStep!=0){int step=waitingSpecialStep;waitingSpecialStep=0;if(!stepGranted(step)){setupInProgress=false;Toast.makeText(this,"این دسترسی تأیید نشد. از همین صفحه دوباره راه‌اندازی کامل را بزن.",Toast.LENGTH_LONG).show();return;}handler.postDelayed(this::continueSetup,300);}}
    private final java.util.ArrayList<LinearLayout> expandedSettings = new java.util.ArrayList<>();
    private final java.util.ArrayList<LinearLayout> settingsRows = new java.util.ArrayList<>();
    private final java.util.ArrayList<TextView> settingsArrows = new java.util.ArrayList<>();
    private final java.util.ArrayList<String> settingsTitles = new java.util.ArrayList<>();
    private ScrollView settingsScroll;
    private TextView settingsSearchSummary, settingsNoResults;
    private int appearanceIndex=-1, appearanceDirectorySignature=-1;
    private EditText settingsSearch;

    private HealthDashboard dashboard;
    private AlertInbox inbox;
    private String sectionHint(String title){
        if(title.contains("ظاهر و چیدمان"))return "سبک، روشن و تیره، قالب و زمان‌بندی صفحه اصلی";
        if(title.contains(AlertInbox.TITLE))return "اعلان‌های فعال، جدید و پیگیری";
        if(title.contains(HealthDashboard.TITLE))return "امنیت، پشتیبان و مجوزهای گوشی";
        if(title.contains("مرکز پشتیبان"))return "سلامت فایل عمومی، تصاویر و صندوق امن";
        if(title.contains("حساب کاربری"))return "مشخصات و نشانی ایمیل";
        if(title.contains("پنل ارسال"))return "اتصال ایمیل و کد بازیابی";
        if(title.contains("صندوق امن"))return "رمزگذاری و پشتیبان امن";
        if(title.contains("راه‌اندازی"))return "مجوزهای لازم و راه‌اندازی";
        if(title.contains("وضعیت دسترسی"))return "بررسی مجوزهای گوشی";
        if(title.contains("کد اضطراری"))return "شماره و رمز پیامکی";
        if(title.contains("پشتیبان‌گیری"))return "PIN، اثر انگشت و بکاپ";
        if(title.contains("انتخاب صدای"))return "صدای هشدارها و شدت آن‌ها";
        if(title.contains("رفتار زنگ"))return "مدت زنگ و تکرار هشدار";
        if(title.contains("دفتر مشترک"))return "بانک‌ها، کارت‌ها و فایل‌ها";
        if(title.contains("تشخیص خودکار"))return "پایش حالت سکوت گوشی";
        if(title.contains("سازگاری"))return "اعلان‌ها و تنظیمات دستگاه";
        return "نسخه و اطلاعات برنامه";
    }
    private void openSettingsSection(int index,boolean expand,boolean scrollToRow){
        if(index<0||index>=expandedSettings.size())return;
        for(int i=0;i<expandedSettings.size();i++){
            if(i==appearanceIndex)continue;
            boolean active=expand&&i==index;
            expandedSettings.get(i).setVisibility(active?View.VISIBLE:View.GONE);
            settingsArrows.get(i).setText(active?"⌃":"⌄");
            settingsRows.get(i).setContentDescription((active?"بستن ":"باز کردن ")+settingsTitles.get(i));
        }
        if(expand&&inbox!=null&&expandedSettings.get(index)==inbox.panel)inbox.refresh();
        if(expand&&dashboard!=null&&expandedSettings.get(index)==dashboard.panel)dashboard.refresh();
        if(expand&&scrollToRow&&settingsScroll!=null){
            LinearLayout chosen=settingsRows.get(index);
            settingsScroll.post(()->settingsScroll.smoothScrollTo(0,Math.max(0,chosen.getTop()-UiKit.dp(this,18))));
        }
    }
    private void filterSettings(String query){
        int visible=0;
        for(int i=0;i<settingsTitles.size();i++){
            boolean matches=SettingsDirectory.matches(settingsTitles.get(i)+" "+sectionHint(settingsTitles.get(i)),query);
            settingsRows.get(i).setVisibility(matches?View.VISIBLE:View.GONE);
            // Hiding a section never deletes its content or resets editable values.
            if(!matches)expandedSettings.get(i).setVisibility(View.GONE);
            if(i!=appearanceIndex)settingsArrows.get(i).setText(expandedSettings.get(i).getVisibility()==View.VISIBLE?"⌃":"⌄");
            if(matches)visible++;
        }
        if(settingsSearchSummary!=null)settingsSearchSummary.setText(
                getString(R.string.nx_settings_count,PersianFinancialDisplay.digits(String.valueOf(visible)),
                    PersianFinancialDisplay.digits(String.valueOf(settingsTitles.size()))));
        if(settingsNoResults!=null)settingsNoResults.setVisibility(visible==0?View.VISIBLE:View.GONE);
    }
    private void openNamedSettings(String text){
        if(settingsSearch!=null)settingsSearch.setText("");
        for(int i=0;i<settingsTitles.size();i++){
            if(settingsTitles.get(i).contains(text)){openSettingsSection(i,true,true);return;}
        }
    }
    // Each pre-existing settings content view and all of its listeners are kept intact.
    private void addCollapsibleSettingsSection(LinearLayout root,LinearLayout content,String title){
        int firstSpace=title.indexOf(' ');
        String emoji=firstSpace>0?title.substring(0,firstSpace):"⚙️";
        String label=firstSpace>0?title.substring(firstSpace+1):title;
        LinearLayout row=R03PrivatePageUi.settingsRow(this,emoji,label,sectionHint(title));
        root.addView(row,UiKit.matchWrap(this,0,7));
        settingsRows.add(row);settingsTitles.add(title);
        TextView arrow=(TextView)row.getChildAt(2);settingsArrows.add(arrow);
        expandedSettings.add(content);
        content.setVisibility(View.GONE);
        root.addView(content,UiKit.matchWrap(this,0,11));
        final int index=settingsRows.size()-1;
        row.setOnClickListener(v->openSettingsSection(index,
                expandedSettings.get(index).getVisibility()!=View.VISIBLE,false));
    }
    private void buildUi(){appearanceIndex=-1;appearanceDirectorySignature=R03Appearance.signature(this);expandedSettings.clear();settingsRows.clear();settingsArrows.clear();settingsTitles.clear();ScrollView sc=new ScrollView(this);settingsScroll=sc;sc.setFillViewport(true);sc.setClipToPadding(false);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(UiKit.dp(this,16),UiKit.dp(this,18),UiKit.dp(this,16),UiKit.dp(this,34));root.setBackground(UiKit.screenBackground(this));root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(root);LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);Button back=UiKit.backButton(this);back.setOnClickListener(v->finish());head.addView(back);LinearLayout tb=new LinearLayout(this);tb.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,-2,1f);tl.setMargins(UiKit.dp(this,12),0,0,0);head.addView(tb,tl);tb.addView(UiKit.title(this,"تنظیمات"));root.addView(head,UiKit.matchWrap(this,0,12));
        TextView pageIntro=UiKit.muted(this,"هر تنظیمی را سریع پیدا کن؛ همه گزینه‌های قبلی در همین صفحه در دسترس‌اند.");
        root.addView(pageIntro,UiKit.matchWrap(this,0,4));
        LinearLayout searchContainer=UiKit.cardLayout(this);
        searchContainer.setPadding(UiKit.dp(this,11),UiKit.dp(this,9),UiKit.dp(this,11),UiKit.dp(this,9));
        settingsSearch=UiKit.styleField(this,new EditText(this),"🔎 جست‌وجوی تنظیمات؛ مثل صدا، باتری، پشتیبان ...");
        settingsSearch.setSingleLine(true);
        settingsSearch.setTextSize(14f);
        settingsSearch.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        settingsSearch.setContentDescription("جست‌وجو در همه گروه‌های تنظیمات Nexa");
        settingsSearch.setOnEditorActionListener((v,action,event)->{
            if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){
                android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
                if(keyboard!=null)keyboard.hideSoftInputFromWindow(settingsSearch.getWindowToken(),0);
                settingsSearch.clearFocus();
                return true;
            }
            return false;
        });
        searchContainer.addView(settingsSearch);
        root.addView(searchContainer,UiKit.matchWrap(this,0,7));
        settingsSearchSummary=UiKit.muted(this,"");
        root.addView(settingsSearchSummary,UiKit.matchWrap(this,0,11));
        TextView shortcutsLabel=UiKit.sectionTitle(this,"دسترسی سریع");shortcutsLabel.setTextSize(14f);
        root.addView(shortcutsLabel,UiKit.matchWrap(this,0,6));
        HorizontalScrollView quickScroll=new HorizontalScrollView(this);
        quickScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout quickLinks=new LinearLayout(this);
        quickLinks.setOrientation(LinearLayout.HORIZONTAL);
        quickLinks.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] quickTitles={"🔔 اعلان‌ها","📊 سلامت","🗂 پشتیبان","🎵 صداها","📋 دسترسی‌ها","🔐 امنیت","📱 دستگاه"};
        String[] quickTargets={AlertInbox.TITLE,HealthDashboard.TITLE,"مرکز پشتیبان","انتخاب صدای","وضعیت دسترسی","امنیت و پشتیبان","سازگاری"};
        for(int i=0;i<quickTitles.length;i++){
            final String target=quickTargets[i];
            Button quick=UiKit.secondaryButton(this,quickTitles[i]);quick.setTextSize(12.5f);
            LinearLayout.LayoutParams qp=new LinearLayout.LayoutParams(-2,UiKit.dp(this,48));
            qp.setMargins(0,0,UiKit.dp(this,7),0);
            quickLinks.addView(quick,qp);
            quick.setOnClickListener(v->openNamedSettings(target));
        }
        quickScroll.addView(quickLinks);
        root.addView(quickScroll,UiKit.matchWrap(this,0,11));
        TextView sectionsLabel=UiKit.sectionTitle(this,"همه تنظیمات");
        sectionsLabel.setTextColor(R03HomeUi.text(SettingsActivity.this));root.addView(sectionsLabel,UiKit.matchWrap(this,0,9));
        settingsNoResults=UiKit.muted(this,"برای این عبارت گزینه‌ای پیدا نشد. عبارت کوتاه‌تری بنویس.");
        settingsNoResults.setVisibility(View.GONE);
        root.addView(settingsNoResults,UiKit.matchWrap(this,0,9));
        inbox=new AlertInbox(this,index->{
            if(isFinishing()||isDestroyed()||(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()))return;
            if(index==0)startActivity(new Intent(this,SecurityActivity.class));
            else openNamedSettings(index==4?"مرکز پشتیبان":HealthDashboard.TITLE);
        });
        addCollapsibleSettingsSection(root,inbox.panel,"🔔 "+AlertInbox.TITLE);
        dashboard=new HealthDashboard(this,index->{
            if(isFinishing()||isDestroyed()||(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()))return;
            if(index==0)startActivity(new Intent(this,SecurityActivity.class));
            else openNamedSettings(index==1?"مرکز پشتیبان":"وضعیت دسترسی");
        });
        addCollapsibleSettingsSection(root,dashboard.panel,"📊 "+HealthDashboard.TITLE);
        settingsSearch.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){filterSettings(s.toString());}
            @Override public void afterTextChanged(Editable e){}
        });
        // Appearance is one direct child page, without rebuilding other settings panels.
        addCollapsibleSettingsSection(root,new LinearLayout(this),"🎨 ظاهر و چیدمان");
        appearanceIndex=settingsRows.size()-1;
        settingsArrows.get(appearanceIndex).setText("›");
        settingsRows.get(appearanceIndex).setContentDescription("باز کردن ظاهر و چیدمان");
        settingsRows.get(appearanceIndex).setOnClickListener(v->{
            if(!isFinishing()&&(!NexaStore.pinConfigured(this)||SecurityGate.isUnlocked()))startActivity(new Intent(this,AppearanceActivity.class));
        });
        // Compact master settings: no decorative hero. All detail panels stay accessible below.
        LinearLayout account=UiKit.colorfulCardLayout(this,1);
        account.addView(UiKit.sectionTitle(this,"👤 حساب کاربری و ایمیل"));
        account.addView(UiKit.muted(this,"نام: "+NexaStore.accountName(this)+" • ایمیل ثبت‌شده: "+NexaStore.accountEmail(this)+
            "\nبرای بازیابی آنلاین، ایمیل را ثبت و پنل ارسال ایمیل را در همین صفحه تنظیم کن."),UiKit.matchWrap(this,7,8));
        Button editAccount=UiKit.secondaryButton(this,"✎ ویرایش مشخصات");
        editAccount.setOnClickListener(v->startActivity(new Intent(this,AccountSetupActivity.class)));
        account.addView(editAccount);addCollapsibleSettingsSection(root,account,"👤 حساب کاربری و ایمیل");
        LinearLayout email=UiKit.colorfulCardLayout(this,6);email.addView(UiKit.sectionTitle(this,"✉ پنل ارسال ایمیل و بازیابی"));
        email.addView(UiKit.muted(this,"برای ارسال واقعی کد تأیید، اطلاعات پروژه Supabase را وارد کن. Anon Key عمومی است؛ رمز ایمیل شخصی لازم نیست.\nوضعیت: "+(NexaStore.emailSupabaseUrl(this).trim().isEmpty()?"پیکربندی نشده":(NexaStore.emailVerified(this)?"متصل • ایمیل تأییدشده ✓":"پیکربندی شده • ایمیل هنوز تأیید نشده"))),UiKit.matchWrap(this,6,10));
        EditText emailUrl=field("Supabase URL");emailUrl.setText(NexaStore.emailSupabaseUrl(this));email.addView(emailUrl,UiKit.matchWrap(this,0,6));
        EditText emailKey=field("Supabase Anon Key");emailKey.setText(NexaStore.emailSupabaseAnon(this));emailKey.setTextDirection(View.TEXT_DIRECTION_LTR);email.addView(emailKey,UiKit.matchWrap(this,0,8));
        LinearLayout emailActions=new LinearLayout(this);Button saveEmail=UiKit.secondaryButton(this,"ذخیره تنظیمات");Button testEmail=UiKit.secondaryButton(this,"ارسال کد آزمایشی");
        saveEmail.setOnClickListener(v->{if(!backupAuthorized())return;NexaStore.setEmailPanel(this,emailUrl.getText().toString().trim(),emailKey.getText().toString().trim());Toast.makeText(this,"تنظیمات ایمیل ذخیره شد.",Toast.LENGTH_SHORT).show();});
        testEmail.setOnClickListener(v->{if(!backupAuthorized())return;final long auth=SecurityGate.token();NexaStore.setEmailPanel(this,emailUrl.getText().toString().trim(),emailKey.getText().toString().trim());String target=NexaStore.accountEmail(this);if(target.trim().isEmpty()){Toast.makeText(this,"ابتدا ایمیل حساب کاربری را ثبت کن.",Toast.LENGTH_LONG).show();return;}testEmail.setEnabled(false);testEmail.setText("در حال ارسال…");EmailRecoveryClient.sendOtp(this,target,(ok,msg)->{testEmail.setEnabled(true);testEmail.setText("ارسال کد آزمایشی");if(!SecurityGate.matches(auth)||isFinishing()||isDestroyed())return;Toast.makeText(this,msg,Toast.LENGTH_LONG).show();if(!ok)return;
            EditText code=field("کد تأیید ایمیل");code.setSaveEnabled(false);code.setInputType(InputType.TYPE_CLASS_NUMBER);
            R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("تأیید ایمیل بازیابی").setView(code).setPositiveButton("تأیید",(d,w)->{
                if(!SecurityGate.matches(auth)||isFinishing())return;
                EmailRecoveryClient.verifyOtp(this,target,code.getText().toString().trim(),(verified,message)->{if(!SecurityGate.matches(auth)||isFinishing()||isDestroyed())return;boolean saved=verified&&NexaStore.markEmailVerified(this,target);Toast.makeText(this,verified?(saved?"ایمیل بازیابی تأیید شد.":"ثبت ایمیل تأییدشده انجام نشد."):message,Toast.LENGTH_LONG).show();});
            }).setNegativeButton("انصراف",null).show();});});
        emailActions.addView(saveEmail,new LinearLayout.LayoutParams(0,-2,1f));emailActions.addView(testEmail,new LinearLayout.LayoutParams(0,-2,1f));email.addView(emailActions);addCollapsibleSettingsSection(root,email,"✉ پنل ارسال ایمیل و بازیابی");
        LinearLayout secure=UiKit.colorfulCardLayout(this,3);secure.addView(UiKit.sectionTitle(this,"🔐 امنیت و Backup صندوق امن"));secure.addView(UiKit.muted(this,"Recovery Code، قفل خودکار و Backup رمزگذاری‌شده Vault. فایل Vault بدون گذرواژه قابل خواندن نیست."),UiKit.matchWrap(this,6,10));Button sec=UiKit.secondaryButton(this,"تنظیمات امنیتی");sec.setOnClickListener(v->startActivity(new Intent(this,SecurityActivity.class)));secure.addView(sec,UiKit.matchWrap(this,0,7));LinearLayout vb=new LinearLayout(this);Button ve=UiKit.secondaryButton(this,"خروجی امن Vault");Button vi=UiKit.secondaryButton(this,"بازیابی Vault");ve.setOnClickListener(v->askVaultPassword(true));vi.setOnClickListener(v->askVaultPassword(false));vb.addView(ve,new LinearLayout.LayoutParams(0,-2,1f));vb.addView(vi,new LinearLayout.LayoutParams(0,-2,1f));secure.addView(vb);addCollapsibleSettingsSection(root,secure,"🔐 امنیت و Backup صندوق امن");
        LinearLayout access=UiKit.colorfulCardLayout(this,0);access.addView(UiKit.sectionTitle(this,"راه‌اندازی کامل دسترسی‌ها"));access.addView(UiKit.muted(this,"در نصب اول خودکار اجرا می‌شود؛ هر صفحه را تأیید کنی، صفحه بعدی خودش باز می‌شود."),UiKit.matchWrap(this,6,14));setupButton=UiKit.primaryButton(this,"شروع راه‌اندازی کامل");setupButton.setOnClickListener(v->{setupInProgress=true;waitingSpecialStep=0;continueSetup();});access.addView(setupButton);addCollapsibleSettingsSection(root,access,"🛠 راه‌اندازی دسترسی‌ها");LinearLayout checklist=UiKit.colorfulCardLayout(this,1);checklist.addView(UiKit.sectionTitle(this,"وضعیت دسترسی‌ها"));overlayStatus=status("نمایش روی برنامه‌ها");dndStatus=status("کنترل Silent / Vibrate");phoneStatus=status("تماس، مخاطبین، پیامک و اعلان‌ها");screeningStatus=status("Call Screening تماس‌های مجاز");exactAlarmStatus=status("آلارم دقیق");fullScreenStatus=status("نمایش تمام‌صفحه هشدار روی Lock Screen");batteryStatus=status("فعالیت پس‌زمینه بدون محدودیت");checklist.addView(overlayStatus,UiKit.matchWrap(this,12,5));checklist.addView(dndStatus,UiKit.matchWrap(this,0,5));checklist.addView(phoneStatus,UiKit.matchWrap(this,0,5));checklist.addView(screeningStatus,UiKit.matchWrap(this,0,5));checklist.addView(exactAlarmStatus,UiKit.matchWrap(this,0,5));checklist.addView(fullScreenStatus,UiKit.matchWrap(this,0,5));checklist.addView(batteryStatus);
        biometricSetupStatus=status("اثر انگشت (اختیاری)");checklist.addView(biometricSetupStatus,UiKit.matchWrap(this,0,6));
        Button biometricSettings=UiKit.secondaryButton(this,"بررسی اثر انگشت در امنیت نکسا");biometricSettings.setOnClickListener(v->startActivity(new Intent(this,SecurityActivity.class)));checklist.addView(biometricSettings,UiKit.matchWrap(this,4,0));
        LinearLayout accessActions=new LinearLayout(this);Button exactSettings=UiKit.secondaryButton(this,"آلارم دقیق");Button batterySettings=UiKit.secondaryButton(this,"باتری");
        exactSettings.setOnClickListener(v->{try{if(Build.VERSION.SDK_INT>=31)startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}}});
        batterySettings.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}}});
        accessActions.addView(exactSettings,new LinearLayout.LayoutParams(0,-2,1f));accessActions.addView(batterySettings,new LinearLayout.LayoutParams(0,-2,1f));checklist.addView(accessActions,UiKit.matchWrap(this,9,0));addCollapsibleSettingsSection(root,checklist,"📋 وضعیت دسترسی‌ها");
        LinearLayout sms=UiKit.colorfulCardLayout(this,2);sms.addView(UiKit.sectionTitle(this,"📩 کد اضطراری پیامکی"));sms.addView(UiKit.muted(this,"فقط اگر پیامک از شماره تعریف‌شده باشد و کد داخل متن باشد، گوشی از Silent/Vibrate خارج می‌شود."),UiKit.matchWrap(this,6,10));smsSwitch=R03PrivatePageUi.styledSwitch(this);smsSwitch.setText("فعال");smsSwitch.setTextColor(R03HomeUi.text(SettingsActivity.this));smsSwitch.setChecked(NexaStore.smsEnabled(this));sms.addView(smsSwitch);smsNumber=field("شماره مجاز برای پیامک اضطراری");smsNumber.setInputType(InputType.TYPE_CLASS_PHONE);smsNumber.setText(NexaStore.smsNumber(this));sms.addView(smsNumber,UiKit.matchWrap(this,8,6));smsCode=field("کد محرمانه؛ مثلاً NX-4827");smsCode.setText(NexaStore.smsCode(this));sms.addView(smsCode,UiKit.matchWrap(this,0,8));smsAnyone=R03PrivatePageUi.styledSwitch(this);smsAnyone.setText("اجازه استفاده از کد از هر شماره (با احتیاط)");
        smsAnyone.setTextColor(R03HomeUi.text(SettingsActivity.this));smsAnyone.setChecked(NexaStore.smsFromAnyone(this));sms.addView(smsAnyone);
        sms.addView(UiKit.muted(this,"برای چند مخاطب، شماره‌ها را با «،» یا خط جدید جدا کن. کد باید حداقل ۸ کاراکتر باشد و متن پیامک دقیقاً همان کد باشد."),UiKit.matchWrap(this,6,8));
        Button smsContact=UiKit.secondaryButton(this,"➕ انتخاب مخاطب مجاز");
        smsContact.setOnClickListener(v->{Intent intent=new Intent(Intent.ACTION_PICK,
            android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI);startActivityForResult(intent,REQ_SMS_CONTACT);});
        sms.addView(smsContact,UiKit.matchWrap(this,0,9));
        smsSavedStatus=UiKit.muted(this,NexaStore.smsCode(this).isEmpty()?"هنوز کدی ذخیره نشده.":"✓ کد اضطراری ذخیره شده و فعال است.");if(!NexaStore.smsCode(this).isEmpty())smsSavedStatus.setTextColor(R03HomeUi.positive(SettingsActivity.this));sms.addView(smsSavedStatus,UiKit.matchWrap(this,0,8));
        saveSms=UiKit.secondaryButton(this,NexaStore.smsCode(this).isEmpty()?"ذخیره کد اضطراری":"✓ کد اضطراری ذخیره شده");saveSms.setOnClickListener(v->{String code=smsCode.getText().toString().trim();
            if(smsSwitch.isChecked()&&code.length()<8){Toast.makeText(this,"کد اضطراری باید حداقل ۸ کاراکتر باشد.",Toast.LENGTH_LONG).show();return;}
            NexaStore.setSmsEnabled(this,smsSwitch.isChecked());NexaStore.setSmsNumber(this,smsNumber.getText().toString().trim());
            NexaStore.setSmsFromAnyone(this,smsAnyone.isChecked());NexaStore.setSmsCode(this,code);saveSms.setText("✓ کد اضطراری ذخیره شده");smsSavedStatus.setText("✓ تنظیمات پیامک اضطراری ذخیره شد.");smsSavedStatus.setTextColor(R03HomeUi.positive(SettingsActivity.this));Toast.makeText(this,"ذخیره شد.",Toast.LENGTH_SHORT).show();});sms.addView(saveSms);addCollapsibleSettingsSection(root,sms,"📩 کد اضطراری پیامکی");
        addCollapsibleSettingsSection(root,backupCenter(),"🗂 مرکز پشتیبان‌گیری و بازیابی");
        LinearLayout tools=UiKit.colorfulCardLayout(this,3);tools.addView(UiKit.sectionTitle(this,"امنیت و پشتیبان‌گیری"));Button security=UiKit.secondaryButton(this,"🔐 PIN و اثر انگشت");security.setOnClickListener(v->startActivity(new Intent(this,SecurityActivity.class)));tools.addView(security,UiKit.matchWrap(this,10,8));Button export=UiKit.secondaryButton(this,"⬆ پشتیبان رمزگذاری‌شده");export.setOnClickListener(v->askGeneralExport());tools.addView(export,UiKit.matchWrap(this,0,8));Button imp=UiKit.secondaryButton(this,isPilot()?"انتقال از نکسا و بررسی پشتیبان":"⬇ بازیابی Backup");imp.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startBackupPicker(i,REQ_IMPORT);});tools.addView(imp,UiKit.matchWrap(this,0,8));tools.addView(UiKit.muted(this,"پشتیبان عمومی جدید با گذرواژه محافظت می‌شود. PIN، تنظیمات بازیابی، Vault و فایل‌های تصویری در آن نیستند. Vault را جداگانه خروجی بگیرید؛ تصاویر را جداگانه نگه دارید. بکاپ خودکار اندروید فقط چیدمان دارایی‌ها را منتقل می‌کند."),UiKit.matchWrap(this,0,8));Button photos=UiKit.secondaryButton(this,"انتقال تصاویر فاکتور خرید");
        photos.setOnClickListener(v->photoOptions());tools.addView(photos,UiKit.matchWrap(this,0,8));
        Button test=UiKit.secondaryButton(this,"🧪 Nexa Test Center");test.setOnClickListener(v->startActivity(new Intent(this,TestCenterActivity.class)));tools.addView(test);addCollapsibleSettingsSection(root,tools,"🛡 امنیت و پشتیبان‌گیری");
        LinearLayout sounds=UiKit.colorfulCardLayout(this,5);
        sounds.addView(UiKit.sectionTitle(this,"🎵 صدای هشدارهای Nexa"));

        int[] profiles={NexaAudioController.SOUND_ALARM,NexaAudioController.SOUND_REMINDER,
                NexaAudioController.SOUND_BATTERY,NexaAudioController.SOUND_THEFT,
                NexaAudioController.SOUND_SILENT_EXIT};
        String[] labels={"دارو و هشدار عمومی","یادآورها و قرارها","باتری و شارژ","امنیت و ضدسرقت","پایان حالت سکوت"};
        soundButtons.clear();
        java.util.ArrayList<Runnable> refreshAudioControls=new java.util.ArrayList<>();
        for(int j=0;j<profiles.length;j++){
            final int profile=profiles[j];
            final String profileLabel=labels[j];
            Button profileToggle=UiKit.secondaryButton(this,profileLabel+"  ▾");
            sounds.addView(profileToggle,UiKit.matchWrap(this,0,5));
            LinearLayout profilePanel=new LinearLayout(this);
            profilePanel.setOrientation(LinearLayout.VERTICAL);
            profilePanel.setVisibility(View.GONE);
            profilePanel.setPadding(UiKit.dp(this,8),UiKit.dp(this,5),UiKit.dp(this,8),UiKit.dp(this,8));
            profileToggle.setOnClickListener(v->{boolean expanded=profilePanel.getVisibility()!=View.VISIBLE;
                profilePanel.setVisibility(expanded?View.VISIBLE:View.GONE);
                profileToggle.setText(profileLabel+(expanded?"  ▴":"  ▾"));});
            Button choose=UiKit.secondaryButton(this,"🎵 "+labels[j]);
            soundButtons.put(profile,choose);
            refreshSoundButton(profile);
            choose.setOnClickListener(v->showSoundChoices(profile));
            profilePanel.addView(choose,UiKit.matchWrap(this,0,7));
            Button quickPreview=UiKit.secondaryButton(this,"▶ پخش آزمایشی «"+labels[j]+"» — ۵ ثانیه");
            quickPreview.setOnClickListener(v->previewSound(profile));
            profilePanel.addView(quickPreview,UiKit.matchWrap(this,0,4));
            final int min=AlarmSoundSelection.minVolumePercent(profile);
            TextView volumeTitle=UiKit.muted(this,"");
            profilePanel.addView(volumeTitle,UiKit.matchWrap(this,7,3));
            SeekBar volume=new SeekBar(this);
            volume.setMax(100);
            volume.setProgress(AlarmSoundSelection.volumePercent(this,profile));
            volume.setContentDescription("شدت صدای "+labels[j]);
            profilePanel.addView(volume,UiKit.matchWrap(this,0,4));
            volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){
                    if(!fromUser)return;
                    int corrected=AlarmSoundSelection.normalizedVolumePercent(profile,progress);
                    if(corrected!=progress)bar.setProgress(corrected);
                    AlarmSoundSelection.setVolumePercent(SettingsActivity.this,profile,corrected);
                    volumeTitle.setText(volumeLabel(SettingsActivity.this,corrected,min));
                }
                @Override public void onStartTrackingTouch(SeekBar bar){stopPreview();}
                @Override public void onStopTrackingTouch(SeekBar bar){}
            });
            volumeTitle.setText(volumeLabel(SettingsActivity.this,volume.getProgress(),min));
            if(profile==NexaAudioController.SOUND_THEFT){
                profilePanel.addView(UiKit.muted(this,"🔒 ویبره ضدسرقت همیشه روشن است و شدت صدا کمتر از ۸۰٪ نمی‌شود."),UiKit.matchWrap(this,0,4));
                refreshAudioControls.add(()->{
                    volume.setProgress(AlarmSoundSelection.volumePercent(this,profile));
                    volumeTitle.setText(volumeLabel(SettingsActivity.this,volume.getProgress(),min));
                });
            }else if(profile==NexaAudioController.SOUND_SILENT_EXIT){
                refreshAudioControls.add(()->{
                    volume.setProgress(AlarmSoundSelection.volumePercent(this,profile));
                    volumeTitle.setText(volumeLabel(SettingsActivity.this,volume.getProgress(),min));
                });
            }else{
                Switch vibrate=R03PrivatePageUi.styledSwitch(this);
                vibrate.setText(R.string.nx_vibration);
                vibrate.setChecked(AlarmSoundSelection.vibrationEnabled(this,profile));
                vibrate.setOnCheckedChangeListener((button,enabled)->
                    AlarmSoundSelection.setVibrationEnabled(this,profile,enabled));
                profilePanel.addView(vibrate,UiKit.matchWrap(this,0,7));
                refreshAudioControls.add(()->{
                    volume.setProgress(AlarmSoundSelection.volumePercent(this,profile));
                    volumeTitle.setText(volumeLabel(SettingsActivity.this,volume.getProgress(),min));
                    vibrate.setChecked(AlarmSoundSelection.vibrationEnabled(this,profile));
                });
            }
            sounds.addView(profilePanel,UiKit.matchWrap(this,0,2));
        }

        Button resetSounds=UiKit.secondaryButton(this,"↺ بازنشانی صدا، شدت و ویبره همه هشدارها");
        resetSounds.setOnClickListener(v->R03PlannerUi.plannerDialog(SettingsActivity.this)
            .setTitle("بازنشانی صدای هشدارها")
            .setMessage("صدای انتخابی، شدت صدا و ویبره پنج دسته Nexa به حالت پیش‌فرض برمی‌گردند. تنظیمات اعلان‌های اندروید تغییر نمی‌کنند.")
            .setNegativeButton("انصراف",null)
            .setPositiveButton("بازنشانی",(dialog,which)->{
                stopPreview();
                AlarmSoundSelection.resetAll(this);
                for(int profile:profiles)refreshSoundButton(profile);
                for(Runnable refresh:refreshAudioControls)refresh.run();
                Toast.makeText(this,"صدا، شدت و ویبره هشدارها بازنشانی شد",Toast.LENGTH_SHORT).show();
            }).show());
        sounds.addView(resetSounds,UiKit.matchWrap(this,8,7));

        Button systemChannels=UiKit.secondaryButton(this,"⚙ تنظیم صدای اعلان‌های اندروید");
        systemChannels.setOnClickListener(v->{
            try{startActivity(AlarmSoundSelection.notificationSettingsIntent(this));}
            catch(Exception e){Toast.makeText(this,"تنظیمات اعلان‌های گوشی در دسترس نیست",Toast.LENGTH_LONG).show();}
        });
        sounds.addView(systemChannels,UiKit.matchWrap(this,0,7));
        addCollapsibleSettingsSection(root,sounds,"🎵 انتخاب صدای هشدارها");
        LinearLayout alarmPrefs=UiKit.colorfulCardLayout(this,5);alarmPrefs.addView(UiKit.sectionTitle(this,"⏰ رفتار زنگ هشدار"));alarmPrefs.addView(UiKit.muted(this,"پیش‌فرض Nexa این است که زنگ و ویبره تا تأیید خودت ادامه داشته باشد. اگر خواستی می‌توانی مدت زنگ را محدود کنی؛ تکرار ۵ دقیقه‌ای تا تأیید همچنان برقرار می‌ماند."),UiKit.matchWrap(this,6,10));
        Spinner ringDuration=UiKit.styledSpinner(this);String[] ringLabels={"تا تأیید من زنگ بزند","۳۰ ثانیه","۱ دقیقه","۲ دقیقه","۵ دقیقه"};long[] ringValues={0L,30_000L,60_000L,120_000L,300_000L};ArrayAdapter<String> ringAdapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,ringLabels){@Override public View getView(int p,View v,android.view.ViewGroup par){TextView t=(TextView)super.getView(p,v,par);t.setTextColor(R03HomeUi.text(SettingsActivity.this));return t;}@Override public View getDropDownView(int p,View v,android.view.ViewGroup par){TextView t=(TextView)super.getDropDownView(p,v,par);t.setTextColor(R03HomeUi.text(SettingsActivity.this));t.setBackgroundColor(R03HomeUi.cardColor(SettingsActivity.this));return t;}};ringDuration.setAdapter(ringAdapter);long currentRing=AppPrefs.getAlarmRingDurationMs(this);for(int i=0;i<ringValues.length;i++)if(ringValues[i]==currentRing)ringDuration.setSelection(i);ringDuration.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){AppPrefs.setAlarmRingDurationMs(SettingsActivity.this,ringValues[pos]);}public void onNothingSelected(android.widget.AdapterView<?> p){}});alarmPrefs.addView(ringDuration);addCollapsibleSettingsSection(root,alarmPrefs,"⏰ رفتار زنگ هشدار");
        LinearLayout dataTools=UiKit.colorfulCardLayout(this,4);dataTools.addView(UiKit.sectionTitle(this,"دفتر مشترک و فایل‌های Nexa"));Button entityManager=UiKit.secondaryButton(this,"🏪 فروشندگان، بانک‌ها و کارت‌ها");entityManager.setOnClickListener(v->startActivity(new Intent(this,SharedEntitiesActivity.class)));dataTools.addView(entityManager,UiKit.matchWrap(this,10,8));Button mediaManager=UiKit.secondaryButton(this,"🖼 مدیریت مرکزی فایل‌ها و فاکتورها");mediaManager.setOnClickListener(v->startActivity(new Intent(this,FileCenterActivity.class)));dataTools.addView(mediaManager);addCollapsibleSettingsSection(root,dataTools,"🗂 دفتر مشترک و فایل‌های Nexa");
        LinearLayout monitor=UiKit.cardLayout(this);LinearLayout mr=new LinearLayout(this);mr.setGravity(Gravity.CENTER_VERTICAL);TextView mt=UiKit.sectionTitle(this,"تشخیص خودکار Silent / Vibrate");mr.addView(mt,new LinearLayout.LayoutParams(0,-2,1f));Switch sw=R03PrivatePageUi.styledSwitch(this);sw.setChecked(AppPrefs.isMonitoringEnabled(this));sw.setText(sw.isChecked()?"روشن":"خاموش");mr.addView(sw);monitor.addView(mr);monitor.addView(UiKit.muted(this,"پس از روشن‌شدن گوشی، Nexa دوباره آماده می‌شود."),UiKit.matchWrap(this,8,0));sw.setOnCheckedChangeListener((b,v)->{AppPrefs.setMonitoringEnabled(this,v);sw.setText(v?"روشن":"خاموش");});addCollapsibleSettingsSection(root,monitor,"🔕 تشخیص خودکار Silent / Vibrate");
        LinearLayout compat=UiKit.colorfulCardLayout(this,6);compat.addView(UiKit.sectionTitle(this,"📱 سازگاری این دستگاه"));
        String device=android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+" • Android "+android.os.Build.VERSION.RELEASE+" (API "+android.os.Build.VERSION.SDK_INT+")";
        String maker=Build.MANUFACTURER==null?"":Build.MANUFACTURER.toLowerCase(java.util.Locale.US);String brandHint="";
        if(maker.contains("xiaomi")||maker.contains("redmi"))brandHint="\nنکته Xiaomi/Redmi: برای هشدارهای مطمئن، Autostart و Battery saver برنامه را هم بررسی کن.";
        else if(maker.contains("samsung"))brandHint="\nنکته Samsung: اگر هشدارها دیر می‌رسند، Nexa را از Sleeping/Deep sleeping apps خارج کن.";
        else if(maker.contains("huawei")||maker.contains("honor"))brandHint="\nنکته Huawei/Honor: اجرای پس‌زمینه Nexa را در App launch روی حالت دستی و مجاز بررسی کن.";
        else if(maker.contains("oneplus")||maker.contains("oppo")||maker.contains("realme"))brandHint="\nنکته دستگاه: Battery optimization و Auto launch را برای Nexa بررسی کن.";
        compat.addView(UiKit.muted(this,device+"\nNexa از Android 8 به بالا پشتیبانی می‌کند. وضعیت مجوزهای هشدار و اجرای پس‌زمینه از بخش «وضعیت دسترسی‌ها» قابل بررسی است."+brandHint),UiKit.matchWrap(this,6,10));
        LinearLayout compatActions=new LinearLayout(this);Button appSettings=UiKit.secondaryButton(this,"تنظیمات برنامه");Button notifSettings=UiKit.secondaryButton(this,"تنظیمات اعلان‌ها");
        appSettings.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}});
        notifSettings.setOnClickListener(v->{try{Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);i.putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}}});
        compatActions.addView(appSettings,new LinearLayout.LayoutParams(0,-2,1f));compatActions.addView(notifSettings,new LinearLayout.LayoutParams(0,-2,1f));compat.addView(compatActions);addCollapsibleSettingsSection(root,compat,"📱 سازگاری این دستگاه");
        LinearLayout about=UiKit.cardLayout(this);about.setBackground(R03PageUi.card(this));about.addView(UiKit.sectionTitle(this,"درباره Nexa"));TextView info=UiKit.muted(this,"NEXA "+VersionUtil.name(this)+"\nObsidian Personal Assistant\n\nسازنده: Darvish\nشماره تماس سازنده: 09354485733\nایمیل: "+(NexaStore.emailSupabaseUrl(this).trim().isEmpty()?"پیکربندی نشده":(NexaStore.emailVerified(this)?"تأیید شده":"پیکربندی شده")));info.setTextSize(14);about.addView(info,UiKit.matchWrap(this,8,0));addCollapsibleSettingsSection(root,about,"ℹ درباره Nexa");filterSettings("");setContentView(sc);refreshStatuses();}
    private void showSoundChoices(int profile){
        pendingSoundProfile=profile;
        R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("انتخاب صدای هشدار")
            .setItems(new String[]{"صدای پیش‌فرض Nexa","زنگ‌ها و اعلان‌های گوشی",
                "فایل صوتی حافظه داخلی یا خارجی","شنیدن صدای فعلی (۵ ثانیه)"},(d,which)->{
                if(which==0){
                    stopPreview();
                    AlarmSoundSelection.save(this,profile,null);
                    refreshSoundButton(profile);
                    Toast.makeText(this,"صدای پیش‌فرض انتخاب شد",Toast.LENGTH_SHORT).show();
                }else if(which==1){
                    Intent i=new Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER);
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE,
                        android.media.RingtoneManager.TYPE_ALARM|
                        android.media.RingtoneManager.TYPE_RINGTONE|
                        android.media.RingtoneManager.TYPE_NOTIFICATION);
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false);
                    i.putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        AlarmSoundSelection.resolve(this,profile));
                    try{startActivityForResult(i,REQ_SOUND_SYSTEM);}
                    catch(Exception e){Toast.makeText(this,"انتخابگر زنگ در این گوشی موجود نیست",Toast.LENGTH_LONG).show();}
                }else if(which==2){
                    try{startActivityForResult(AlarmSoundSelection.audioDocumentIntent(),REQ_SOUND_DOCUMENT);}
                    catch(Exception e){Toast.makeText(this,"انتخاب فایل صوتی ممکن نیست",Toast.LENGTH_LONG).show();}
                }else{
                    previewSound(profile);
                }
            }).setNegativeButton("بستن",null).show();
    }

    private void showBankManager(){LinearLayout box=UiKit.dialogPanel(this);box.addView(UiKit.sectionTitle(this,"کارت‌های بانکی"),UiKit.matchWrap(this,0,8));java.util.List<NexaStore.BankCard> cards=NexaStore.bankCards(this);if(cards.isEmpty())box.addView(UiKit.muted(this,"هنوز کارتی ثبت نشده."),UiKit.matchWrap(this,0,8));for(NexaStore.BankCard c:cards){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.addView(UiKit.muted(this,c.display()),new LinearLayout.LayoutParams(0,-2,1f));Button e=UiKit.editIconButton(this);e.setOnClickListener(v->bankEditDialog(c));row.addView(e,new LinearLayout.LayoutParams(UiKit.dp(this,42),UiKit.dp(this,42)));Button d=UiKit.deleteIconButton(this);d.setOnClickListener(v->R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("حذف کارت؟").setMessage(c.display()).setPositiveButton("حذف",(x,w)->{NexaStore.removeBankCard(this,c.id);showBankManager();}).setNegativeButton("انصراف",null).show());LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(UiKit.dp(this,42),UiKit.dp(this,42));dl.setMargins(UiKit.dp(this,4),0,0,0);row.addView(d,dl);box.addView(row,UiKit.matchWrap(this,0,5));}Button add=UiKit.addIconButton(this);add.setOnClickListener(v->bankEditDialog(null));box.addView(add,UiKit.matchWrap(this,8,0));R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("مدیریت بانک‌ها").setView(box).setNegativeButton("بستن",null).show();}
    private void bankEditDialog(NexaStore.BankCard existing){LinearLayout box=UiKit.dialogPanel(this);EditText bank=field("نام بانک");EditText label=field("عنوان؛ مثلاً کارت روزمره");EditText last4=field("۴ رقم آخر کارت (اختیاری)");last4.setInputType(InputType.TYPE_CLASS_NUMBER);if(existing!=null){bank.setText(existing.bank);label.setText(existing.label);last4.setText(existing.last4);}box.addView(bank);box.addView(label);box.addView(last4);R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle(existing==null?"کارت جدید":"ویرایش کارت").setView(box).setPositiveButton("ذخیره",(d,w)->{if(bank.getText().toString().trim().isEmpty())return;NexaStore.BankCard c=existing==null?new NexaStore.BankCard():existing;c.bank=bank.getText().toString().trim();c.label=label.getText().toString().trim();String l=last4.getText().toString().trim();c.last4=l.length()>4?l.substring(l.length()-4):l;NexaStore.upsertBankCard(this,c);Toast.makeText(this,"کارت ذخیره شد.",Toast.LENGTH_SHORT).show();}).setNegativeButton("انصراف",null).show();}
    private String mediaModuleLabel(String module){if("shopping".equals(module))return "فاکتورهای خرید";if("docs".equals(module))return "مدارک";if("garage".equals(module))return "گاراژ";if("home".equals(module))return "خانه";if("case".equals(module))return "پرونده‌ها";if("assets".equals(module))return "دارایی‌ها";return module;}
    private void showMediaManager(){int count=AttachmentStore.count(this);long bytes=AttachmentStore.totalBytes(this);LinearLayout box=UiKit.dialogPanel(this);box.addView(UiKit.sectionTitle(this,"تصاویر ذخیره‌شده در Nexa"));box.addView(UiKit.muted(this,count+" تصویر • "+AttachmentStore.humanSize(bytes)),UiKit.matchWrap(this,6,10));String[] modules={"shopping","docs","garage","home","case","assets","general"};boolean any=false;for(String module:modules){int mc=AttachmentStore.countExistingModule(this,module);if(mc<=0)continue;any=true;Button b=UiKit.secondaryButton(this,"🗂 "+mediaModuleLabel(module)+" • "+mc+" تصویر • "+AttachmentStore.humanSize(AttachmentStore.bytesExistingModule(this,module)));b.setOnClickListener(v->confirmDeleteMedia(module));box.addView(b,UiKit.matchWrap(this,0,7));}if(!any)box.addView(UiKit.muted(this,"هنوز تصویر ذخیره‌شده‌ای وجود ندارد."),UiKit.matchWrap(this,0,8));Button all=UiKit.secondaryButton(this,"🗑 حذف همه تصاویر Nexa");all.setOnClickListener(v->confirmDeleteMedia("all"));box.addView(all,UiKit.matchWrap(this,5,0));R03PlannerUi.plannerDialog(SettingsActivity.this).setView(box).setNegativeButton("بستن",null).show();}
    private void confirmDeleteMedia(String scope){boolean all="all".equals(scope);String label=all?"همه تصاویر Nexa":mediaModuleLabel(scope);int count=all?AttachmentStore.count(this):AttachmentStore.countExistingModule(this,scope);String title=label+" پاک شود؟";R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle(title).setMessage(count+" تصویر انتخاب شده است. این کار برگشت‌پذیر نیست؛ عکس اصلی گالری گوشی حذف نمی‌شود.").setPositiveButton("ادامه",(d,w)->R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("تأیید نهایی").setMessage("حذف "+label+" قطعی است. مطمئنی؟").setPositiveButton("مطمئنم، پاک کن",(d2,w2)->{if(all){AttachmentStore.deleteAll(this);NexaStore.clearShoppingReceipts(this);}else{if("shopping".equals(scope)){for(NexaStore.ShoppingReceipt r:NexaStore.shoppingReceipts(this))AttachmentStore.deletePath(this,r.localPath);NexaStore.clearShoppingReceipts(this);}AttachmentStore.deleteExistingModule(this,scope);}Toast.makeText(this,"تصاویر انتخاب‌شده از Nexa پاک شدند.",Toast.LENGTH_LONG).show();}).setNegativeButton("انصراف",null).show()).setNegativeButton("انصراف",null).show();}
    private String pendingVaultPassword="";
    private static final int PHOTO_OUT=7200,PHOTO_IN=7201,PHOTO_ORIGINAL=7202;
    private boolean photoBusy;
    private long pendingBackupToken;
    private int pendingBackupRequest;
    private boolean backupAuthorized(){if(NexaStore.pinConfigured(this)&&SecurityGate.isUnlocked()&&!isFinishing())return true;Toast.makeText(this,"برای پشتیبان‌گیری ابتدا PIN و نشست معتبر لازم است.",Toast.LENGTH_LONG).show();return false;}
    private void startBackupPicker(Intent i,int request){if(!backupAuthorized()){pendingVaultPassword="";return;}pendingBackupToken=SecurityGate.token();pendingBackupRequest=request;try{startActivityForResult(i,request);}catch(Exception e){pendingVaultPassword="";pendingBackupToken=0;pendingBackupRequest=0;Toast.makeText(this,"انتخاب فایل ممکن نیست.",Toast.LENGTH_LONG).show();}}
    private boolean backupRequest(int r){return r==REQ_HOME_ONLY||isHealthRequest(r)||r==PHOTO_IN||r==PHOTO_OUT||r==PHOTO_ORIGINAL||r==REQ_EXPORT||r==REQ_IMPORT||r==REQ_VAULT_EXPORT||r==REQ_VAULT_IMPORT;}
    private boolean consumeBackup(int r){boolean valid=pendingBackupRequest==r&&NexaStore.pinConfigured(this)&&SecurityGate.matches(pendingBackupToken)&&!isFinishing();pendingBackupToken=0;pendingBackupRequest=0;if(!valid)pendingVaultPassword="";return valid;}
    private EditText backupPasswordField(String title){EditText e=field(title);e.setSaveEnabled(false);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);return e;}
    private static final int CHECK_BASE=7210,REQ_HOME_ONLY=7220;
    private static final String[] BACKUP_TYPES={"اطلاعات عمومی","تصاویر فاکتور خرید","صندوق امن"};
    private final TextView[] checkLabels=new TextView[3];
    private final String[] lastChecks=new String[3];
    private final int[] checkColors=new int[3];
    private Button undoHome;
    private void updateUndoHome(){
        if(undoHome==null)return;
        int mask=HomeUndo.available(this);
        undoHome.setVisibility(mask==0?View.GONE:View.VISIBLE);
        if(mask==0)return;
        java.util.List<String> labels=new java.util.ArrayList<>();
        if((mask&1)!=0)labels.add("چیدمان");
        if((mask&2)!=0)labels.add("قالب");
        if((mask&4)!=0)labels.add("زمان‌بندی");
        String label="بازگشت به قبل از بازیابی • "+android.text.TextUtils.join("، ",labels);
        undoHome.setText(label);
    }
    private boolean checkingBackup;
    private final TextView[] exportTimes=new TextView[3];
    private final Button[] periodButtons=new Button[3];
    private Button backupPermission;
    private TextView reminderHint;
    private void chooseInterval(int kind){
        if(!hubReady())return;
        long token=SecurityGate.token();
        int current=0;
        for(int j=0;j<4;j++)if(BackupSchedule.days(this,kind)==BackupSchedule.PERIODS[j])current=j;
        showTransfer(R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("یادآوری "+BACKUP_TYPES[kind])
            .setSingleChoiceItems(BackupSchedule.OPTIONS,current,(d,index)->{
                d.dismiss();
                if(!SecurityGate.matches(token))return;
                BackupSchedule.set(this,kind,BackupSchedule.PERIODS[index],System.currentTimeMillis());
                BackupSchedule.sync(this);
                BackupSchedule.clearIfDone(this);
                refreshBackupSchedule();
            }).setNegativeButton("انصراف",null).create());
    }
    private void notificationOptions(){
        if(!hubReady())return;
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            boolean channel=nm.areNotificationsEnabled()&&nm.getNotificationChannel(BackupSchedule.CHANNEL)!=null;
            Intent settings=new Intent(channel?Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS:Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            settings.putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
            if(channel)settings.putExtra(Settings.EXTRA_CHANNEL_ID,BackupSchedule.CHANNEL);
            startActivity(settings);
        }catch(RuntimeException e){Toast.makeText(this,"اعلان‌ها را در تنظیمات گوشی فعال کن.",Toast.LENGTH_LONG).show();}
    }
    private void refreshBackupSchedule(){
        if(dashboard!=null&&dashboard.panel.getVisibility()==View.VISIBLE)dashboard.refresh();
        if(reminderHint==null||periodButtons[2]==null)return;
        long now=System.currentTimeMillis();
        for(int k=0;k<3;k++){
            int days=BackupSchedule.days(this,k);
            long last=BackupSchedule.last(this,k);
            exportTimes[k].setText(BackupSchedule.status(this,k,now));
            boolean warn=last>now||BackupSchedule.stale(last,days,now)||BackupSchedule.due(this,k,now);
            exportTimes[k].setTextColor(R03PrivatePageUi.tone(SettingsActivity.this,warn?UiKit.GOLD:UiKit.TEAL));
            for(int j=0;j<4;j++)if(BackupSchedule.PERIODS[j]==days){
                periodButtons[k].setText(getString(R.string.nx_period,BackupSchedule.OPTIONS[j]));
                periodButtons[k].setContentDescription("یادآوری "+BACKUP_TYPES[k]+"، "+BackupSchedule.OPTIONS[j]);
            }
        }
        boolean enabled=BackupSchedule.enabled(this);
        boolean blocked=enabled&&!BackupSchedule.allowed(this);
        backupPermission.setVisibility(blocked?View.VISIBLE:View.GONE);
        String note="فقط خروجی‌های موفق از نسخه ۲۵۹ روی این گوشی ثبت می‌شوند. پشتیبان‌گیری دستی است. وقتی یادآوری خاموش است، پس از ۷ روز فقط همین‌جا هشدار می‌بینی.";
        if(enabled)note+="\nبرای همه بخش‌ها حداکثر یک اعلان در ۲۴ ساعت، بین ساعت ۹ تا ۲۱ ارسال می‌شود. ممکن است اندروید آن را به تأخیر بیندازد.";
        if(blocked)note+="\nمجوز اعلان غیرفعال است.";
        if(enabled&&!BackupSchedule.sync(this))note+="\nزمان‌بندی انجام نشد. دوباره وارد تنظیمات شو.";
        reminderHint.setText(note);
    }
    private void exportFinished(int kind){
        BackupSchedule.saved(this,kind,System.currentTimeMillis());
        BackupSchedule.clearIfDone(this);
        refreshBackupSchedule();
    }
    private boolean isHealthRequest(int r){return r>=CHECK_BASE&&r<CHECK_BASE+3;}
    private void checkStatus(int kind,String message,int color){
        lastChecks[kind]=message;checkColors[kind]=color;
        if(checkLabels[kind]!=null){
            checkLabels[kind].setText(message);checkLabels[kind].setTextColor(R03PrivatePageUi.tone(SettingsActivity.this,color));
        }
    }
    private LinearLayout backupCenter(){
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.addView(UiKit.muted(this,"هر بخش فایل جداگانه دارد. نتیجه فقط برای آخرین فایل بررسی‌شده در این صفحه است. بررسی فایل چیزی را بازیابی نمی‌کند."),UiKit.matchWrap(this,6,8));
        reminderHint=UiKit.muted(this,"");
        panel.addView(reminderHint,UiKit.matchWrap(this,4,6));
        backupPermission=UiKit.secondaryButton(this,"تنظیم مجوز اعلان در اندروید");
        backupPermission.setOnClickListener(v->notificationOptions());
        panel.addView(backupPermission,UiKit.matchWrap(this,0,6));
        String[] hints={"از نسخه ۲۶۶، چیدمان، قالب دستی و زمان‌بندی صفحه اصلی هم در پشتیبان عمومی ذخیره می‌شوند. بازیابی اطلاعات عمومی را جایگزین می‌کند.",
            "بعد از اطلاعات عمومی، عکس‌های فاکتورها را برگردان.",
            "گذرواژه فایل صندوق را لازم داری. بازیابی کل صندوق را جایگزین می‌کند."};
        for(int i=0;i<3;i++){
            final int kind=i;
            LinearLayout card=UiKit.colorfulCardLayout(this,new int[]{3,5,6}[i]);
            card.addView(UiKit.sectionTitle(this,BACKUP_TYPES[i]));
            card.addView(UiKit.muted(this,hints[i]),UiKit.matchWrap(this,4,6));
            if(kind==BackupHealth.GENERAL){
                OccasionStore.Scan annual=OccasionStore.scan(this);
                if(annual.unreadable||annual.hidden>0)card.addView(UiKit.muted(this,
                    "مناسبت‌های ناسازگار دست‌نخورده حفظ شده‌اند. می‌توانید فایل حفظ داده بسازید، اما بازیابی کامل آن فعلاً ممکن نیست."),UiKit.matchWrap(this,4,6));
            }
            TextView age=exportTimes[i]=UiKit.muted(this,"");
            age.setSaveEnabled(false);
            card.addView(age,UiKit.matchWrap(this,4,6));
            Button interval=periodButtons[i]=UiKit.secondaryButton(this,"یادآوری");
            interval.setOnClickListener(v->chooseInterval(kind));
            card.addView(interval,UiKit.matchWrap(this,0,8));
            TextView label=checkLabels[i]=UiKit.muted(this,"هنوز فایلی بررسی نشده");
            label.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            label.setSaveEnabled(false);
            if(lastChecks[i]!=null)checkStatus(i,lastChecks[i],checkColors[i]);
            card.addView(label,UiKit.matchWrap(this,0,8));
            Button inspect=UiKit.primaryButton(this,kind==BackupHealth.GENERAL?"مقایسه با اطلاعات فعلی":"بررسی سلامت فایل");
            inspect.setContentDescription(kind==BackupHealth.GENERAL?"مقایسه پشتیبان عمومی با اطلاعات فعلی":"بررسی سلامت فایل "+BACKUP_TYPES[i]);
            inspect.setOnClickListener(v->{
                if(!hubReady())return;
                Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                startBackupPicker(picker,CHECK_BASE+kind);
            });
            card.addView(inspect);
            LinearLayout actions=new LinearLayout(this);
            for(int j=0;j<2;j++){
                final boolean export=j==0;
                String title=export?"ساخت پشتیبان":kind==BackupHealth.GENERAL?"بازیابی کامل":"بازیابی";
                Button b=UiKit.secondaryButton(this,title);b.setTextSize(13);
                b.setContentDescription(title+" "+BACKUP_TYPES[i]);
                b.setOnClickListener(v->{
                    if(!hubReady())return;
                    if(kind==BackupHealth.PHOTOS)photoAction(export?1:2);
                    else if(kind==BackupHealth.VAULT)askVaultPassword(export);
                    else if(export)askGeneralExport();
                    else startBackupPicker(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),REQ_IMPORT);
                });
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
                if(j==1)lp.setMarginStart(UiKit.dp(this,6));
                actions.addView(b,lp);
            }
            card.addView(actions,UiKit.matchWrap(this,6,0));
            if(kind==BackupHealth.GENERAL){
                Button select=UiKit.secondaryButton(this,"بازیابی فقط صفحه اصلی");
                select.setOnClickListener(v->{
                    if(hubReady())startBackupPicker(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),REQ_HOME_ONLY);
                });
                card.addView(select,UiKit.matchWrap(this,6,0));
                undoHome=UiKit.secondaryButton(this,"بازگشت به قبل از بازیابی");
                undoHome.setSingleLine(false);undoHome.setMaxLines(4);
                undoHome.setOnClickListener(v->{
                    if(!hubReady())return;
                    boolean done=HomeUndo.apply(this,SecurityGate.token());
                    updateUndoHome();
                    Toast.makeText(this,done?"تنظیمات قبلی صفحه اصلی برگشت.":"بازگشت انجام نشد. تنظیمات یا وضعیت ورود تغییر کرده است.",Toast.LENGTH_LONG).show();
                });
                card.addView(undoHome,UiKit.matchWrap(this,6,0));
                updateUndoHome();
                card.addView(UiKit.muted(this,"از پشتیبان عمومی رمزگذاری‌شده نسخه ۲۶۶ به بعد، فقط موارد انتخابی را برگردان. امور مالی و یادآورها تغییر نمی‌کنند."),UiKit.matchWrap(this,4,6));
            }
            if(i==BackupHealth.PHOTOS){
                Button original=UiKit.secondaryButton(this,"اتصال عکس‌های اصلی از گالری");
                original.setOnClickListener(v->{if(hubReady())photoAction(0);});
                card.addView(original,UiKit.matchWrap(this,6,0));
            }
            panel.addView(card,UiKit.matchWrap(this,0,10));
        }
        return panel;
    }
    private boolean hubReady(){
        if(checkingBackup||photoBusy){
            Toast.makeText(this,"تا پایان عملیات جاری صبر کن.",Toast.LENGTH_SHORT).show();return false;
        }
        return backupAuthorized();
    }
    private void askCheckPassword(int kind,Uri file,long token){
        if(!"content".equals(file.getScheme())||!SecurityGate.matches(token))return;
        int epoch=++transferEpoch;
        EditText pass=backupPasswordField("گذرواژه فایل");
        pass.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        android.app.AlertDialog d=R03PlannerUi.plannerDialog(SettingsActivity.this)
            .setTitle("بررسی "+BACKUP_TYPES[kind])
            .setMessage(kind==BackupHealth.GENERAL?"مقایسه فقط خواندنی است. اگر پشتیبان قدیمی بدون رمز است، گذرواژه را خالی بگذار؛ هیچ اطلاعاتی بازیابی نمی‌شود.":"فایل رمزگذاری‌شده را بدون جایگزینی اطلاعات بررسی می‌کنیم. تا پایان در این صفحه بمان.")
            .setView(pass).setNegativeButton("انصراف",null)
            .setPositiveButton("بررسی",(dialog,which)->{
                if(!transferActive(token,epoch)||!hubReady())return;
                String password=pass.getText().toString();pass.setText("");
                checkingBackup=true;
                checkStatus(kind,"در حال بررسی فایل…",UiKit.GOLD);
                new Thread(()->{
                    String detail=null;
                    BackupComparison.Result comparison=null;
                    try{
                        if(kind==BackupHealth.GENERAL){
                            comparison=BackupComparison.compare(this,readBackup(file),password,token);
                            detail=comparison.summary;
                        }else if(kind==BackupHealth.PHOTOS){
                            try(java.io.InputStream in=getContentResolver().openInputStream(file)){
                                detail=BackupHealth.check(this,kind,null,in,password,token);
                            }
                        }else detail=BackupHealth.check(this,kind,readBackup(file),null,password,token);
                    }catch(Exception ignored){}
                    String checked=detail;
                    final BackupComparison.Result compared=comparison;
                    runOnUiThread(()->{
                        checkingBackup=false;
                        if(isDestroyed()||isFinishing()){if(compared!=null)compared.discard();return;}
                        if(!transferActive(token,epoch)){
                            if(compared!=null)compared.discard();
                            checkStatus(kind,"بررسی متوقف شد. فایل را دوباره انتخاب کن.",UiKit.GOLD);return;
                        }
                        String time=android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date());
                        String result=checked==null?"تأیید نشد • نوع فایل، گذرواژه و کامل بودن فایل را بررسی کن.":"خواندن و بررسی موفق • "+checked;
                        checkStatus(kind,time+"  ·  "+result,checked==null||(compared!=null&&compared.annualRestoreBlocked)?UiKit.RED:UiKit.TEAL);
                        if(compared!=null){
                            final boolean[] handed={false};
                            android.app.AlertDialog.Builder builder=R03PlannerUi.plannerDialog(SettingsActivity.this)
                                .setTitle("مقایسه پشتیبان با مقصد")
                                .setMessage(compared.detail+"\n\n"+compared.summary)
                                .setPositiveButton("بستن",null);
                            if(compared.reminders.count()>0)builder.setNeutralButton("افزودن یادآورهای غایب",(reportDialog,choice)->{
                                if(!transferActive(token,epoch)||!hubReady()){compared.discard();return;}
                                handed[0]=true;
                                android.app.AlertDialog recovery=R03PlannerUi.plannerDialog(SettingsActivity.this)
                                    .setTitle("افزودن بدون جایگزینی")
                                    .setMessage((compared.reminders.plaintext?"فایل قدیمی بدون رمز است؛ فقط داده‌های یادآور بررسی شده‌اند.\n":"")+
                                        "فقط "+compared.reminders.count()+" یادآور عادی غایب به حالت متوقف اضافه می‌شوند. رکوردهای فعلی، مناسبت‌های سالانه، رمز، تنظیمات و اعلان‌ها دست نخورده می‌مانند. پس از بررسی می‌توانی هر یادآور را جداگانه فعال کنی.")
                                    .setNegativeButton("انصراف",null).setPositiveButton("افزودن به حالت متوقف",(x,y)->{
                                        if(!transferActive(token,epoch)||!backupAuthorized())return;
                                        int n=compared.reminders.apply(this);
                                        Toast.makeText(this,n>=0?n+" یادآور متوقف اضافه شد. هیچ رکوردی جایگزین نشد.":"اطلاعات مقصد تغییر کرده یا بازیابی تأیید نشد؛ دوباره مقایسه کن.",Toast.LENGTH_LONG).show();
                                    }).create();
                                recovery.setOnDismissListener(x->{compared.discard();if(transferDialog==x)transferDialog=null;});
                                showTransfer(recovery);
                            });
                            if(compared.ledger.partyCount()+compared.ledger.entryCount()>0)builder.setNegativeButton("افزودن دفتر حساب",(ledgerDialog,choice)->{
                                if(!transferActive(token,epoch)||!hubReady()){compared.discard();return;}
                                handed[0]=true;
                                android.app.AlertDialog ledgerRecovery=R03PlannerUi.plannerDialog(SettingsActivity.this)
                                    .setTitle("افزودن به دفتر بدهی و طلب")
                                    .setMessage((compared.ledger.plaintext?"فایل قدیمی بدون رمز است؛ اصالت فایل تأیید نشده.\n":"")+
                                        "فقط "+compared.ledger.partyCount()+" طرف حساب و "+compared.ledger.entryCount()+" تراکنش غایبِ سازگار به دفتر قدیمی اضافه می‌شوند. مبلغ به تومان و نوع بدهی/طلب/دریافت/پرداخت بدون تبدیل حفظ می‌شود. هیچ پرداختی انجام نمی‌شود و دفتر درآمد و هزینه، یادآورها و اطلاعات فعلی جایگزین نمی‌شوند.")
                                    .setNegativeButton("انصراف",null).setPositiveButton("افزودن بدون جایگزینی",(x,y)->{
                                        if(!transferActive(token,epoch)||!backupAuthorized())return;
                                        int n=compared.ledger.apply(this);
                                        Toast.makeText(this,n>=0?n+" رکورد دفتر بدهی و طلب اضافه شد. هیچ رکوردی جایگزین نشد.":"اطلاعات مقصد تغییر کرده یا بازیابی تأیید نشد؛ دوباره مقایسه کن.",Toast.LENGTH_LONG).show();
                                    }).create();
                                ledgerRecovery.setOnDismissListener(x->{compared.discard();if(transferDialog==x)transferDialog=null;});
                                showTransfer(ledgerRecovery);
                            });
                            Button archiveButton=null;
                            if(compared.medicineArchive.count()>0){
                                // A native AlertDialog measures the message and custom panels separately.
                                // A long comparison can consume all the available height before custom controls.
                                // Use one bounded, scrollable report and keep the archive action outside its scroll.
                                builder.setMessage(null);
                                LinearLayout panel=new LinearLayout(builder.getContext());panel.setOrientation(LinearLayout.VERTICAL);
                                panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                                panel.setPadding(UiKit.dp(this,16),UiKit.dp(this,6),UiKit.dp(this,16),0);
                                TextView eligible=new TextView(builder.getContext());
                                eligible.setText("قابل افزودن فقط به آرشیو تاریخی: "+compared.medicineArchive.count()+" رکورد");
                                eligible.setTextSize(15);eligible.setGravity(Gravity.START);
                                panel.addView(eligible,new LinearLayout.LayoutParams(-1,-2));
                                ScrollView reportScroll=new ScrollView(builder.getContext());
                                reportScroll.setTag("nexa_backup_compare_scroll");reportScroll.setFillViewport(false);
                                TextView reportText=new TextView(builder.getContext());
                                reportText.setTag("nexa_backup_compare_text");
                                reportText.setText(compared.detail+"\n\n"+compared.summary);
                                reportText.setTextSize(14);reportText.setGravity(Gravity.START);
                                reportText.setPadding(0,UiKit.dp(this,8),0,UiKit.dp(this,8));
                                reportScroll.addView(reportText,new ScrollView.LayoutParams(-1,-2));
                                int reportHeight=Math.min(UiKit.dp(this,300),getResources().getDisplayMetrics().heightPixels/3);
                                panel.addView(reportScroll,new LinearLayout.LayoutParams(-1,reportHeight));
                                archiveButton=UiKit.secondaryButton(this,"افزودن به آرشیو تاریخی دارو");
                                archiveButton.setContentDescription("افزودن به آرشیو تاریخی دارو");
                                panel.addView(archiveButton,UiKit.matchWrap(this));builder.setView(panel);
                            }
                            android.app.AlertDialog report=builder.create();
                            if(archiveButton!=null)archiveButton.setOnClickListener(v->{
                                if(!transferActive(token,epoch)||!hubReady()){report.dismiss();return;}
                                handed[0]=true;report.dismiss();
                                android.app.AlertDialog archiveRecovery=R03PlannerUi.plannerDialog(SettingsActivity.this)
                                    .setTitle("افزودن فقط به آرشیو تاریخی")
                                    .setMessage((compared.medicineArchive.plaintext?"فایل قدیمی بدون رمز است؛ اصالت فایل تأیید نشده.\n":"")+
                                        "فقط "+compared.medicineArchive.count()+" سابقهٔ گذشته به آرشیو جداگانه اضافه می‌شوند. هیچ دارو، نسخه، پزشک، نوبت، سابقهٔ فعال، آمار، اعلان یا یادآوری تغییر نمی‌کند.\n"+
                                        "آرشیو، ثبت‌های تاریخی فایل است؛ نه اثبات مصرف دارو و نه توصیهٔ درمانی. رکورد قبلی حذف یا جایگزین نمی‌شود. پس از بررسی خودت تأیید کن.")
                                    .setNegativeButton("انصراف",null).setPositiveButton("افزودن فقط به آرشیو",(x,y)->{
                                        if(!transferActive(token,epoch)||!backupAuthorized())return;
                                        int n=compared.medicineArchive.apply(this);
                                        Toast.makeText(this,n>=0?n+" سابقهٔ تاریخی به آرشیو اضافه شد؛ دادهٔ فعال دست‌نخورده است.":"اطلاعات مقصد تغییر کرده یا بازیابی تأیید نشد؛ دوباره مقایسه کن.",Toast.LENGTH_LONG).show();
                                    }).create();
                                archiveRecovery.setOnDismissListener(x->{compared.discard();if(transferDialog==x)transferDialog=null;});
                                showTransfer(archiveRecovery);
                            });
                            report.setOnDismissListener(x->{if(!handed[0])compared.discard();if(transferDialog==x)transferDialog=null;});
                            showTransfer(report);
                        }else Toast.makeText(this,BACKUP_TYPES[kind]+" • "+result,Toast.LENGTH_LONG).show();
                    });
                },"NexaBackupCheck").start();
            }).create();
        d.setOnDismissListener(x->{pass.setText("");if(transferDialog==x)transferDialog=null;});
        showTransfer(d);
    }
    private void photoOptions(){
        if(!backupAuthorized()||photoBusy)return;
        R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("تصاویر فاکتور خرید")
            .setItems(new String[]{"اتصال عکس‌های اصلی پس از بازیابی عمومی","ساخت پشتیبان رمزگذاری‌شده تصاویر","بازیابی تصاویر از فایل رمزگذاری‌شده"},(dialog,index)->{
                photoAction(index);
            }).show();
    }
    private void photoAction(int index){
                if(!backupAuthorized()||photoBusy)return;
                if(index==0){
                    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startBackupPicker(i,PHOTO_ORIGINAL);return;
                }
                boolean export=index==1;
                EditText pass=backupPasswordField("گذرواژه تصاویر، حداقل ۱۲ نویسه");
                EditText repeat=backupPasswordField("تکرار گذرواژه");
                LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.addView(pass);if(export)box.addView(repeat);
                long token=SecurityGate.token();
                showTransfer(R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle(export?"خروجی تصاویر":"ورود تصاویر")
                    .setMessage(export?"تا ۲۰۰ تصویر و در مجموع ۲۵۶ مگابایت. فایل جدید بساز و تا پایان، صفحه را باز نگه دار.":"ابتدا پشتیبان عمومی را بازیابی کن. فقط پیوست‌های گمشده با شناسه و اثر انگشت مطابق متصل می‌شوند.")
                    .setView(box).setNegativeButton("انصراف",null).setPositiveButton("انتخاب فایل",(d,w)->{
                        if(!SecurityGate.matches(token))return;
                        String password=pass.getText().toString();
                        if(password.length()<12||(export&&!password.equals(repeat.getText().toString()))){
                            Toast.makeText(this,"طول یا تکرار گذرواژه را بررسی کن.",Toast.LENGTH_LONG).show();return;
                        }
                        pendingVaultPassword=password;
                        Intent i=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(export?"application/octet-stream":"*/*");
                        if(export)i.putExtra(Intent.EXTRA_TITLE,"Nexa-"+System.currentTimeMillis()+".nexamedia");
                        startBackupPicker(i,export?PHOTO_OUT:PHOTO_IN);
                    }).create());
    }
    private void photoResult(int request,Intent data,long token){
        String password=pendingVaultPassword;pendingVaultPassword="";
        if(photoBusy||!SecurityGate.matches(token))return;
        java.util.List<Uri> paths=new java.util.ArrayList<>();
        if(request==PHOTO_ORIGINAL&&data.getClipData()!=null){
            android.content.ClipData clip=data.getClipData();
            if(clip.getItemCount()>ReceiptMedia.MAX){Toast.makeText(this,"حداکثر ۲۰۰ تصویر انتخاب کن.",Toast.LENGTH_LONG).show();return;}
            for(int i=0;i<clip.getItemCount();i++)paths.add(clip.getItemAt(i).getUri());
        }else paths.add(data.getData());
        photoBusy=true;
        Toast.makeText(this,"در حال بررسی تصاویر، صفحه را باز نگه دار.",Toast.LENGTH_LONG).show();
        new Thread(()->{
            int count=0,skipped=0;
            for(Uri path:paths){
                try{
                    if(path==null||!"content".equals(path.getScheme())||!SecurityGate.matches(token))throw new java.io.IOException();
                    if(request==PHOTO_OUT){
                        try(java.io.OutputStream out=getContentResolver().openOutputStream(path,"wt")){
                            if(out==null)throw new java.io.IOException();
                            count=ReceiptMedia.exportPhotos(this,out,password,token);
                        }
                        if(count>0)BackupSchedule.saved(this,BackupHealth.PHOTOS,System.currentTimeMillis());
                    }else try(java.io.InputStream in=getContentResolver().openInputStream(path)){
                        if(in==null)throw new java.io.IOException();
                        int added=request==PHOTO_IN?ReceiptMedia.restore(this,in,password,token):ReceiptMedia.original(this,in,token);
                        count+=added;if(added==0)skipped++;
                    }
                }catch(Exception e){skipped++;}
            }
            String result=request==PHOTO_OUT?(skipped==0?"پشتیبان تصاویر ساخته شد. تعداد "+count:"خروجی کامل نشد. از فایل ناقص استفاده نکن."):
                "اتصال تأییدشده به فاکتورها "+count+"، فایل‌های بدون تغییر یا ناموفق "+skipped;
            runOnUiThread(()->{photoBusy=false;BackupSchedule.clearIfDone(this);if(!isDestroyed()&&!isFinishing())refreshBackupSchedule();if(!isDestroyed()&&!isFinishing())Toast.makeText(this,result,Toast.LENGTH_LONG).show();});
        },"NexaPhotoTransfer").start();
    }
    private void reviewVault(String raw,String pass,long token){
        int epoch=++transferEpoch;
        new Thread(()->{
            try{
                VaultBackupUtil.Review review=new VaultBackupUtil.Review(this,raw,pass,token);
                runOnUiThread(()->{
                    if(!transferActive(token,epoch))return;
                    showTransfer(R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("تأیید انتقال صندوق امن")
                        .setMessage("تعداد فعلی "+review.current+"، تعداد ورودی "+review.incoming+"\nتمام صندوق فعلی جایگزین می‌شود. ابتدا پشتیبان جداگانه بگیر.")
                        .setNegativeButton("انصراف",null).setPositiveButton("تأیید جایگزینی",(d,w)->{
                            if(!transferActive(token,epoch)||!backupAuthorized())return;
                            new Thread(()->{
                                boolean ok=review.apply(this,pass);
                                runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())Toast.makeText(this,ok?"صندوق منتقل و همه ورودی‌ها بررسی شدند.":"انتقال تأیید نشد. فایل و وضعیت مقصد را بررسی کن.",Toast.LENGTH_LONG).show();});
                            },"NexaVaultCommit").start();
                        }).create());
                });
            }catch(Exception e){runOnUiThread(()->{if(transferActive(token,epoch))Toast.makeText(this,"صندوق خالی، فایل ناسازگار یا گذرواژه نادرست است.",Toast.LENGTH_LONG).show();});}
        },"NexaVaultReview").start();
    }
    private void askGeneralExport(){
        if(!backupAuthorized())return;
        final long token=SecurityGate.token();
        LinearLayout box=UiKit.dialogPanel(this);EditText first=backupPasswordField("گذرواژه حداقل ۱۲ کاراکتر"),second=backupPasswordField("تکرار گذرواژه");box.addView(first);box.addView(second);
        R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("پشتیبان رمزگذاری‌شده نکسا")
            .setMessage("گذرواژه را در جای امن نگه دارید؛ بدون آن بازیابی ممکن نیست. این فایل شامل Vault، رمز ورود و تصاویر نیست.").setView(box)
            .setPositiveButton("ادامه",(d,w)->{if(!SecurityGate.matches(token)||!backupAuthorized())return;
                String pass=first.getText().toString();if(pass.length()<PortableBackupUtil.MIN_PASSWORD||!pass.equals(second.getText().toString())){Toast.makeText(this,"گذرواژه حداقل ۱۲ کاراکتر و تکرار آن باید یکسان باشد.",Toast.LENGTH_LONG).show();return;}
                pendingVaultPassword=pass;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"Nexa_Backup_"+VersionUtil.name(this)+".nexabackup");startBackupPicker(i,REQ_EXPORT);
            }).setNegativeButton("انصراف",null).show();
    }
    private int transferEpoch;
    private android.app.AlertDialog transferDialog;
    private boolean isPilot(){return "com.example.silenttimer.pilot".equals(getPackageName());}
    private boolean transferActive(long token,int epoch){
        return epoch==transferEpoch&&!isFinishing()&&!isDestroyed()&&SecurityGate.matches(token);
    }
    private void showTransfer(android.app.AlertDialog d){
        transferDialog=d;
        NexaQaCapturePolicy.protect(d.getWindow());
        d.show();
    }
    private void previewHome(Uri uri,long token){
        int epoch=++transferEpoch;
        EditText password=backupPasswordField("گذرواژه پشتیبان عمومی");
        android.app.AlertDialog prompt=R03PlannerUi.plannerDialog(SettingsActivity.this)
            .setTitle("بازیابی فقط صفحه اصلی").setMessage("ابتدا فایل بررسی می‌شود. سپس موارد دلخواه را انتخاب کن.")
            .setView(password).setNegativeButton("انصراف",null)
            .setPositiveButton("بررسی فایل",(d,w)->{
                if(!transferActive(token,epoch)||!hubReady())return;
                String pass=password.getText().toString();password.setText("");
                checkingBackup=true;
                Toast.makeText(this,"در حال بررسی فایل…",Toast.LENGTH_SHORT).show();
                new Thread(()->{
                    try{
                        HomeRestore plan=HomeRestore.review(this,readBackup(uri),pass,token);
                        runOnUiThread(()->{
                            checkingBackup=false;
                            if(!transferActive(token,epoch)){plan.discard();return;}
                            chooseHome(plan,token,epoch);
                        });
                    }catch(Exception error){
                        String note=error instanceof HomeRestore.Missing?
                            "فایل تنظیمات صفحه اصلی ندارد. پشتیبان نسخه ۲۶۶ یا جدیدتر را انتخاب کن.":
                            "فایل یا گذرواژه تأیید نشد. اطلاعات تغییر نکرد.";
                        runOnUiThread(()->{checkingBackup=false;if(transferActive(token,epoch))Toast.makeText(this,note,Toast.LENGTH_LONG).show();});
                    }
                },"NexaHomePreview").start();
            }).create();
        prompt.setOnDismissListener(d->{password.setText("");if(transferDialog==d)transferDialog=null;});
        showTransfer(prompt);
    }
    private void chooseHome(HomeRestore plan,long token,int epoch){
        boolean[] selected=new boolean[3];
        android.app.AlertDialog dialog=R03PlannerUi.plannerDialog(SettingsActivity.this)
            .setTitle("کدام تنظیمات جایگزین شوند؟")
            .setMultiChoiceItems(plan.options,selected,(d,i,on)->selected[i]=on)
            .setNegativeButton("انصراف",null).setPositiveButton("بازیابی انتخاب‌ها",null).create();
        dialog.setOnDismissListener(d->{plan.discard();if(transferDialog==d)transferDialog=null;});
        showTransfer(dialog);
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            int mask=0;
            for(int i=0;i<selected.length;i++)if(selected[i])mask|=1<<i;
            if(mask==0){Toast.makeText(this,"حداقل یک گزینه را انتخاب کن.",Toast.LENGTH_SHORT).show();return;}
            if(!transferActive(token,epoch)||!backupAuthorized()){dialog.dismiss();return;}
            boolean done=plan.apply(this,mask);
            updateUndoHome();
            dialog.dismiss();
            Toast.makeText(this,done?"موارد انتخابی بازیابی شد. زمان‌بندی فعال می‌تواند قالب نمایش را تغییر دهد.":
                "بازیابی تأیید نشد. وضعیت تنظیمات را بررسی و فایل را دوباره انتخاب کن.",Toast.LENGTH_LONG).show();
        });
    }
    private void previewTransfer(String raw,long token,boolean encrypted,boolean pilot){
        int epoch=++transferEpoch;
        if(!encrypted){reviewTransferAsync(raw,null,token,epoch,pilot);return;}
        EditText password=backupPasswordField("گذرواژه پشتیبان عمومی");
        android.app.AlertDialog prompt=R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle("بررسی فایل نکسا")
            .setMessage("گذرواژه‌ای را وارد کن که موقع تهیه پشتیبان تعیین کردی. در این مرحله اطلاعات تغییر نمی‌کند.")
            .setView(password).setNegativeButton("انصراف",null).setPositiveButton("بررسی فایل",(d,w)->{
                if(!transferActive(token,epoch)||!hubReady())return;
                String pass=password.getText().toString();password.setText("");
                reviewTransferAsync(raw,pass,token,epoch,pilot);
            }).create();
        prompt.setOnDismissListener(d->{password.setText("");if(transferDialog==d)transferDialog=null;});
        showTransfer(prompt);
    }
    private void reviewTransferAsync(String raw,String password,long token,int epoch,boolean pilot){
        if(!transferActive(token,epoch)||!hubReady())return;
        checkingBackup=true;
        Toast.makeText(this,"در حال بررسی پشتیبان…",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            try{
                PilotTransfer plan=pilot?PilotTransfer.review(this,raw,password,token):PilotTransfer.reviewGeneral(this,raw,password,token);
                runOnUiThread(()->{
                    checkingBackup=false;
                    if(!transferActive(token,epoch)){plan.discard();return;}
                    android.app.AlertDialog confirm=R03PlannerUi.plannerDialog(SettingsActivity.this)
                        .setTitle("بررسی قبل از جایگزینی").setMessage(plan.summary)
                        .setNegativeButton("انصراف",null).setPositiveButton("تأیید جایگزینی",(x,y)->{
                            if(!transferActive(token,epoch)||!backupAuthorized())return;
                            if(!plan.apply(this)){
                                Toast.makeText(this,"بازیابی تأیید نشد. وضعیت مقصد را بررسی و فایل را دوباره انتخاب کن.",Toast.LENGTH_LONG).show();return;
                            }
                            ReminderScheduler.rescheduleAll(this);EmergencyCardManager.refresh(this);
                            SecurityGate.lock();Toast.makeText(this,"پشتیبان بازیابی شد؛ اطلاعات را بررسی کن.",Toast.LENGTH_LONG).show();recreate();
                        }).create();
                    confirm.setOnDismissListener(x->{plan.discard();if(transferDialog==x)transferDialog=null;});
                    showTransfer(confirm);
                });
            }catch(Exception ex){
                runOnUiThread(()->{checkingBackup=false;if(transferActive(token,epoch))Toast.makeText(this,ex instanceof AssetSaleHistory.RestoreConflict?"این فایل سابقهٔ فروش‌های ثبت‌شده را کامل ندارد؛ برای حفظ اطلاعات، بازیابی انجام نشد.":ex instanceof OccasionRawCodec.Invalid?"فایل دارای مناسبت سالانهٔ ناسازگار یا شناسهٔ مبهم است؛ بازیابی انجام نشد و اطلاعات فعلی حفظ شد.":"فایل خالی، ناسازگار یا گذرواژه نادرست است. اطلاعات تغییر نکرد.",Toast.LENGTH_LONG).show();});
            }
        },"NexaTransferPreview").start();
    }
    private void confirmGeneralRestore(String raw,long token)throws Exception{
        boolean encrypted=PortableBackupUtil.encrypted(raw);
        if(!SecurityGate.matches(token)||isFinishing()||!hubReady())return;
        boolean pilot=isPilot();
        if(pilot&&!encrypted){
            Toast.makeText(this,"از نکسا پشتیبان عمومی رمزگذاری‌شده بگیر و همان فایل را انتخاب کن.",Toast.LENGTH_LONG).show();return;
        }
        // Both normal and Pilot restore review the exact decoded snapshot before replacement.
        previewTransfer(raw,token,encrypted,pilot);
    }
    private void askVaultPassword(boolean export){if(!backupAuthorized())return;EditText p=field(export?"گذرواژه Backup (حداقل ۸ کاراکتر)":"گذرواژه فایل Vault");p.setSaveEnabled(false);p.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);R03PlannerUi.plannerDialog(SettingsActivity.this).setTitle(export?"Backup رمزگذاری‌شده Vault":"بازیابی Vault").setMessage(export?"این گذرواژه را فراموش نکن؛ بدون آن فایل قابل بازیابی نیست.":"Restore، محتوای فعلی Vault را جایگزین می‌کند.").setView(p).setPositiveButton("ادامه",(d,w)->{if(!backupAuthorized())return;String pass=p.getText().toString();if(pass.length()<8){Toast.makeText(this,"گذرواژه باید حداقل ۸ کاراکتر باشد.",Toast.LENGTH_LONG).show();return;}pendingVaultPassword=pass;if(export){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"Nexa_Vault_"+VersionUtil.name(this)+".nexavault");startBackupPicker(i,REQ_VAULT_EXPORT);}else{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startBackupPicker(i,REQ_VAULT_IMPORT);}}).setNegativeButton("انصراف",null).show();}
    private EditText field(String h){return UiKit.styleField(this,new EditText(this),h);}
    private TextView status(String x){TextView t=UiKit.muted(this,x);t.setTextSize(14);return t;}
    private String pfx(boolean x){return x?"✓  ":"○  ";}
    private boolean hasTelephony(){return getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);}
    private boolean runtimeReady(){return (!hasTelephony()||(checkSelfPermission(Manifest.permission.READ_PHONE_STATE)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED))&&checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED&&(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);}
    private boolean screening(){if(!hasTelephony()||Build.VERSION.SDK_INT<29)return true;RoleManager rm=getSystemService(RoleManager.class);return rm==null||!rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)||rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);}
    private void refreshStatuses(){updateUndoHome();if(inbox!=null&&inbox.panel.getVisibility()==View.VISIBLE)inbox.refresh();refreshBackupSchedule();if(overlayStatus==null)return;NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);PowerManager pm=(PowerManager)getSystemService(Context.POWER_SERVICE);AlarmManager am=(AlarmManager)getSystemService(Context.ALARM_SERVICE);boolean o=Settings.canDrawOverlays(this),d=nm.isNotificationPolicyAccessGranted(),r=runtimeReady(),s=screening(),exact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms(),full=Build.VERSION.SDK_INT<34||nm.canUseFullScreenIntent(),bat=pm.isIgnoringBatteryOptimizations(getPackageName());overlayStatus.setText(pfx(o)+"نمایش روی برنامه‌ها");dndStatus.setText(pfx(d)+"کنترل Silent / Vibrate");phoneStatus.setText(pfx(r)+(hasTelephony()?"تماس، مخاطبین، پیامک و اعلان‌ها":"مخاطبین و اعلان‌ها؛ تلفن پشتیبانی نمی‌شود"));screeningStatus.setText(pfx(s)+(hasTelephony()?"Call Screening تماس‌های مجاز":"Call Screening (بدون سخت‌افزار تلفن)"));exactAlarmStatus.setText(pfx(exact)+"آلارم دقیق");fullScreenStatus.setText(pfx(full)+"نمایش تمام‌صفحه هشدار روی Lock Screen");batteryStatus.setText(pfx(bat)+"فعالیت پس‌زمینه بدون محدودیت");if(biometricSetupStatus!=null)biometricSetupStatus.setText(BiometricSetupStatus.label(this));setupButton.setText(o&&d&&r&&s&&exact&&full&&bat?"همه دسترسی‌ها آماده‌اند ✓":"شروع راه‌اندازی کامل");}
    private boolean stepGranted(int s){if(s==1)return Settings.canDrawOverlays(this);if(s==2)return ((NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE)).isNotificationPolicyAccessGranted();if(s==3)return Build.VERSION.SDK_INT<31||((AlarmManager)getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms();if(s==4)return Build.VERSION.SDK_INT<34||((NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE)).canUseFullScreenIntent();if(s==5)return ((PowerManager)getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());return true;}
    private void continueSetup(){if(isFinishing()||(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()))return;refreshStatuses();if(!Settings.canDrawOverlays(this)){waitingSpecialStep=1;startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));return;}NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);if(!nm.isNotificationPolicyAccessGranted()){waitingSpecialStep=2;startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));return;}ArrayList<String> rt=new ArrayList<>();if(hasTelephony()&&checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)rt.add(Manifest.permission.READ_PHONE_STATE);if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)rt.add(Manifest.permission.READ_CONTACTS);if(hasTelephony()&&checkSelfPermission(Manifest.permission.RECEIVE_SMS)!=PackageManager.PERMISSION_GRANTED)rt.add(Manifest.permission.RECEIVE_SMS);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)rt.add(Manifest.permission.POST_NOTIFICATIONS);if(!rt.isEmpty()){requestPermissions(rt.toArray(new String[0]),REQ_RUNTIME);return;}if(Build.VERSION.SDK_INT>=29&&!screening()){RoleManager rm=getSystemService(RoleManager.class);startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),REQ_CALL_SCREENING);return;}AlarmManager am=(AlarmManager)getSystemService(Context.ALARM_SERVICE);if(Build.VERSION.SDK_INT>=31&&!am.canScheduleExactAlarms()){waitingSpecialStep=3;try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){setupInProgress=false;}return;}if(Build.VERSION.SDK_INT>=34&&!nm.canUseFullScreenIntent()){waitingSpecialStep=4;try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));}catch(Exception e){setupInProgress=false;}return;}PowerManager pm=(PowerManager)getSystemService(Context.POWER_SERVICE);if(!pm.isIgnoringBatteryOptimizations(getPackageName())){waitingSpecialStep=5;try{startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));}catch(Exception e){startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}return;}setupInProgress=false;AppPrefs.setSetupCompleted(this,true);ReminderScheduler.rescheduleAll(this);Intent mon=new Intent(this,SilentTimerService.class);mon.setAction(SilentTimerService.ACTION_MONITOR);try{if(Build.VERSION.SDK_INT>=26)startForegroundService(mon);else startService(mon);}catch(Exception ignored){}refreshStatuses();Toast.makeText(this,"راه‌اندازی Nexa کامل شد.",Toast.LENGTH_LONG).show();showOptionalBiometricSetup();}
    private void showOptionalBiometricSetup(){
        if(NexaStore.biometricEnabled(this)&&BiometricSetupStatus.available(this)){if(autoFirstRunSetup)handler.postDelayed(this::finish,700);return;}
        android.app.AlertDialog.Builder d=R03PlannerUi.plannerDialog(this).setTitle("اثر انگشت (اختیاری)")
            .setMessage(BiometricSetupStatus.label(this)+"\nفعال‌سازی فقط از صفحه امنیت خود برنامه انجام می‌شود. هیچ مجوز یا تنظیمی به صورت خودکار عوض نمی‌شود.")
            .setNegativeButton("بعداً",(dialog,which)->{if(autoFirstRunSetup)finish();})
            .setOnCancelListener(dialog->{if(autoFirstRunSetup)finish();});
        if(BiometricSetupStatus.canOffer(this))d.setPositiveButton("ورود به امنیت نکسا",(dialog,which)->{
            if(isFinishing()||(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()))return;
            startActivity(new Intent(this,SecurityActivity.class));if(autoFirstRunSetup)finish();
        });
        d.show();
    }
    @Override public void onRequestPermissionsResult(int r,String[]p,int[]g){super.onRequestPermissionsResult(r,p,g);if(r!=REQ_RUNTIME)return;for(int x:g)if(x!=PackageManager.PERMISSION_GRANTED){setupInProgress=false;Toast.makeText(this,"برای ادامه، دسترسی‌های این مرحله باید تأیید شوند.",Toast.LENGTH_LONG).show();return;}handler.postDelayed(this::continueSetup,250);}
    @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);
        if(r!=REQ_UNLOCK&&NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()){pendingVaultPassword="";pendingBackupToken=0;pendingBackupRequest=0;finish();return;}
        if(r==REQ_SOUND_DOCUMENT || r==REQ_SOUND_SYSTEM){
            if(result==RESULT_OK && data!=null){
                Uri uri=r==REQ_SOUND_DOCUMENT?data.getData():
                    (Uri)data.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                if(uri!=null){
                    if(r==REQ_SOUND_DOCUMENT){
                        try{getContentResolver().takePersistableUriPermission(uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);}
                        catch(SecurityException ignored){}
                    }
                    if(!AlarmSoundSelection.isSupportedUri(uri)){
                        Toast.makeText(this,"آدرس فایل صوتی معتبر نیست",Toast.LENGTH_LONG).show();
                    }else if(!AlarmSoundSelection.isReadable(this,uri)){
                        Toast.makeText(this,"فایل صوتی قابل خواندن نیست؛ انتخاب قبلی حفظ شد",Toast.LENGTH_LONG).show();
                    }else{
                        stopPreview();
                        AlarmSoundSelection.save(this,pendingSoundProfile,uri);
                        refreshSoundButton(pendingSoundProfile);
                        Toast.makeText(this,"صدای انتخاب‌شده ذخیره شد",Toast.LENGTH_SHORT).show();
                    }
                }
            }
            return;
        }
if(r==REQ_UNLOCK){awaitingSettingsUnlock=false;if(result==RESULT_OK&&SecurityGate.isUnlocked()){
            if(!verifiedSettings){verifiedSettings=true;openSettings();}}else finish();return;}
        if(r==REQ_SMS_CONTACT){if(result==RESULT_OK&&data!=null&&data.getData()!=null){
            try(android.database.Cursor cr=getContentResolver().query(data.getData(),new String[]{
                android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null)){
                if(cr!=null&&cr.moveToFirst()&&smsNumber!=null){
                    String entry=cr.getString(0)+"|"+cr.getString(1);
                    smsNumber.setText(smsNumber.getText().toString()+
                        (smsNumber.length()>0?";":"")+entry);
                }
            }catch(Exception ignored){}
        }return;}if(r==REQ_CALL_SCREENING){if(!screening()){setupInProgress=false;Toast.makeText(this,"Call Screening فعال نشد.",Toast.LENGTH_LONG).show();}else handler.postDelayed(this::continueSetup,250);return;}if(backupRequest(r)&&!consumeBackup(r)){Toast.makeText(this,"نشست پشتیبان‌گیری منقضی شده است.",Toast.LENGTH_LONG).show();return;}if(isHealthRequest(r)){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null)askCheckPassword(r-CHECK_BASE,data.getData(),SecurityGate.token());
            return;
        }
        if(result==RESULT_OK&&data!=null&&(r==PHOTO_OUT||r==PHOTO_IN||r==PHOTO_ORIGINAL)){photoResult(r,data,SecurityGate.token());return;}
        if(result!=RESULT_OK||data==null||data.getData()==null){
            if(backupRequest(r))pendingVaultPassword="";
            return;
        }
        if(r==REQ_HOME_ONLY){
            if("content".equals(data.getData().getScheme()))previewHome(data.getData(),SecurityGate.token());
            else Toast.makeText(this,"فایل را از انتخابگر اندروید باز کن.",Toast.LENGTH_LONG).show();
            return;
        }
        if(r==REQ_VAULT_EXPORT||r==REQ_VAULT_IMPORT){
            try{
                if(r==REQ_VAULT_EXPORT){
                    String raw=VaultBackupUtil.exportVault(this,pendingVaultPassword);
                    writeBackup(data.getData(),raw);
                    exportFinished(BackupHealth.VAULT);
                    Toast.makeText(this,"Backup رمزگذاری‌شده Vault ساخته شد.",Toast.LENGTH_LONG).show();
                }else{
                    reviewVault(readBackup(data.getData()),pendingVaultPassword,SecurityGate.token());
                }
            }catch(Exception e){Toast.makeText(this,"عملیات Vault انجام نشد.",Toast.LENGTH_LONG).show();}
            finally{pendingVaultPassword="";}
            return;
        }
        try{
            final long token=SecurityGate.token();
            if(r==REQ_EXPORT){
                String plain=NexaStore.exportJson(this);
                org.json.JSONObject annual=new org.json.JSONObject(plain).getJSONObject("annual_occasions");
                boolean restorable=!annual.has("items")||OccasionRawCodec.portableValid(annual.opt("items"));
                String raw=PortableBackupUtil.seal(plain,pendingVaultPassword);
                if(!SecurityGate.matches(token))return;
                writeBackup(data.getData(),raw);
                if(restorable){
                    exportFinished(BackupHealth.GENERAL);
                    Toast.makeText(this,"پشتیبان رمزگذاری‌شده ساخته شد.",Toast.LENGTH_SHORT).show();
                }else{
                    String warning="فایل رمزگذاری‌شدهٔ حفظ داده ساخته شد؛ مناسبت‌های ناسازگار در فایل محفوظ‌اند و بازیابی کامل فعلاً ممکن نیست.";
                    checkStatus(BackupHealth.GENERAL,warning,UiKit.RED);
                    R03PlannerUi.plannerDialog(this).setTitle("فایل حفظ داده، نه پشتیبان قابل بازیابی")
                        .setMessage(warning).setPositiveButton("متوجه شدم",null).show();
                }
            }else if(r==REQ_IMPORT){
                confirmGeneralRestore(readBackup(data.getData()),token);
            }
        }catch(Exception e){Toast.makeText(this,"خطا در فایل پشتیبان.",Toast.LENGTH_SHORT).show();}
        finally{pendingVaultPassword="";}
    }
    private String readBackup(android.net.Uri uri)throws Exception{
        try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new java.io.IOException("Backup unavailable");
            try(java.io.Reader reader=new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)){
                char[] buffer=new char[4096];StringBuilder out=new StringBuilder();int n;
                while((n=reader.read(buffer))!=-1){
                    if(out.length()+n>VaultBackupUtil.MAX_FILE_CHARS)throw new java.io.IOException("Backup too large");
                    out.append(buffer,0,n);
                }
                return out.toString();
            }
        }
    }
    private void writeBackup(android.net.Uri uri,String raw)throws Exception{
        try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
            if(out==null)throw new java.io.IOException("Backup unavailable");
            out.write(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));out.flush();
        }
    }
}
