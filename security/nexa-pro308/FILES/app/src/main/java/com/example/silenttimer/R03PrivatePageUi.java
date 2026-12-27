package com.example.silenttimer;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Scoped presentation adapters only. Authentication, storage and all handlers stay in their activities. */
final class R03PrivatePageUi {
    private R03PrivatePageUi(){}
    static boolean enabled(Context c){return c instanceof VaultActivity||c instanceof SettingsActivity||c instanceof AppearanceActivity;}
    static Switch styledSwitch(Context c){return R03TimeUi.styledSwitch(c);}
    static int tone(Context c,int old){
        if(!enabled(c))return old;
        if(old==UiKit.TEXT)return R03HomeUi.text(c);
        if(old==UiKit.MUTED)return R03HomeUi.muted(c);
        return R03PlannerUi.plannerTone(c,old);
    }
    static LinearLayout settingsRow(Context c,String mark,String title,String detail){
        // Keep the existing directory structure (including the arrow at index 2).
        LinearLayout row=UiKit.settingsDirectoryRow(c,mark,title,detail);
        LinearLayout words=(LinearLayout)row.getChildAt(1);
        ((TextView)words.getChildAt(0)).setTextColor(R03HomeUi.text(c));
        ((TextView)words.getChildAt(1)).setTextColor(R03HomeUi.muted(c));
        ((TextView)row.getChildAt(2)).setTextColor(R03HomeUi.muted(c));
        return row;
    }
    static LinearLayout vaultGroup(Context c,String key,String title,String detail,int variant,boolean important,android.view.View content){
        // The original helper still owns expansion, pinning and all preference callbacks.
        LinearLayout group=UiKit.collapsible(c,key,title,detail,variant,important,content);
        LinearLayout heading=(LinearLayout)group.getChildAt(0);
        ((TextView)heading.getChildAt(1)).setTextColor(R03HomeUi.muted(c));
        // Scoped measured Vault pin target; expansion and pin callbacks stay in UiKit.
        if(!important&&group.getChildCount()>1&&group.getChildAt(1) instanceof LinearLayout){
            LinearLayout body=(LinearLayout)group.getChildAt(1);
            if(body.getChildCount()>0){
                android.view.View pin=body.getChildAt(body.getChildCount()-1);
                if(pin instanceof TextView&&("ثابت نگه داشتن بخش "+title).contentEquals(pin.getContentDescription()==null?"":pin.getContentDescription())){
                    ((TextView)pin).setMinHeight(UiKit.dp(c,48));
                    pin.setMinimumHeight(UiKit.dp(c,48));
                }
            }
        }
        return group;
    }
}
