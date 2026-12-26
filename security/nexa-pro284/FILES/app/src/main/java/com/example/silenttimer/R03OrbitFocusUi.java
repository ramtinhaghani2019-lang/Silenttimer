package com.example.silenttimer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Presentation only: shared two-theme focus and emergency surfaces. */
final class R03OrbitFocusUi {
    private R03OrbitFocusUi() {}

    static LinearLayout metrics(Context c,String title,String[] names,String[] values){
        if(names.length!=values.length)throw new IllegalArgumentException("Metric labels and values");
        LinearLayout host=R03OrbitHomeUi.agenda(c);
        host.setMinimumHeight(0);
        host.addView(R03OrbitHomeUi.agendaText(c,title,true,18),UiKit.matchWrap(c,0,9));
        for(int i=0;i<names.length;i++){
            LinearLayout row=new LinearLayout(c); row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(UiKit.dp(c,40));
            TextView label=R03OrbitHomeUi.agendaText(c,names[i],false,13);
            row.addView(label,new LinearLayout.LayoutParams(0,-2,1.3f));
            TextView value=R03OrbitHomeUi.agendaText(c,values[i],true,17);
            value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(0,-2,1f);
            vp.setMarginStart(UiKit.dp(c,8));row.addView(value,vp);
            host.addView(row,UiKit.matchWrap(c,2,2));
        }
        return host;
    }

    static LinearLayout route(Context c,String title,String detail){
        LinearLayout row=R03OrbitInternalUi.panel(c);
        row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy=new LinearLayout(c);copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(R03OrbitInternalUi.heading(c,title),UiKit.matchWrap(c));
        copy.addView(R03OrbitInternalUi.note(c,detail),UiKit.matchWrap(c,5,0));
        row.addView(copy,new LinearLayout.LayoutParams(0,-2,1f));
        TextView arrow=R03OrbitHomeUi.heroTitle(c,"←",22);arrow.setTextColor(R03OrbitHomeUi.actionColor(c));arrow.setGravity(Gravity.CENTER);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(UiKit.dp(c,30),-2);ap.setMarginStart(UiKit.dp(c,8));row.addView(arrow,ap);
        R03HomeUi.destination(c,row,title+"، "+detail,R03OrbitHomeUi.actionColor(c));
        return row;
    }

    static TextView chip(Context c,String label,boolean active){
        TextView v=R03OrbitHomeUi.heroTitle(c,label,14);v.setGravity(Gravity.CENTER);v.setMinimumHeight(UiKit.dp(c,48));
        v.setPadding(UiKit.dp(c,4),UiKit.dp(c,8),UiKit.dp(c,4),UiKit.dp(c,8));
        if(active){
            v.setTextColor(R03Appearance.isOrbit(c)?Color.WHITE:R03OrbitHomeUi.INK);
            v.setBackground(R03OrbitInternalUi.surface(c,R03Appearance.isOrbit(c)?R03OrbitHomeUi.BLUE:R03OrbitHomeUi.buttonFirst(c),R03Appearance.isOrbit(c)?R03OrbitHomeUi.PURPLE:R03OrbitHomeUi.buttonSecond(c),R03OrbitHomeUi.heroBorder(c),14));
        }else v.setBackground(R03OrbitInternalUi.surface(c,R03OrbitHomeUi.panelColor(c),R03OrbitHomeUi.panelColor(c),R03OrbitHomeUi.border(c),14));
        v.setSelected(active);R03HomeUi.destination(c,v,label,R03OrbitHomeUi.actionColor(c));return v;
    }

    static EditText field(Context c,EditText v,String hint){
        UiKit.styleField(c,v,hint);
        v.setTextColor(R03OrbitHomeUi.titleColor(c));v.setHintTextColor(R03OrbitHomeUi.noteColor(c));
        v.setBackground(R03OrbitInternalUi.surface(c,R03OrbitHomeUi.bg(c),R03OrbitHomeUi.bg(c),R03OrbitHomeUi.border(c),13));
        v.setMinimumHeight(UiKit.dp(c,48));return v;
    }

    static TextView fieldLabel(Context c,String title){
        TextView v=R03OrbitInternalUi.note(c,title);v.setTextColor(R03OrbitHomeUi.titleColor(c));v.setPadding(0,UiKit.dp(c,6),0,UiKit.dp(c,3));return v;
    }

    static Button secondary(Context c,String title){
        Button b=R03OrbitInternalUi.button(c,title,false);
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{R03OrbitHomeUi.noteColor(c),R03OrbitHomeUi.titleColor(c)}));
        return b;
    }
}
