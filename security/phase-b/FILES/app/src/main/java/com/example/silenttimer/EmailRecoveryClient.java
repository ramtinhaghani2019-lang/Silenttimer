package com.example.silenttimer;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class EmailRecoveryClient {
    private EmailRecoveryClient(){}
    public interface Callback {void done(boolean ok,String message);}
    static URL endpoint(String base,String action)throws Exception{
        URL u=new URL(base);
        if(!"https".equalsIgnoreCase(u.getProtocol())||u.getHost().isEmpty()||u.getUserInfo()!=null||u.getQuery()!=null||u.getRef()!=null||
                (!u.getPath().isEmpty()&&!"/".equals(u.getPath())))throw new IllegalArgumentException("Invalid HTTPS provider origin");
        return new URL(base.replaceAll("/+$","")+"/auth/v1/"+action);
    }
    public static void sendOtp(Context c,String email,Callback cb){request(c,email,null,cb);}
    public static void verifyOtp(Context c,String email,String token,Callback cb){request(c,email,token,cb);}
    private static void request(Context c,String email,String token,Callback cb){
        final String base=NexaStore.emailSupabaseUrl(c).trim(),key=NexaStore.emailSupabaseAnon(c).trim();
        boolean send=token==null;AuthAttemptLimiter.Channel channel=send?AuthAttemptLimiter.Channel.EMAIL_SEND:AuthAttemptLimiter.Channel.EMAIL_VERIFY;
        final URL url;try{url=endpoint(base,send?"otp":"verify");if(key.isEmpty()||email.isEmpty()||!email.equals(NexaStore.accountEmail(c)))throw new IllegalArgumentException();}
        catch(Exception e){post(cb,false,"پنل HTTPS و ایمیل معتبر را در تنظیمات ثبت کنید.");return;}
        if(!AuthAttemptLimiter.reserve(c,channel)){post(cb,false,AuthAttemptLimiter.message(c,channel,"بررسی امنیتی ممکن نیست؛ دوباره تلاش کنید."));return;}
        new Thread(()->{
            HttpURLConnection con=null;
            try{
                con=(HttpURLConnection)url.openConnection();con.setInstanceFollowRedirects(false);
                con.setRequestMethod("POST");con.setConnectTimeout(12000);con.setReadTimeout(12000);con.setDoOutput(true);
                con.setRequestProperty("Content-Type","application/json");con.setRequestProperty("apikey",key);con.setRequestProperty("Authorization","Bearer "+key);
                JSONObject body=new JSONObject();body.put("email",email);
                if(send)body.put("create_user",true);else{body.put("token",token);body.put("type","email");}
                try(OutputStream out=con.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
                int code=con.getResponseCode();
                if(code<200||code>=300){post(cb,false,send?"ارسال کد انجام نشد.":"کد نادرست یا منقضی شده است.");return;}
                if(!base.equals(NexaStore.emailSupabaseUrl(c).trim())||!key.equals(NexaStore.emailSupabaseAnon(c).trim())||!email.equals(NexaStore.accountEmail(c))){post(cb,false,"تنظیمات بازیابی تغییر کرده است.");return;}
                if(!send&&!AuthAttemptLimiter.clear(c,channel)){post(cb,false,"ثبت بررسی امنیتی انجام نشد.");return;}
                post(cb,true,send?"کد تأیید به ایمیل ارسال شد.":"کد تأیید شد.");
            }catch(Exception e){post(cb,false,"ارتباط با پنل ایمیل برقرار نشد.");}
            finally{if(con!=null)con.disconnect();}
        }).start();
    }
    private static void post(Callback cb,boolean ok,String msg){new Handler(Looper.getMainLooper()).post(()->cb.done(ok,msg));}
}
