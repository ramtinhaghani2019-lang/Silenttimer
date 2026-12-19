package com.example.silenttimer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import android.telephony.SmsMessage;

/** Emergency bypass SMS with sender allow-list, optional any-sender and replay cooldown. */
public class SmsEmergencyReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        if(c==null||intent==null||!"android.provider.Telephony.SMS_RECEIVED".equals(intent.getAction())||!NexaStore.smsEnabled(c))return;
        String code=NexaStore.smsCode(c);
        if(code.trim().length()<8||intent==null||intent.getExtras()==null)return;
        Object raw=intent.getExtras().get("pdus");if(!(raw instanceof Object[]))return;Object[] pdus=(Object[])raw;if(pdus.length==0||pdus.length>255)return;
        String format=intent.getStringExtra("format");StringBuilder body=new StringBuilder();String sender="";
        for(Object p:pdus){if(!(p instanceof byte[]))return;SmsMessage msg;try{msg=Build.VERSION.SDK_INT>=23?
                SmsMessage.createFromPdu((byte[])p,format):SmsMessage.createFromPdu((byte[])p);}catch(RuntimeException e){return;}
            if(msg==null||msg.getOriginatingAddress()==null||msg.getMessageBody()==null)return;
            if(!sender.isEmpty()&&!sender.equals(msg.getOriginatingAddress()))return;sender=msg.getOriginatingAddress();body.append(msg.getMessageBody());}
        boolean permitted=NexaStore.smsFromAnyone(c);
        if(!permitted)for(String entry:NexaStore.smsNumber(c).split("[;,\\n]+")){
            String stored=entry.trim();if(stored.contains("|"))stored=stored.substring(stored.lastIndexOf('|')+1).trim();
            if(!stored.isEmpty()&&AppPrefs.numbersMatch(stored,sender)){permitted=true;break;}
        }
        if(!permitted||!body.toString().trim().equalsIgnoreCase(code.trim())||NexaStore.smsRateLimited(c))return;
        AppPrefs.setIgnoreManualUntil(c,System.currentTimeMillis()+6000L);
        NexaAudioController.setRingerMode(c, AudioManager.RINGER_MODE_NORMAL);
        if(AppPrefs.isTimerActive(c)){
            Intent stop=new Intent(c,SilentTimerService.class);
            stop.setAction(SilentTimerService.ACTION_STOP);
            stop.putExtra(SilentTimerService.EXTRA_RESTORE_PREVIOUS,false);
            try{if(Build.VERSION.SDK_INT>=26)c.startForegroundService(stop);else c.startService(stop);}catch(Exception ignored){}
        }
        NexaStore.addHistory(c,"اضطراری","خروج از حالت بی‌صدا با SMS معتبر");
    }
}
