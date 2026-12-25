package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class ReminderEditActivity extends Activity {
    private EditText title,note,doctorFile,doctorCenter,doctorPhone,doctorAddress;
    private AutoCompleteTextView doctorName;
    private Spinner category;
    private RepeatIntervalPicker recurrence;
    private Button dateTime;
    private LinearLayout doctorBox;
    private NexaStore.Reminder editing;
    private final List<String> categories=new ArrayList<>();
    private long whenMillis;
    private AlertEditor alerts;
    private static final int REQ_REMINDER_SYSTEM_SOUND=7251;
    private static final int REQ_REMINDER_AUDIO_FILE=7252;
    private String customSoundUri="";
    private Button customSoundButton;
    private MediaPlayer soundPreview;
    private final Handler audioHandler=new Handler(Looper.getMainLooper());
    private final Runnable stopPreviewRunnable=this::stopSoundPreview;

    @Override protected void onCreate(Bundle b){super.onCreate(b);UiKit.applyWindow(this);String id=getIntent().getStringExtra("edit_id");if(id!=null)editing=NexaStore.reminder(this,id);whenMillis=editing!=null?editing.whenMillis:System.currentTimeMillis()+60L*60L*1000L;build();}
    private EditText field(String hint){return UiKit.styleField(this,new EditText(this),hint);}

    private void build(){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackground(UiKit.screenBackground(this));LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(UiKit.dp(this,14),UiKit.dp(this,12),UiKit.dp(this,14),UiKit.dp(this,26));root.setBackground(UiKit.screenBackground(this));root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(root);
        root.addView(UiKit.header(this,editing==null?"یادآور جدید":"ویرایش یادآور",v->finish()),UiKit.matchWrap(this,0,4));
        root.addView(UiKit.muted(this,"جزئیات و زمان‌بندی یادآور را به‌سادگی تنظیم کن"),UiKit.matchWrap(this,0,14));
        LinearLayout card=NexaReminderUi.formSection(this,"📝 اطلاعات یادآور","عنوان، دسته‌بندی و توضیحات");root.addView(card);
        card.addView(UiKit.fieldLabel(this,"عنوان"));
        title=field("عنوان یادآور");card.addView(title,UiKit.matchWrap(this,0,8));
        for(String c : NexaStore.defaultReminderCategories()) categories.add(c); categories.addAll(NexaStore.customCategories(this));
        category=UiKit.styledSpinner(this);refreshCategory();
        card.addView(UiKit.fieldLabel(this,"دسته‌بندی"));
        card.addView(category,UiKit.matchWrap(this,0,5));Button categoriesBtn=UiKit.secondaryButton(this,"مدیریت دسته‌ها");categoriesBtn.setOnClickListener(v->showCategoryDirectory());card.addView(categoriesBtn,UiKit.matchWrap(this,0,8));

        doctorBox=new LinearLayout(this);doctorBox.setOrientation(LinearLayout.VERTICAL);doctorBox.setPadding(0,UiKit.dp(this,4),0,UiKit.dp(this,8));doctorBox.addView(UiKit.sectionTitle(this,"🩺 پزشک"));
        List<NexaStore.Doctor> docs=NexaStore.doctors(this);ArrayList<String> names=new ArrayList<>();for(NexaStore.Doctor d:docs)names.add(d.name);
        doctorName=new AutoCompleteTextView(this);UiKit.styleField(this,doctorName,"نام پزشک؛ انتخاب یا تایپ دستی");doctorName.setThreshold(1);doctorName.setAdapter(R03PlannerUi.plannerAdapter(this,android.R.layout.simple_dropdown_item_1line,names));
        doctorBox.addView(doctorName,UiKit.matchWrap(this,8,5));Button doctorsBtn=UiKit.secondaryButton(this,"پزشکان ذخیره‌شده");doctorBox.addView(doctorsBtn,UiKit.matchWrap(this,0,5));
        doctorFile=field("شماره پرونده");doctorCenter=field("نام مطب / مرکز درمانی");doctorPhone=field("شماره تماس مطب");doctorAddress=field("آدرس");doctorBox.addView(doctorFile,UiKit.matchWrap(this,0,5));doctorBox.addView(doctorCenter,UiKit.matchWrap(this,0,5));doctorBox.addView(doctorPhone,UiKit.matchWrap(this,0,5));doctorBox.addView(doctorAddress);
        doctorName.setOnItemClickListener((p,v,pos,id)->fillDoctor(doctorName.getText().toString()));doctorsBtn.setOnClickListener(v->showDoctorDirectory());doctorBox.setVisibility(View.GONE);card.addView(doctorBox);
        category.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){@Override public void onItemSelected(AdapterView<?>p,View v,int pos,long id){updateSpecialFields();}@Override public void onNothingSelected(AdapterView<?>p){}});

        card.addView(UiKit.fieldLabel(this,"یادداشت"));
        note=field("توضیحات / یادداشت");card.addView(note,UiKit.matchWrap(this,0,10));
        LinearLayout schedule=NexaReminderUi.formSection(this,"📆 زمان و تکرار","موعد، تکرار و اعلان‌ها");
        root.addView(schedule,UiKit.matchWrap(this,12,0));
        schedule.addView(UiKit.fieldLabel(this,"تاریخ و ساعت"));
        dateTime=UiKit.secondaryButton(this,"📅 "+PersianDateUtil.pretty(whenMillis));dateTime.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,whenMillis,"تاریخ و ساعت",ms->{whenMillis=ms;dateTime.setText("📅 "+PersianDateUtil.pretty(ms));}));schedule.addView(dateTime,UiKit.matchWrap(this,0,8));
        String spokenRule=editing==null?getIntent().getStringExtra("voice_repeat"):null;
        recurrence=new RepeatIntervalPicker(this,schedule,editing==null?(spokenRule==null?"none":spokenRule):editing.recurrence);
        alerts=new AlertEditor(this,schedule,editing==null?"0":editing.offsetsMinutes,editing==null?5:editing.repeatMinutes);
        // Shared reminder sound is selected once under Settings. Existing per-item
        // sound fields remain in storage for backward compatibility, but are not played.
        Button save=UiKit.primaryButton(this,"ذخیره یادآور");save.setOnClickListener(v->save());root.addView(save,UiKit.matchWrap(this,14,0));

        if(editing==null){String fromVoice=getIntent().getStringExtra("voice_title");if(fromVoice!=null)title.setText(fromVoice);}
        if(editing!=null){title.setText(editing.title);note.setText(editing.note);int ix=categories.indexOf(editing.category);if(ix>=0)category.setSelection(ix);doctorName.setText(editing.doctorName);doctorFile.setText(editing.doctorFileNumber);doctorCenter.setText(editing.doctorCenter);doctorPhone.setText(editing.doctorPhone);doctorAddress.setText(editing.doctorAddress);}
        setContentView(sc);updateSpecialFields();
    }


    private void updateSoundLabel(){
        if(customSoundButton!=null)
            customSoundButton.setText("🎵 "+ReminderSoundSelection.displayName(this,customSoundUri)+"  ▾");
    }

    private void selectReminderSound(){
        R03PlannerUi.plannerDialog(this).setTitle("صدای اختصاصی این یادآور")
            .setItems(new String[]{"استفاده از صدای عمومی یادآورها",
                "انتخاب زنگ یا اعلان گوشی","انتخاب فایل از حافظه داخلی / کارت حافظه",
                "پخش آزمایشی (۵ ثانیه)"},(dialog,which)->{
                if(which==0){
                    stopSoundPreview();customSoundUri="";updateSoundLabel();
                }else if(which==1){
                    Intent i=new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,
                        RingtoneManager.TYPE_ALARM|RingtoneManager.TYPE_RINGTONE|
                        RingtoneManager.TYPE_NOTIFICATION);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false);
                    Uri previous=ReminderSoundSelection.selected(customSoundUri);
                    if(previous!=null)i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,previous);
                    try{startActivityForResult(i,REQ_REMINDER_SYSTEM_SOUND);}
                    catch(Exception e){Toast.makeText(this,"فهرست زنگ‌های گوشی در دسترس نیست",Toast.LENGTH_LONG).show();}
                }else if(which==2){
                    try{startActivityForResult(AlarmSoundSelection.audioDocumentIntent(),REQ_REMINDER_AUDIO_FILE);}
                    catch(Exception e){Toast.makeText(this,"انتخاب فایل صوتی در دسترس نیست",Toast.LENGTH_LONG).show();}
                }else previewReminderSound();
            }).setNegativeButton("بستن",null).show();
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=REQ_REMINDER_SYSTEM_SOUND && requestCode!=REQ_REMINDER_AUDIO_FILE)return;
        if(resultCode!=RESULT_OK || data==null)return;
        Uri selected=requestCode==REQ_REMINDER_AUDIO_FILE?data.getData():
            (Uri)data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        if(selected==null || !AlarmSoundSelection.isSupportedUri(selected) ||
                !AlarmSoundSelection.isReadable(this,selected)){
            Toast.makeText(this,"این فایل صوتی قابل استفاده نیست؛ انتخاب قبلی حفظ شد",Toast.LENGTH_LONG).show();
            return;
        }
        if(requestCode==REQ_REMINDER_AUDIO_FILE){
            try{getContentResolver().takePersistableUriPermission(selected,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(SecurityException ignored){
                Toast.makeText(this,"ممکن است بعداً دسترسی فایل قطع شود؛ در آن صورت صدای عمومی پخش می‌شود",Toast.LENGTH_LONG).show();
            }
        }
        stopSoundPreview();
        customSoundUri=ReminderSoundSelection.normalize(selected.toString());
        updateSoundLabel();
    }

    private void previewReminderSound(){
        if(!AlarmSoundSelection.canPreview(NexaAudioController.getActivePriority())){
            Toast.makeText(this,"هنگام پخش هشدار اصلی، پیش‌شنیدن مجاز نیست",Toast.LENGTH_SHORT).show();
            return;
        }
        stopSoundPreview();
        Uri uri=ReminderSoundSelection.usable(this,customSoundUri);
        if(uri==null)uri=AlarmSoundSelection.readableOrFallback(this,NexaAudioController.SOUND_REMINDER);
        if(uri==null)return;
        try{
            MediaPlayer p=new MediaPlayer();
            soundPreview=p;
            p.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            p.setDataSource(getApplicationContext(),uri);
            p.setLooping(false);
            p.prepare();
            float gain=AlarmSoundSelection.volumeGain(this,NexaAudioController.SOUND_REMINDER);
            p.setVolume(gain,gain);
            p.setOnCompletionListener(mp->stopSoundPreview());
            p.start();
            audioHandler.postDelayed(stopPreviewRunnable,5000L);
        }catch(Exception e){
            stopSoundPreview();
            Toast.makeText(this,"پخش آزمایشی این صدا ممکن نیست",Toast.LENGTH_SHORT).show();
        }
    }
    private void stopSoundPreview(){
        audioHandler.removeCallbacks(stopPreviewRunnable);
        if(soundPreview!=null){
            try{soundPreview.stop();}catch(Exception ignored){}
            try{soundPreview.release();}catch(Exception ignored){}
            soundPreview=null;
        }
    }
    @Override protected void onStop(){stopSoundPreview();super.onStop();}

    private void refreshCategory(){ArrayAdapter<String>a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,categories){@Override public View getView(int p,View v,android.view.ViewGroup g){TextView x=(TextView)super.getView(p,v,g);x.setTextColor(UiKit.palette(this)[3]);return x;}@Override public View getDropDownView(int p,View v,android.view.ViewGroup g){TextView x=(TextView)super.getDropDownView(p,v,g);x.setTextColor(UiKit.palette(this)[3]);x.setBackgroundColor(R03PlannerUi.plannerEnabled(this)?R03HomeUi.cardColor(this):UiKit.CARD_2);return x;}};category.setAdapter(a);}
    private void updateSpecialFields(){Object selected=category.getSelectedItem();String cat=selected==null?"":String.valueOf(selected);doctorBox.setVisibility(cat.contains("دکتر")||cat.contains("پزشک")||cat.contains("دندان")?View.VISIBLE:View.GONE);}
    private void showCategoryDirectory(){LinearLayout box=UiKit.dialogPanel(this);box.addView(UiKit.sectionTitle(this,"دسته‌های یادآور"),UiKit.matchWrap(this,0,8));final AlertDialog[] holder=new AlertDialog[1];for(String cat:categories){Button b=UiKit.secondaryButton(this,cat);b.setOnClickListener(v->{int ix=categories.indexOf(cat);if(ix>=0){category.setSelection(ix);updateSpecialFields();}if(holder[0]!=null)holder[0].dismiss();});box.addView(b,UiKit.matchWrap(this,0,5));}Button add=UiKit.addIconButton(this);add.setOnClickListener(v->{if(holder[0]!=null)holder[0].dismiss();newCategory();});box.addView(add,UiKit.matchWrap(this,8,0));holder[0]=R03PlannerUi.plannerDialog(this).setView(box).setNegativeButton("بستن",null).create();holder[0].show();}
    private void showDoctorDirectory(){LinearLayout box=UiKit.dialogPanel(this);box.addView(UiKit.sectionTitle(this,"پزشکان ذخیره‌شده"),UiKit.matchWrap(this,0,8));List<NexaStore.Doctor> docs=NexaStore.doctors(this);if(docs.isEmpty())box.addView(UiKit.muted(this,"هنوز پزشکی ذخیره نشده."),UiKit.matchWrap(this,0,8));for(NexaStore.Doctor d:docs){Button b=UiKit.secondaryButton(this,d.name+(d.specialty.isEmpty()?"":" • "+d.specialty));b.setOnClickListener(v->{doctorName.setText(d.name);fillDoctor(d.name);});box.addView(b,UiKit.matchWrap(this,0,5));}Button add=UiKit.addIconButton(this);add.setOnClickListener(v->doctorDialog());box.addView(add,UiKit.matchWrap(this,8,0));R03PlannerUi.plannerDialog(this).setTitle("انتخاب پزشک").setView(box).setNegativeButton("بستن",null).show();}
    private void newCategory(){EditText e=field("نام دسته جدید");R03PlannerUi.plannerDialog(this).setTitle("دسته جدید").setView(e).setPositiveButton("افزودن",(d,w)->{String x=e.getText().toString().trim();if(!x.isEmpty()){String val="🔖 "+x;NexaStore.addCustomCategory(this,val);categories.add(val);refreshCategory();category.setSelection(categories.size()-1);}}).setNegativeButton("انصراف",null).show();}
    private void fillDoctor(String name){NexaStore.Doctor d=NexaStore.doctorByName(this,name);if(d==null)return;doctorFile.setText(d.fileNumber);doctorCenter.setText(d.center);doctorPhone.setText(d.phone);doctorAddress.setText(d.address);}
    private void doctorDialog(){LinearLayout box=UiKit.dialogPanel(this);EditText n=field("نام پزشک"),sp=field("تخصص"),file=field("شماره پرونده"),center=field("مطب / مرکز"),phone=field("شماره تماس"),address=field("آدرس");for(View v:new View[]{n,sp,file,center,phone,address})box.addView(v,UiKit.matchWrap(this,0,6));R03PlannerUi.plannerDialog(this).setTitle("افزودن پزشک").setView(box).setPositiveButton("ذخیره",(d,w)->{String name=n.getText().toString().trim();if(name.isEmpty())return;NexaStore.Doctor doc=new NexaStore.Doctor();doc.name=name;doc.specialty=sp.getText().toString().trim();doc.fileNumber=file.getText().toString().trim();doc.center=center.getText().toString().trim();doc.phone=phone.getText().toString().trim();doc.address=address.getText().toString().trim();NexaStore.upsertDoctor(this,doc);doctorName.setText(doc.name);fillDoctor(doc.name);}).setNegativeButton("انصراف",null).show();}

    private void save(){String t=title.getText().toString().trim();if(t.isEmpty()){Toast.makeText(this,"عنوان را وارد کن.",Toast.LENGTH_SHORT).show();return;}if(whenMillis<=System.currentTimeMillis()){Toast.makeText(this,"زمان باید در آینده باشد.",Toast.LENGTH_SHORT).show();return;}NexaStore.Reminder original=editing==null?null:NexaStore.reminder(this,editing.id);NexaStore.Reminder r=editing==null?new NexaStore.Reminder():editing;r.title=t;String cat=String.valueOf(category.getSelectedItem());r.category=cat;r.icon=cat.contains(" ")?cat.substring(0,cat.indexOf(' ')):"📅";r.note=note.getText().toString().trim();if(doctorBox.getVisibility()==View.VISIBLE){r.doctorName=doctorName.getText().toString().trim();r.doctorFileNumber=doctorFile.getText().toString().trim();r.doctorCenter=doctorCenter.getText().toString().trim();r.doctorPhone=doctorPhone.getText().toString().trim();r.doctorAddress=doctorAddress.getText().toString().trim();if(!r.doctorName.isEmpty()){NexaStore.Doctor d=new NexaStore.Doctor();d.name=r.doctorName;d.fileNumber=r.doctorFileNumber;d.center=r.doctorCenter;d.phone=r.doctorPhone;d.address=r.doctorAddress;NexaStore.upsertDoctor(this,d);}}r.whenMillis=whenMillis;r.recurrence=recurrence.rule();r.offsetsMinutes=alerts.rules();r.repeatMinutes=alerts.repeatMinutes();r.customSoundUri="";/* Profile sound is configured under Settings. */r.done=false;r.active=true;if(editing==null)NexaStore.addReminder(this,r);else{List<NexaStore.Reminder>current=NexaStore.reminders(this);for(int i=0;i<current.size();i++)if(current.get(i).id.equals(r.id))current.set(i,r);NexaStore.saveReminders(this,current);}if(original!=null)ReminderScheduler.cancelReminder(this,original);ReminderScheduler.scheduleReminder(this,r);NexaStore.addHistory(this,"یادآور",(editing==null?"ثبت شد: ":"ویرایش شد: ")+r.title);TodayNotificationManager.refresh(this);finish();}
}
