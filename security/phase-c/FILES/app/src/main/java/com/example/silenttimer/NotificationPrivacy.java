package com.example.silenttimer;
import android.app.Notification;
import android.content.Context;

/** Generic public variant; detailed notification remains available after unlock. */
final class NotificationPrivacy {
    static Notification publicVersion(Context c,String channel,int icon,String title){
        return new Notification.Builder(c,channel).setSmallIcon(icon).setContentTitle(title)
                .setContentText("برای مشاهده جزئیات گوشی را باز کنید").setVisibility(Notification.VISIBILITY_PUBLIC).build();
    }
}
