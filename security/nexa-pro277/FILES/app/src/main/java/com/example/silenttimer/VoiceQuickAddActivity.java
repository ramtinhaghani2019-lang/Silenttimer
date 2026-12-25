package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Voice recognition is user-triggered; recognizer is provided by Android, never a background listener. */
public final class VoiceQuickAddActivity extends Activity {
    private static final int RECOGNIZE=7218;
    private EditText transcript;
    private boolean committed=false;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);UiKit.applyWindow(this);R03PageUi.applyWindow(this);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if(!authorized()){finish();return;}
        ScrollView sc=new ScrollView(this);sc.setBackground(R03PageUi.screenBackground(this));
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,18),UiKit.dp(this,22),UiKit.dp(this,18),UiKit.dp(this,22));
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);sc.addView(root);
        root.addView(R03PageUi.header(this,"ثبت صوتی نکسا",v->finish()),UiKit.matchWrap(this,0,10));
        root.addView(R03PageUi.muted(this,"مثال: «۵۰ میلیون بدهی به احمدی» • «قبض جدید برق خانه مبلغ ۲۵۰ هزار تومان» • «داروی جدید استامینوفن»"),UiKit.matchWrap(this,0,10));
        root.addView(R03PageUi.muted(this,"میکروفون فقط با زدن دکمه فعال می‌شود. تشخیص گفتار را سرویس گوشی انجام می‌دهد و ممکن است آنلاین باشد. می‌توانید بدون میکروفون تایپ کنید."),UiKit.matchWrap(this,0,10));
        transcript=R03QuickAddUi.field(this,"متن فرمان را تایپ یا اصلاح کنید");
        transcript.setContentDescription("متن فرمان قابل ویرایش");
        transcript.setMinLines(3);transcript.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);transcript.setGravity(Gravity.TOP|Gravity.START);
        root.addView(transcript,UiKit.matchWrap(this,0,12));
        Button listen=R03PageUi.primaryButton(this,"🎙  شروع صحبت");
        listen.setOnClickListener(v->listen());root.addView(listen,UiKit.matchWrap(this,0,9));
        Button interpret=R03PageUi.primaryButton(this,"بررسی فرمان (بدون ثبت مستقیم)");
        interpret.setOnClickListener(v->interpret());root.addView(interpret,UiKit.matchWrap(this,0,10));
        Button clear=R03PageUi.secondaryButton(this,"پاک کردن متن فرمان");
        clear.setOnClickListener(v->transcript.setText(""));root.addView(clear,UiKit.matchWrap(this,0,10));
        root.addView(R03PageUi.muted(this,"ثبت مالی فقط پس از تأیید نهایی انجام می‌شود. در صورت ابهام، متن را اصلاح کن."));
        root.setFocusableInTouchMode(true);root.requestFocus();sc.setFillViewport(true);setContentView(sc);
        if(state!=null)transcript.setText(state.getString("transcript",""));
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("transcript",transcript==null||!authorized()?"":transcript.getText().toString());
        super.onSaveInstanceState(out);
    }
    private boolean authorized(){return !NexaStore.lockEnabled(this)||SecurityGate.isUnlocked();}
    private void listen(){
        if(!authorized()){finish();return;}
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fa-IR");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,"fa-IR");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT,"فرمان فارسی خود را بیان کنید");
        try{startActivityForResult(i,RECOGNIZE);}catch(ActivityNotFoundException e){
            Toast.makeText(this,"موتور تشخیص گفتار در گوشی فعال نیست؛ فرمان را تایپ کن",Toast.LENGTH_LONG).show();
        }
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req!=RECOGNIZE||result!=RESULT_OK||data==null)return;
        if(!authorized()||transcript==null){finish();return;}
        ArrayList<String> text=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if(text==null||text.isEmpty())return;
        ArrayList<String> options=new ArrayList<>();
        for(String s:text){
            if(s!=null&&!s.trim().isEmpty() && !options.contains(s.trim()))options.add(s.trim());
        }
        if(options.size()==1)transcript.setText(options.get(0));
        else if(options.size()>1){
            R03QuickAddUi.dialog(this).setTitle("متن درست را انتخاب کن")
                    .setItems(options.toArray(new String[0]),(dialog,which)->transcript.setText(options.get(which)))
                    .setNegativeButton("ویرایش دستی",(dialog,which)->transcript.setText(options.get(0)))
                    .show();
        }
    }
    private void interpret(){
        if(!authorized()){finish();return;}
        String s=transcript.getText().toString().trim();
        if(s.isEmpty()){Toast.makeText(this,"ابتدا صحبت کن یا متن را بنویس",Toast.LENGTH_SHORT).show();return;}
        VoiceCommandParser.Finance f=VoiceCommandParser.finance(s);
        if(f!=null){confirmFinance(f);return;}
        VoiceCommandParser.FormDraft form=VoiceCommandParser.nonFinancialForm(s);
        if(form!=null){
            if("bills".equals(form.destination) && form.amount>0){
                String preview="نوع: "+form.type+"\nعنوان: "+form.title
                        +"\nمبلغ پیشنهادی: "+PersianFinancialDisplay.amount(form.amount)+" تومان"
                        +("none".equals(form.recurrence)?"":"\nتکرار: "+ReminderRecurrence.label(form.recurrence))
                        +"\n\nدر صفحه بعد مبلغ و تاریخ را بررسی کن. هنوز هیچ پرداختی ثبت نشده است.";
                R03QuickAddUi.dialog(this).setTitle("بررسی مبلغ شنیده‌شده")
                        .setMessage(preview)
                        .setNegativeButton("اصلاح فرمان",null)
                        .setPositiveButton("ورود به فرم",(d,w)->openDraft(form)).show();
            }else openDraft(form);
            return;
        }
        String reminder=VoiceCommandParser.reminderTitle(s);
        if(reminder!=null && !reminder.isEmpty()){
            Intent i=new Intent(this,ReminderEditActivity.class);
            i.putExtra("voice_title",reminder);
            i.putExtra("voice_repeat",VoiceCommandParser.spokenRecurrence(s));
            startActivity(i);
            return;
        }
        R03QuickAddUi.dialog(this).setTitle("فرمان نیاز به بررسی دارد")
                .setMessage("نوع عملیات یا مبلغ و طرف‌حساب به‌طور قطعی شناسایی نشد. هیچ اطلاعاتی ثبت نشده است. متن را اصلاح کن یا از فرم مربوط استفاده کن.")
                .setPositiveButton("اصلاح متن",null)
                .setNeutralButton("فرم ثبت سریع",(d,w)->startActivity(new Intent(this,QuickAddActivity.class)))
                .show();
    }
    private void openDraft(VoiceCommandParser.FormDraft form){
        if(!authorized()){finish();return;}
        Intent i;
        if("bills".equals(form.destination)){
            i=new Intent(this,BillsActivity.class);
            i.putExtra("quick_add",true);
            i.putExtra("voice_bill_type",form.type);
            i.putExtra("voice_bill_amount",form.amount);
            i.putExtra("voice_repeat",form.recurrence);
        }else if("medicine".equals(form.destination)){
            i=new Intent(this,MedicineActivity.class);
            i.putExtra("quick_add",true);
        }else if("assets".equals(form.destination) || "vehicle".equals(form.destination)){
            i=new Intent(this,"assets".equals(form.destination)?AssetsActivity.class:GarageActivity.class);
            i.putExtra("quick_add",true);
        }else{
            i=new Intent(this,NexaListActivity.class);
            i.putExtra("quick_add",form.destination);
        }
        i.putExtra("voice_title",form.title);
        startActivity(i); // Editable form only; never a direct write from a spoken draft.
        finish();
    }

    private void confirmFinance(VoiceCommandParser.Finance f){
        NexaStore.LedgerParty match=null;
        int matches=0;
        String target=VoiceCommandParser.identity(f.party);
        List<NexaStore.LedgerParty> parties=NexaStore.ledgerParties(this);
        // Prefer an exact normalized name even if a similar name appears earlier in the list.
        for(NexaStore.LedgerParty p:parties){
            if(target.equals(VoiceCommandParser.identity(p.name))){match=p;matches++;}
        }
        if(matches>1){Toast.makeText(this,"چند طرف‌حساب هم‌نام وجود دارد؛ ثبت متوقف شد",Toast.LENGTH_LONG).show();return;}
        if(matches==0){
            for(NexaStore.LedgerParty p:parties){
                String candidate=VoiceCommandParser.identity(p.name);
                if(!candidate.isEmpty() && (candidate.contains(target)||target.contains(candidate))){
                    R03QuickAddUi.dialog(this).setTitle("نام نزدیک به حساب موجود")
                            .setMessage("طرف‌حساب مشابه «"+p.name+"» وجود دارد. لطفاً ابتدا حساب درست را از صفحه حسابداری انتخاب کن.")
                            .setPositiveButton("حسابداری",(d,w)->startActivity(new Intent(this,LedgerActivity.class)))
                            .setNegativeButton("بازگشت",null).show();return;
                }
            }
        }
        final NexaStore.LedgerParty existing=match;
        String type="DEBT".equals(f.kind)?"بدهی من":"CREDIT".equals(f.kind)?"طلب من":
                "PAYMENT".equals(f.kind)?"پرداخت من":"دریافتی من";
        String preview="نوع: "+type+"\nمبلغ: "+PersianFinancialDisplay.amount(f.amount)+" تومان\nطرف‌حساب: "+f.party
                +"\nوضعیت: "+(existing==null?"ایجاد حساب جدید":"ثبت در حساب موجود")
                +"\n\nاگر جهت بدهی یا نام درست نیست، برگرد و متن را اصلاح کن.";
        R03QuickAddUi.dialog(this).setTitle("تأیید ثبت مالی").setMessage(preview)
                .setNegativeButton("اصلاح",null)
                .setPositiveButton("تأیید و ثبت",(d,w)->{
                    if(committed)return;if(!authorized()){finish();return;}
                    committed=true;
                    NexaStore.LedgerParty party=existing;
                    if(party==null){party=new NexaStore.LedgerParty();party.name=f.party;NexaStore.upsertLedgerParty(this,party);}
                    NexaStore.LedgerEntry entry=new NexaStore.LedgerEntry();entry.partyId=party.id;
                    entry.kind=f.kind;entry.amount=f.amount;entry.note="ثبت با تأیید فرمان صوتی";
                    NexaStore.addLedgerEntry(this,entry);
                    NexaStore.addHistory(this,"حسابداری","ثبت صوتی تأییدشده برای "+party.name);
                    Toast.makeText(this,"تراکنش با موفقیت ثبت شد",Toast.LENGTH_LONG).show();finish();
                }).show();
    }
}
