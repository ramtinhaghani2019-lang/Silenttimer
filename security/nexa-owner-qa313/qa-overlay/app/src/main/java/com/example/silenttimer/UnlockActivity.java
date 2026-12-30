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
    private final BiometricAttemptPolicy biometricAttempts=new BiometricAttemptPolicy();
    private boolean authCompleted=false;
    private CancellationSignal biometricSignal;
    private boolean ownsAuthentication=false;
    private boolean visible=false,resumed=false,automaticAttempted=false;
    private final Runnable automaticBiometric=()->{
        if(!automaticAttempted&&canStartBiometric()){
            automaticAttempted=true;biometric();
        }
    };
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        R03OrbitLoginUi.applyWindow(this);NexaQaCapturePolicy.protect(getWindow());
        ownsAuthentication=SecurityGate.beginAuthentication();
        if(!ownsAuthentication){setResult(RESULT_CANCELED);finish();return;}
        build();
        // Wait for this activity to be resumed and focused, not a delayed callback from creation.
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
        EditText pin=R03OrbitLoginUi.field(this,new EditText(this),orbit?"رمز ورود (PIN)":"PIN");pin.setSaveEnabled(false);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);form.addView(pin,UiKit.matchWrap(this,0,12));Button ok=R03OrbitLoginUi.button(this,orbit?"ورود امن":"ورود با PIN",true);ok.setOnClickListener(v->{if(!live())return;if(NexaStore.verifyPin(this,pin.getText().toString()))success();else Toast.makeText(this,AuthAttemptLimiter.message(this,AuthAttemptLimiter.Channel.PIN,"PIN نادرست است."),Toast.LENGTH_SHORT).show();});form.addView(ok,UiKit.matchWrap(this,0,10));if(Build.VERSION.SDK_INT>=28&&NexaStore.biometricEnabled(this)){Button bio=R03OrbitLoginUi.button(this,orbit?"تأیید با اثر انگشت":"👆 دوباره تلاش با اثر انگشت",false);bio.setOnClickListener(v->biometric());form.addView(bio,UiKit.matchWrap(this,0,8));}if(orbit){form.addView(R03OrbitLoginUi.note(this,"روش‌های دیگر ورود و بازیابی"),UiKit.matchWrap(this,6,8));}Button forgot=R03OrbitLoginUi.button(this,"رمز را فراموش کرده‌ام",false);forgot.setOnClickListener(v->forgotPin());form.addView(forgot,UiKit.matchWrap(this,0,8));Button recovery=R03OrbitLoginUi.button(this,orbit?"ورود با کد بازیابی":"🧩 ورود با Recovery Code",false);recovery.setOnClickListener(v->recoveryCode());form.addView(recovery,UiKit.matchWrap(this,0,8));Button device=R03OrbitLoginUi.button(this,orbit?"استفاده از قفل خود گوشی":"🔒 استفاده از قفل خود گوشی",false);device.setOnClickListener(v->deviceCredential());form.addView(device);setContentView(scroll);}
    private boolean live(){return ownsAuthentication&&!authCompleted&&!isFinishing()&&!isDestroyed();}
    private boolean canStartBiometric(){
        return BiometricAttemptPolicy.ready(live(),visible,resumed,hasWindowFocus(),
                NexaStore.biometricEnabled(this),Build.VERSION.SDK_INT>=28)&&!biometricAttempts.pending();
    }
    private void scheduleAutomaticBiometric(){
        getWindow().getDecorView().removeCallbacks(automaticBiometric);
        if(!automaticAttempted&&canStartBiometric())getWindow().getDecorView().postDelayed(automaticBiometric,220);
    }
    @Override protected void onStart(){super.onStart();visible=true;}
    @Override protected void onResume(){super.onResume();resumed=true;scheduleAutomaticBiometric();}
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)scheduleAutomaticBiometric();else getWindow().getDecorView().removeCallbacks(automaticBiometric);
    }
    @Override protected void onPause(){
        resumed=false;getWindow().getDecorView().removeCallbacks(automaticBiometric);super.onPause();
    }
    @Override protected void onStop(){
        visible=false;getWindow().getDecorView().removeCallbacks(automaticBiometric);
        // BiometricPrompt may pause the host while its own overlay is up. Only stopping
        // the host retires the attempt; normal prompt pauses do not reject a real result.
        cancelBiometric();super.onStop();
    }
    private void releaseAuthentication(){
        if(ownsAuthentication){ownsAuthentication=false;SecurityGate.endAuthentication();}
    }
    private void success(){
        if(!live())return;
        authCompleted=true;cancelBiometric();
        SecurityGate.unlock(this);
        setResult(RESULT_OK);afterAuthentication();finish();
    }

    /** Optional internal continuation runs only after normal successful authentication. */
    protected void afterAuthentication(){}

    private void forgotPin(){if(!live())return;
        String email=NexaStore.accountEmail(this);
        if(email==null||email.trim().isEmpty()||!NexaStore.emailVerified(this)){Toast.makeText(this,"ایمیل بازیابی ثبت نشده است.",Toast.LENGTH_LONG).show();return;}
        EmailRecoveryClient.sendOtp(this,email,(ok,msg)->{if(!live()||!email.equals(NexaStore.accountEmail(this)))return;Toast.makeText(this,msg,Toast.LENGTH_LONG).show();if(!ok)return;
            EditText code=UiKit.styleField(this,new EditText(this),"کد تأیید ایمیل");code.setInputType(InputType.TYPE_CLASS_NUMBER);
            NexaOwnerQaPilotCapture.alert(this).setTitle("کد ارسال‌شده به "+email).setView(code).setPositiveButton("تأیید",(d,w)->{
                if(!live())return;EmailRecoveryClient.verifyOtp(this,email,code.getText().toString().trim(),(verified,message)->{if(!live()||!email.equals(NexaStore.accountEmail(this)))return;Toast.makeText(this,message,Toast.LENGTH_LONG).show();if(verified)askNewPin(email);});
            }).setNegativeButton("انصراف",null).show();
        });
    }
    private void askNewPin(String email){if(!live())return;final long expiry=android.os.SystemClock.elapsedRealtime()+120000L;
        EditText p=UiKit.styleField(this,new EditText(this),"PIN جدید ۴ تا ۶ رقمی");p.setSaveEnabled(false);p.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        NexaOwnerQaPilotCapture.alert(this).setTitle("PIN جدید").setView(p).setPositiveButton("ذخیره",(d,w)->{if(!live()||android.os.SystemClock.elapsedRealtime()>=expiry||!email.equals(NexaStore.accountEmail(this)))return;String x=p.getText().toString();if(!x.matches("[0-9]{4,6}")){Toast.makeText(this,"PIN باید ۴ تا ۶ رقم باشد.",Toast.LENGTH_LONG).show();return;}if(!NexaStore.setPin(this,x)){Toast.makeText(this,"PIN ذخیره نشد؛ دوباره تلاش کنید.",Toast.LENGTH_LONG).show();return;}AuthAttemptLimiter.clear(this,AuthAttemptLimiter.Channel.PIN);success();}).setNegativeButton("انصراف",null).show();
    }

    private void recoveryCode(){if(!NexaStore.recoveryCodeConfigured(this)){Toast.makeText(this,"Recovery Code هنوز در تنظیمات امنیتی ساخته نشده است.",Toast.LENGTH_LONG).show();return;}EditText e=UiKit.styleField(this,new EditText(this),"XXXX-XXXX-XXXX-XXXX");e.setTextDirection(android.view.View.TEXT_DIRECTION_LTR);NexaOwnerQaPilotCapture.alert(this).setTitle("Recovery Code").setView(e).setPositiveButton("تأیید",(d,w)->{if(!live())return;if(NexaStore.verifyRecoveryCode(this,e.getText().toString().trim().toUpperCase()))success();else Toast.makeText(this,AuthAttemptLimiter.message(this,AuthAttemptLimiter.Channel.RECOVERY,"کد بازیابی درست نیست."),Toast.LENGTH_LONG).show();}).setNegativeButton("انصراف",null).show();}
    private void deviceCredential(){KeyguardManager km=(KeyguardManager)getSystemService(Context.KEYGUARD_SERVICE);if(km==null||!km.isDeviceSecure()){Toast.makeText(this,"قفل امن دستگاه (PIN/Pattern/Password) فعال نیست.",Toast.LENGTH_LONG).show();return;}Intent i=km.createConfirmDeviceCredentialIntent("Nexa","برای ورود، قفل خود گوشی را تأیید کن");if(i!=null)startActivityForResult(i,REQ_DEVICE);}
    @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r==REQ_DEVICE&&result==RESULT_OK)success();}

    private void cancelBiometric(){
        // Retire the token first; cancellation can cause a synchronous or delayed callback.
        biometricAttempts.cancel();
        CancellationSignal signal=biometricSignal;biometricSignal=null;
        if(signal!=null)try{signal.cancel();}catch(RuntimeException ignored){}
    }
    private void biometric(){
        if(Build.VERSION.SDK_INT<28)return;
        if(!canStartBiometric())return;
        automaticAttempted=true;
        final long attempt=biometricAttempts.begin();
        if(attempt==0)return;
        final CancellationSignal signal=new CancellationSignal();
        biometricSignal=signal;
        try{
            BiometricPrompt prompt=new BiometricPrompt.Builder(this).setTitle("Nexa")
                .setSubtitle("برای ادامه اثر انگشت را تأیید کن")
                .setNegativeButton("استفاده از PIN",getMainExecutor(),(d,w)->{
                    if(biometricAttempts.isCurrent(attempt))cancelBiometric();
                }).build();
            prompt.authenticate(signal,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                    if(!live()||!visible||!biometricAttempts.consume(attempt))return;
                    biometricSignal=null;success();
                }
                @Override public void onAuthenticationError(int code,CharSequence msg){
                    if(!biometricAttempts.consume(attempt))return;
                    biometricSignal=null;
                }
                @Override public void onAuthenticationFailed(){
                    if(!live()||!visible||!biometricAttempts.isCurrent(attempt))return;
                    Toast.makeText(UnlockActivity.this,"اثر انگشت شناسایی نشد؛ دوباره تلاش کن یا PIN را وارد کن.",Toast.LENGTH_SHORT).show();
                }
            });
        }catch(RuntimeException unavailable){
            if(biometricAttempts.isCurrent(attempt))cancelBiometric();
            if(live()&&visible)Toast.makeText(this,"اثر انگشت در دسترس نیست؛ دوباره تلاش کن یا PIN را وارد کن.",Toast.LENGTH_LONG).show();
        }
    }
    @Override public void finish(){
        // The parent receives the activity result before onDestroy is guaranteed. Release
        // this owner now, once, so a later onDestroy cannot clear a newer owner's gate.
        releaseAuthentication();cancelBiometric();
        getWindow().getDecorView().removeCallbacks(automaticBiometric);
        super.finish();
    }
    @Override protected void onDestroy(){
        getWindow().getDecorView().removeCallbacks(automaticBiometric);
        cancelBiometric();releaseAuthentication();
        super.onDestroy();
    }
}
