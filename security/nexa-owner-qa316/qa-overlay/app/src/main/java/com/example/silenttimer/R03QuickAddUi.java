package com.example.silenttimer;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Scoped quick-entry appearance; never writes theme preferences or user records. */
final class R03QuickAddUi {
    private R03QuickAddUi(){}
    static AlertDialog.Builder dialog(Context c){
        return NexaOwnerQaPilotCapture.alert(c,R03HomeUi.dark(c)?
                android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    static EditText field(Context c,String hint){
        EditText e=UiKit.styleField(c,new EditText(c),hint);
        e.setBackground(R03PageUi.field(c));
        e.setTextColor(R03HomeUi.text(c));e.setHintTextColor(R03HomeUi.muted(c));
        e.setMinimumHeight(UiKit.dp(c,48));e.setMinHeight(UiKit.dp(c,48));
        e.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return e;
    }
    static LinearLayout tile(Context c,String icon,String title,String detail,boolean stacked){
        LinearLayout tile=R03HomeUi.panel(c,false);
        tile.setOrientation(stacked?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        tile.setGravity(stacked?Gravity.CENTER_VERTICAL:Gravity.START);
        tile.setMinimumHeight(UiKit.dp(c,stacked?72:104));
        NexaOutlineIcon pict=new NexaOutlineIcon(c,icon,R03HomeUi.accent(c));
        pict.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(pict,new LinearLayout.LayoutParams(UiKit.dp(c,28),UiKit.dp(c,28)));
        LinearLayout labels=new LinearLayout(c);labels.setOrientation(LinearLayout.VERTICAL);
        labels.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView name=R03HomeUi.heading(c,title);name.setTextSize(15);
        TextView subtitle=R03HomeUi.secondary(c,detail);subtitle.setTextSize(13);
        // Keep both text blocks wrapping; don't truncate at large accessibility font settings.
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        subtitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        labels.addView(name);labels.addView(subtitle,UiKit.matchWrap(c,4,0));
        LinearLayout.LayoutParams body=new LinearLayout.LayoutParams(stacked?0:-1,-2,stacked?1f:0f);
        if(stacked)body.setMarginStart(UiKit.dp(c,10));else body.topMargin=UiKit.dp(c,8);
        tile.addView(labels,body);
        R03HomeUi.destination(c,tile,title+"؛ "+detail,R03HomeUi.accent(c));
        return tile;
    }
}
