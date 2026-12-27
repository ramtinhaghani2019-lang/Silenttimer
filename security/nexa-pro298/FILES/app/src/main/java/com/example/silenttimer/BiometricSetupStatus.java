package com.example.silenttimer;
import android.content.Context;
import android.os.Build;
/** Optional availability only: no enrollment, settings write, or authentication authorization. */
final class BiometricSetupStatus {
    private BiometricSetupStatus(){}
    static boolean available(Context c){
        if(Build.VERSION.SDK_INT<28)return false;
        try{
            if(Build.VERSION.SDK_INT>=29){
                android.hardware.biometrics.BiometricManager bm=c.getSystemService(android.hardware.biometrics.BiometricManager.class);
                if(bm==null)return false;
                int result=Build.VERSION.SDK_INT>=30?bm.canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK):bm.canAuthenticate();
                return result==android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;
            }
            // Android 9 introduced BiometricPrompt but not BiometricManager.
            // Do not call legacy FingerprintManager without its distinct permission.
            return false;
        }catch(RuntimeException e){return false;}
    }
    static boolean legacyHardware(Context c){
        return Build.VERSION.SDK_INT==28&&c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT);
    }
    static boolean canOffer(Context c){return available(c)||legacyHardware(c);}
    static String message(boolean supported,boolean configured,boolean enabled){
        if(!supported)return "اثر انگشت: در گوشی آماده نیست؛ استفاده از PIN ممکن است.";
        if(!configured)return "اثر انگشت: آماده در گوشی؛ ابتدا PIN نکسا را تعریف کن.";
        return enabled?"اثر انگشت: فعال در نکسا ✓":"اثر انگشت: آماده در گوشی؛ فعال‌سازی در نکسا اختیاری است.";
    }
    static String label(Context c){
        if(legacyHardware(c))return "اثر انگشت: سخت‌افزار موجود؛ در اندروید ۹ وضعیت ثبت اثر انگشت قابل بررسی مستقیم نیست.";
        return message(available(c),NexaStore.pinConfigured(c),NexaStore.biometricEnabled(c));}
}
