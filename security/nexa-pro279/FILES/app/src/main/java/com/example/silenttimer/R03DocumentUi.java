package com.example.silenttimer;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;
/** Presentation-only scope for portfolio, case, medicine and local-file pages. */
final class R03DocumentUi {
    private R03DocumentUi(){}
    static boolean enabled(Context c){return c instanceof AssetsActivity||c instanceof CaseActivity||c instanceof MedicineActivity||c instanceof FileCenterActivity;}
    static int tone(Context c,int old){
        if(!enabled(c))return old;
        return translate(c,old);
    }
    static int translate(Context c,int old){
        if(old==UiKit.TEXT)return R03HomeUi.text(c);
        if(old==UiKit.RED||old==UiKit.PINK)return R03HomeUi.negative(c);
        if(old==UiKit.GREEN||old==UiKit.TEAL)return R03HomeUi.positive(c);
        if(old==UiKit.MUTED)return R03HomeUi.muted(c);
        if(old==UiKit.GOLD||old==UiKit.ORANGE)return R03HomeUi.dark(c)?0xFFF4CB85:0xFF815814;
        return R03HomeUi.accent(c);
    }
    static LinearLayout metric(Context c,String title,String value,int color){
        LinearLayout tile=UiKit.financialMetric(c,title,value,color);
        if(enabled(c)){
            tile.setBackground(R03PageUi.card(c));
            View v=tile.getChildAt(1);
            if(v instanceof TextView)((TextView)v).setTextColor(tone(c,color));
        }
        return tile;
    }
}
