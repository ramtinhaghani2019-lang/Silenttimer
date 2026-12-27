package com.example.silenttimer;
import android.content.Context;
import android.view.View;
import android.widget.*;
/** R03 planner-only widgets; read shared appearance, preserve legacy page styles. */
final class R03PlannerUi {
    private R03PlannerUi(){}
    /** Scope the planner migration to these activities only. */
    static boolean plannerEnabled(Context c){return c instanceof RemindersActivity||c instanceof ReminderEditActivity||c instanceof DocsActivity;}
    static boolean pageEnabled(Context c){return c instanceof PersonalFinanceActivity||c instanceof SearchActivity||c instanceof SecurityActivity||plannerEnabled(c)||R03FinanceUi.enabled(c)||R03LifeUi.enabled(c)||R03TimeUi.enabled(c)||R03EverydayUi.enabled(c)||R03PrivatePageUi.enabled(c);}
    static int plannerTone(Context c,int legacy){
        if(!pageEnabled(c))return legacy;
        if(legacy==UiKit.RED||legacy==UiKit.PINK)return R03HomeUi.negative(c);
        if(legacy==UiKit.GREEN||legacy==UiKit.TEAL)return R03HomeUi.positive(c);
        if(legacy==UiKit.MUTED)return R03HomeUi.muted(c);
        if(legacy==UiKit.GOLD||legacy==UiKit.ORANGE)return R03HomeUi.dark(c)?0xFFF4CB85:0xFF815814;
        return R03HomeUi.accent(c);
    }
    static android.app.AlertDialog.Builder plannerDialog(Context c){
        if(!pageEnabled(c))return new android.app.AlertDialog.Builder(c);
        return new android.app.AlertDialog.Builder(c,R03HomeUi.dark(c)?
                android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    static CheckBox plannerCheck(Context c){
        CheckBox b=new CheckBox(c);
        if(pageEnabled(c)){
            b.setTextColor(R03HomeUi.text(c));
            b.setButtonTintList(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_checked},{-android.R.attr.state_checked}},
                new int[]{R03HomeUi.accent(c),R03HomeUi.muted(c)}));
            b.setMinHeight(UiKit.dp(c,48));
        }
        return b;
    }
    static ArrayAdapter<String> plannerAdapter(Context c,int layout,java.util.List<String> values){
        return new ArrayAdapter<String>(c,layout,values){
            @Override public View getView(int p,View v,android.view.ViewGroup g){
                TextView t=(TextView)super.getView(p,v,g);t.setTextColor(R03HomeUi.text(c));return t;
            }
            @Override public View getDropDownView(int p,View v,android.view.ViewGroup g){
                TextView t=(TextView)super.getDropDownView(p,v,g);t.setTextColor(R03HomeUi.text(c));t.setBackgroundColor(R03HomeUi.cardColor(c));return t;
            }
        };
    }
    static Button plannerButton(Context c,String label,boolean primary,String tag){
        Button b=R03HomeUi.button(c,label,primary);b.setTag(tag);b.setMinimumHeight(UiKit.dp(c,48));
        String t=label==null?"":label;
        if(t.contains("حذف")||t.contains("پاک")||t.contains("🗑")){
            b.setTextColor(R03HomeUi.negative(c));
            b.setBackground(R03PageUi.surface(c,R03HomeUi.cardColor(c),R03HomeUi.negative(c),15));
        }
        return b;
    }
}
