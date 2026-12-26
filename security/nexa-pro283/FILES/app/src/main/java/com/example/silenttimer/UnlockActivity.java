package com.example.silenttimer;

import android.app.Activity;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;

public class UnlockActivity extends Activity {
    private static final int REQ_DEVICE=9401;
    private boolean biometricStarted=false;
    private boolean authCompleted=false;
    private CancellationSignal biometricSignal;
    private boolean ownsAuthentication=false;
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        R03OrbitLoginUi.applyWindow(this);getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        ownsAuthentication=SecurityGate.beginAuthentication();
        if(!ownsAuthentication){setResult(RESULT_CANCELED);finish();return;}
        build();
        if(Build.VERSION.SDK_INT>=28&&NexaStore.biometricEnabled(this))
            getWindow().getDecorView().postDelayed(this::biometric,220);
    }
    private void build(){
        boolean orbit=R03Appearance.isOrbit(this);
        android.widget.ScrollView scroll=R03OrbitLoginUi.scroll(this);
        LinearLayout root=R03OrbitLoginUi.root(this,true);scroll.addView(root);
        LinearLayout form=root;
        if(orbit){
            root.addView(R03OrbitLoginUi.hero(this,"ورود به نکسا","فضای شخصی و امن شما"),UiKit.matchWrap(this,0,14));
            form=R03OrbitLoginUi.panel(this);root.addView(form,UiKit.matchWrap(this));
            form.addView(R03OrbitLoginUi.heading(this,"احراز هویت"),UiKit.matchWrap(this,0,6));
            form.addView(R03OrbitLoginUi.note(this,NexaStore.biometricEnabled(this)?"اثر انگشت را تأیید کن یا رمز ورود را وارد کن.":"برای ادامه رمز ورود را وارد کن."),UiKit.matchWrap(this,0,12));
        }else{
            root.setPadding(UiKit.dp(this,28),UiKit.dp(this,28),UiKit.dp(this,28),UiKit.dp(this,28));
            TextView t=UiKit.title(this,"NEXA");t.setGravity(Gravity.CENTER);root.addView(t,UiKit.matchWrap(this,0,6));
            TextView subtitle=UiKit.muted(this,NexaStore.biometricEnabled(this)?"اثر انگشت را تأیید کن؛ PIN روش جایگزین است.":"PIN امنیتی");subtitle.setGravity(Gravity.CENTER);root.addView(subtitle,UiKit.matchWrap(this,0,24));
        }
        EditText pin=R03OrbitLoginUi.field(this,new EditText(this),orbit?"رمز ورود (PIN)":"PIN");pin.setSaveEnabled(false);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);form.addView(pin,UiKit.matchWrap(this,0,12));Button ok=R03OrbitLoginUi.button(this,orbit?"ورود امن":"ورود با PIN",true);ok.setOnClickListener(v->{if(!live())return;if(NexaStore.verifyPin(this,pin.getText().toString()))success();else Toast.makeText(this,AuthAttemptLimiter.message(this,AuthAttemptLimiter.Channel.PIN,"PIN نادرست است."),Toast.LENGTH_SHORT).show();});form.addView(ok,UiKit.matchWrap(this,0,10));if(Build.VERSION.SDK_INT>=28&&NexaStore.biometricEnabled(this)){Button bio=R03OrbitLoginUi.button(this,orbit?"تأیید با اثر انگشت":"👆 دوباره تلاش با اثر انگشت",false);bio.setOnClickListener(v->{biometricStarted=false;biometric();});form.addView(bio,UiKit.matchWrap(this,0,8));}if(orbit){form.addView(R03OrbitLoginUi.note(this,"روش‌های دیگر ورود و بازیابی"),UiKit.matchWrap(this,6,8));}Button forgot=R03OrbitLoginUi.button(this,"رمز را فراموش کرده‌ام",false);forgot.setOnClickListener(v->forgotPin());form.addView(forgot,UiKit.matchWrap(this,0,8));Button recovery=R03OrbitLoginUi.button(this,orbit?"ورود با کد بازیابی":"🧩 ورود با Recovery Code",false);recovery.setOnClickListener(v->recoveryCode());form.addView(recovery,UiKit.matchWrap(this,0,8));Button device=R03OrbitLoginUi.button(this,orbit?"استفاده از قفل خود گوشی":"🔒 استفاده از قفل خود گوشی",false);device.setOnClickListener(v->deviceCredential());form.addView(device);setContentView(scroll);}
    private boolean live(){return ownsAuthentication&&!authCompleted&&!isFinishing()&&!isDestroyed();}
    private void success(){if(!live())return;authCompleted=true;biometricStarted=false;if(biometricSignal!=null){try{biometricSignal.cancel();}catch(Exception ignored){} biometricSignal=null;}SecurityGate.unlock(this);setResult(RESULT_OK);finish();}

    private void forgotPin(){if(!live())return;
        String email=NexaStore.accountEmail(this);
        if(email==null||email.trim().isEmpty()||!NexaStore.emailVerified(this)){Toast.makeText(this,"ایمیل بازیابی ثبت نشده است.",Toast.LENGTH_LONG).show();return;}
        EmailRecoveryClient.sendOtp(this,email,(ok,msg)->{if(!live()||!email.equals(NexaStore.accountEmail(this)))return;Toast.makeText(this,msg,Toast.LENGTH_LONG).show();if(!ok)return;
            EditText code=UiKit.styleField(this,new EditText(this),"کد تأیید ایمیل");code.setInputType(InputType.TYPE_CLASS_NUMBER);
            new AlertDialog.Builder(this).setTitle("کد ارسال‌شده به "+email).setView(code).setPositiveButton("تأیید",(d,w)->{
                if(!live())return;EmailRecoveryClient.verifyOtp(this,email,code.getText().toString().trim(),(verified,message)->{if(!live()||!email.equals(NexaStore.accountEmail(this)))return;Toast.makeText(this,message,Toast.LENGTH_LONG).show();if(verified)askNewPin(email);});
            }).setNegativeButton("انصراف",null).show();
        });
    }
    private void askNewPin(String email){if(!live())return;final long expiry=android.os.SystemClock.elapsedRealtime()+120000L;
        EditText p=UiKit.styleField(this,new EditText(this),"PIN جدید ۴ تا ۶ رقمی");p.setSaveEnabled(false);p.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("PIN جدید").setView(p).setPositiveButton("ذخیره",(d,w)->{if(!live()||android.os.SystemClock.elapsedRealtime()>=expiry||!email.equals(NexaStore.accountEmail(this)))return;String x=p.getText().toString();if(!x.matches("[0-9]{4,6}")){Toast.makeText(this,"PIN باید ۴ تا ۶ رقم باشد.",Toast.LENGTH_LONG).show();return;}if(!NexaStore.setPin(this,x)){Toast.makeText(this,"PIN ذخیره نشد؛ دوباره تلاش کنید.",Toast.LENGTH_LONG).show();return;}AuthAttemptLimiter.clear(this,AuthAttemptLimiter.Channel.PIN);success();}).setNegativeButton("انصراف",null).show();
    }

    private void recoveryCode(){if(!NexaStore.recoveryCodeConfigured(this)){Toast.makeText(this,"Recovery Code هنوز در تنظیمات امنیتی ساخته نشده است.",Toast.LENGTH_LONG).show();return;}EditText e=UiKit.styleField(this,new EditText(this),"XXXX-XXXX-XXXX-XXXX");e.setTextDirection(android.view.View.TEXT_DIRECTION_LTR);new AlertDialog.Builder(this).setTitle("Recovery Code").setView(e).setPositiveButton("تأیید",(d,w)->{if(!live())return;if(NexaStore.verifyRecoveryCode(this,e.getText().toString().trim().toUpperCase()))success();else Toast.makeText(this,AuthAttemptLimiter.message(this,AuthAttemptLimiter.Channel.RECOVERY,"کد بازیابی درست نیست."),Toast.LENGTH_LONG).show();}).setNegativeButton("انصراف",null).show();}
    private void deviceCredential(){KeyguardManager km=(KeyguardManager)getSystemService(Context.KEYGUARD_SERVICE);if(km==null||!km.isDeviceSecure()){Toast.makeText(this,"قفل امن دستگاه (PIN/Pattern/Password) فعال نیست.",Toast.LENGTH_LONG).show();return;}Intent i=km.createConfirmDeviceCredentialIntent("Nexa","برای ورود، قفل خود گوشی را تأیید کن");if(i!=null)startActivityForResult(i,REQ_DEVICE);}
    @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r==REQ_DEVICE&&result==RESULT_OK)success();}

    private void biometric(){if(Build.VERSION.SDK_INT<28||biometricStarted||authCompleted||isFinishing()||isDestroyed())return;biometricStarted=true;biometricSignal=new CancellationSignal();BiometricPrompt prompt=new BiometricPrompt.Builder(this).setTitle("Nexa").setSubtitle("برای ادامه اثر انگشت را تأیید کن").setNegativeButton("استفاده از PIN",getMainExecutor(),(d,w)->{biometricStarted=false;if(biometricSignal!=null){try{biometricSignal.cancel();}catch(Exception ignored){}}}).build();prompt.authenticate(biometricSignal,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){@Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){if(authCompleted)return;biometricStarted=false;success();}@Override public void onAuthenticationError(int code,CharSequence msg){if(authCompleted)return;biometricStarted=false;}@Override public void onAuthenticationFailed(){if(authCompleted)return;Toast.makeText(UnlockActivity.this,"اثر انگشت شناسایی نشد؛ دوباره تلاش کن یا PIN را وارد کن.",Toast.LENGTH_SHORT).show();}});}
    @Override protected void onDestroy(){
        if(biometricSignal!=null){try{biometricSignal.cancel();}catch(Exception ignored){}}
        biometricSignal=null;biometricStarted=false;
        if(ownsAuthentication){SecurityGate.endAuthentication();ownsAuthentication=false;}
        super.onDestroy();
    }
}

