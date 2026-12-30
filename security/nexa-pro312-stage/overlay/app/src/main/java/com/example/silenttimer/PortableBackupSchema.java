package com.example.silenttimer;

import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Explicit schema for known portable keys, including on an empty destination. */
final class PortableBackupSchema {
    private static final Set<String> NEXA_BOOLEAN=set("emergency_card_enabled market_auto_migration_237 market_last_attempt_ok profiles_initialized");
    private static final Set<String> NEXA_INT=set("market_refresh_mode");
    private static final Set<String> NEXA_LONG=set("iran_market_updated market_last_attempt market_updated");
    private static final Set<String> NEXA_TEXT=set("account_name account_phone emergency_label1 emergency_label2 emergency_name emergency_note emergency_phone1 emergency_phone2 iran_bahar iran_emami iran_eur iran_gerami iran_gold18 iran_gold24 iran_half iran_market_source iran_ounce iran_quarter iran_usd market_copper market_eur market_gold market_silver market_source_fx market_source_metals unlock_note usd_toman");
    private static final Set<String> NEXA_RECORDS=set("assets bank_cards bills cases doctors documents fuels history home_items iran_market_history ledger_entries ledger_parties medicine_dose_logs medicines profiles reminders schedules services shopping shopping_lists shopping_receipts shopping_sellers todos vehicles");
    private static final Set<String> NEXA_NAMES=set("asset_types case_courts case_lawyers custom_categories garage_categories shopping_categories vault_groups");
    private static final Set<String> SILENT_BOOLEAN=set("allowed_calls_enabled charge_alarm_enabled low_battery_alarm_enabled missed_call_guard_enabled missed_call_show_name missed_call_show_number missed_call_show_time monitoring_enabled theft_guard_enabled");
    private static final Set<String> SILENT_INT=set("charge_alarm_threshold low_battery_threshold minutes");
    private static Set<String> set(String values){return new HashSet<>(Arrays.asList(values.split(" ")));}
    private static Object require(Object value,Class<?> type){
        if(!type.isInstance(value))throw new IllegalArgumentException("Invalid preference type");
        return value;
    }
    private static Object integer(Object value){
        if(value instanceof Integer)return value;
        if(value instanceof Long && ((Long)value)>=Integer.MIN_VALUE && ((Long)value)<=Integer.MAX_VALUE)return ((Long)value).intValue();
        throw new IllegalArgumentException("Invalid integer");
    }
    private static Object longValue(Object value){
        if(value instanceof Integer)return ((Integer)value).longValue();
        return require(value,Long.class);
    }
    private static Object array(Object value,Class<?> item)throws Exception{
        String raw=(String)require(value,String.class);
        JSONArray a=new JSONArray(raw);
        for(int i=0;i<a.length();i++)require(a.get(i),item);
        return raw;
    }
    /** Unknown historical keys retain existing type-check semantics for compatibility. */
    static Object coerce(int section,String key,Object value,Object previous)throws Exception{
        if(section==0){
            if(key.startsWith("receipt_unit_lots_")){
                if(!ReceiptLotCodec.KEY.equals(key))throw new IllegalArgumentException("Unknown receipt lot schema");
                return ReceiptLotCodec.validate(value);
            }
            if(key.startsWith("cash_value_funds_")){
                if(!CashValueFundCodec.KEY.equals(key))throw new IllegalArgumentException("Unknown cash fund schema");
                return CashValueFundCodec.validate(value);
            }
            if(PersonalFinanceStore.KEY.equals(key)){String raw=(String)require(value,String.class);PersonalFinanceStore.decode(raw);return raw;}
            if(MedicineHistoryArchive.KEY.equals(key))return MedicineHistoryArchive.validate(value);
            if(NEXA_BOOLEAN.contains(key))return require(value,Boolean.class);
            if(NEXA_INT.contains(key))return integer(value);
            if(NEXA_LONG.contains(key))return longValue(value);
            if(NEXA_TEXT.contains(key))return require(value,String.class);
            if("assets".equals(key)){AssetSaleHistory.validateAll(value);return array(value,JSONObject.class);}
            if(NEXA_RECORDS.contains(key))return array(value,JSONObject.class);
            if(NEXA_NAMES.contains(key))return array(value,String.class);
            if("dismissed_tokens".equals(key))return require(value,Set.class);
        }else if(section==1){
            if(SILENT_BOOLEAN.contains(key))return require(value,Boolean.class);
            if(SILENT_INT.contains(key))return integer(value);
            if("allowed_contacts_json".equals(key))return array(value,JSONObject.class);
            if("alarm_ring_duration_ms".equals(key)){
                // AppPrefs historically tolerated numeric strings and integer representations.
                if(value instanceof String)value=Long.parseLong((String)value);
                long n=(Long)longValue(value);
                if(n!=0L&&n!=30000L&&n!=60000L&&n!=120000L&&n!=300000L)throw new IllegalArgumentException("Invalid alarm duration");
                return n;
            }
        }else if(section==2&&"items".equals(key))return OccasionRawCodec.validatePortable(value);
        if(previous instanceof Long && value instanceof Integer)value=((Integer)value).longValue();
        if(previous instanceof Float && value instanceof Number)value=((Number)value).floatValue();
        if(previous instanceof Integer && value instanceof Long && ((Long)value)>=Integer.MIN_VALUE && ((Long)value)<=Integer.MAX_VALUE)value=((Long)value).intValue();
        if(previous!=null&&!(previous instanceof Set&&value instanceof Set)&&previous.getClass()!=value.getClass())
            throw new IllegalArgumentException("Incompatible preference type");
        return value;
    }
}
