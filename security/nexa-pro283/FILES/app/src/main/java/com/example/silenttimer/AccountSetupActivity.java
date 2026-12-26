package com.example.silenttimer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** First launch local profile; email recovery is disabled until a verified provider is configured. */
public class AccountSetupActivity extends Activity {
    private EditText name,email,phone,pin;
    private EditText input(String hint,int type){EditText e=new EditText(this);e.setHint(hint);e.setHintTextColor(UiKit.MUTED);
        e.setTextColor(UiKit.TEXT);e.setInputType(type);e.setBackground(UiKit.field(this));
        e.setPadding(UiKit.dp(this,16),UiKit.dp(this,14),UiKit.dp(this,16),UiKit.dp(this,14));if(R03Appearance.isOrbit(this))R03OrbitLoginUi.field(this,e,hint);return e;}
    @Override protected void onCreate(Bundle b){super.onCreate(b);R03OrbitLoginUi.applyWindow(this);getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);if(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked()){finish();return;}build();}
    private void build(){
        boolean orbit=R03Appearance.isOrbit(this);
        ScrollView sc=R03OrbitLoginUi.scroll(this);LinearLayout root=R03OrbitLoginUi.root(this,false);sc.addView(root);
        if(orbit){
            root.addView(R03OrbitLoginUi.hero(this,"به نکسا خوش آمدید","حساب، امنیت و آغاز کار"),UiKit.matchWrap(this,0,14));
        }else{
            root.setPadding(UiKit.dp(this,22),UiKit.dp(this,36),UiKit.dp(this,22),UiKit.dp(this,36));
            root.addView(UiKit.title(this,"✦ به نِکسا خوش آمدید"),UiKit.matchWrap(this,0,10));
            root.addView(UiKit.featureHero(this,"account","راه‌اندازی نِکسا","حساب، امنیت و شروع سریع"),UiKit.matchWrap(this,0,14));
        }
        String introduction="اطلاعات اولیه فقط در گوشی ذخیره می‌شوند. بدون اتصال به سرویس ایمیل، تأیید و بازیابی ایمیلی فعال نیست.";
        root.addView(orbit?R03OrbitLoginUi.note(this,introduction):UiKit.muted(this,introduction),UiKit.matchWrap(this,0,20));
        LinearLayout card=orbit?R03OrbitLoginUi.panel(this):UiKit.colorfulCardLayout(this,1);
        card.addView(orbit?R03OrbitLoginUi.heading(this,"حساب کاربری"):UiKit.sectionTitle(this,"👤 حساب کاربری"),UiKit.matchWrap(this,0,12));
        name=input("نام و نام خانوادگی",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        email=input("ایمیل بازیابی",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        phone=input("شماره موبایل (اختیاری)",InputType.TYPE_CLASS_PHONE);
        pin=input("PIN امن ۴ تا ۶ رقمی",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);pin.setSaveEnabled(false);
        name.setText(NexaStore.accountName(this));email.setText(NexaStore.accountEmail(this));phone.setText(NexaStore.accountPhone(this));
        card.addView(name,UiKit.matchWrap(this,0,10));card.addView(email,UiKit.matchWrap(this,0,10));
        card.addView(phone,UiKit.matchWrap(this,0,10));
        if(!NexaStore.pinConfigured(this))card.addView(pin,UiKit.matchWrap(this,0,10));
        String caution="توجه: ایمیل در این نسخه ذخیره می‌شود ولی هنوز تأییدشده نیست و به‌تنهایی نمی‌تواند رمز Vault را بازیابی کند.";
        card.addView(orbit?R03OrbitLoginUi.note(this,caution):UiKit.muted(this,caution),UiKit.matchWrap(this,8,12));
        Button save=R03OrbitLoginUi.button(this,"ذخیره و ادامه",true);
        save.setOnClickListener(v->{if(NexaStore.pinConfigured(this)&&!SecurityGate.isUnlocked())return;String n=name.getText().toString().trim(),e=email.getText().toString().trim();
            if(n.isEmpty()||e.isEmpty()||!Patterns.EMAIL_ADDRESS.matcher(e).matches()){
                Toast.makeText(this,"نام و ایمیل معتبر را وارد کن.",Toast.LENGTH_LONG).show();return;}
            String newPin=NexaStore.pinConfigured(this)?"":pin.getText().toString();
            if(!NexaStore.pinConfigured(this)&&!newPin.matches("[0-9]{4,6}")){
                Toast.makeText(this,"PIN باید ۴ تا ۶ رقم باشد.",Toast.LENGTH_LONG).show();return;}
            if(!NexaStore.saveAccountWithPin(this,n,e,phone.getText().toString().trim(),newPin)){
                Toast.makeText(this,"مشخصات ذخیره نشد؛ دوباره تلاش کنید.",Toast.LENGTH_LONG).show();return;
            }
            if(!newPin.isEmpty())SecurityGate.unlock(this);Toast.makeText(this,"مشخصات روی گوشی ذخیره شد.",Toast.LENGTH_SHORT).show();
            finish();
        });card.addView(save);root.addView(card);setContentView(sc);
    }
}
