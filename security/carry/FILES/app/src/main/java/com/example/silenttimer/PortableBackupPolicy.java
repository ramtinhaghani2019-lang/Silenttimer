package com.example.silenttimer;
import java.util.*;

/** Security/authentication and device-runtime state must not be cloned by portable restore. */
final class PortableBackupPolicy {
    private static final Set<String> LOCAL_NEXA=new HashSet<>(Arrays.asList(
        "vault","pin","pin_secure","recovery_code_secure","lock_enabled","bio_enabled",
        "security_auto_lock_minutes","vault_lock_on_background","account_configured","account_email",
        "email_supabase_url","email_supabase_anon","email_verified","email_otp_last_sent",
        "sms_enabled","sms_number","sms_code","sms_any_sender","last_sms_activation"));
    private static final Set<String> LOCAL_SILENT=new HashSet<>(Arrays.asList(
        "end_at","start_at","bypass_active","bypass_restore_mode","ignore_manual_until",
        "timer_previous_ringer_mode","timer_previous_ringer_mode_valid","target_ringer_mode",
        "setup_completed","launch_safety_migration_5423","theft_alarm_active","theft_last_plugged",
        "theft_plug_state_known","charge_alarm_latched","low_battery_alarm_latched"));
    static boolean local(int section,String key){
        if(section==0)return LOCAL_NEXA.contains(key)||key.startsWith("pin_")||key.startsWith("recovery_")||
            key.startsWith("email_")||key.startsWith("sms_")||key.startsWith("security_")||key.startsWith("bio_");
        if(section==3)return !("cards".equals(key)||"links".equals(key)||"active_preset".equals(key));
        if(section==4)return !("rows".equals(key)||"manual".equals(key));
        return section==1&&LOCAL_SILENT.contains(key);
    }
    static <T> Map<String,T> portable(int section,Map<String,T> values){
        Map<String,T> result=new HashMap<>();
        for(Map.Entry<String,T> x:values.entrySet())if(!local(section,x.getKey()))result.put(x.getKey(),x.getValue());
        return result;
    }
    static void preserveLocal(int section,Map<String,?> current,Map<String,Object> target){
        for(Map.Entry<String,?> e:current.entrySet())if(local(section,e.getKey()))target.put(e.getKey(),e.getValue());
    }
}
