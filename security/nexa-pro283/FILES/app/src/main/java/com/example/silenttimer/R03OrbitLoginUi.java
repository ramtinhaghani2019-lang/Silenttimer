package com.example.silenttimer;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Visual-only authentication surfaces. No credentials, permissions, or authentication actions live here. */
final class R03OrbitLoginUi {
    private R03OrbitLoginUi(){}
    static void applyWindow(Activity a){
        if(R03Appearance.isOrbit(a))R03OrbitHomeUi.applyWindow(a);else UiKit.applyWindow(a);
        int mode=a.getWindow().getAttributes().softInputMode;
        a.getWindow().setSoftInputMode((mode & ~WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    static ScrollView scroll(Context c){
        ScrollView s=new ScrollView(c);
        s.setFillViewport(true);s.setClipToPadding(false);s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        s.setBackground(R03Appearance.isOrbit(c)?solid(c,R03OrbitHomeUi.bg(c),0,0):UiKit.screenBackground(c));
        return s;
    }
    static LinearLayout root(Context c, boolean center){
        LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setPadding(UiKit.dp(c,16),UiKit.dp(c,20),UiKit.dp(c,16),UiKit.dp(c,24));
        if(center)l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    static LinearLayout hero(Context c,String title,String subtitle){
        LinearLayout h=R03OrbitHomeUi.agenda(c);
        h.setMinimumHeight(0);
        h.setPadding(UiKit.dp(c,20),UiKit.dp(c,17),UiKit.dp(c,20),UiKit.dp(c,17));
        TextView word=R03OrbitHomeUi.agendaText(c,"NEXA",true,12);
        word.setTextDirection(View.TEXT_DIRECTION_LTR);word.setGravity(Gravity.START);
        word.setLetterSpacing(.18f);word.setTextColor(R03OrbitHomeUi.CYAN);
        h.addView(word,UiKit.matchWrap(c,0,9));
        h.addView(R03OrbitHomeUi.agendaText(c,title,true,23),UiKit.matchWrap(c,0,7));
        h.addView(R03OrbitHomeUi.agendaText(c,subtitle,false,13),UiKit.matchWrap(c));
        return h;
    }
    static LinearLayout panel(Context c){return R03OrbitHomeUi.panel(c,false);}
    static TextView heading(Context c,String label){return R03OrbitHomeUi.heroTitle(c,label,17);}
    static TextView note(Context c,String label){TextView v=R03OrbitHomeUi.heroDetail(c,label);v.setTextSize(13);return v;}
    static EditText field(Context c,EditText e,String hint){
        UiKit.styleField(c,e,hint);
        if(!R03Appearance.isOrbit(c))return e;
        e.setTextColor(R03OrbitHomeUi.titleColor(c));e.setHintTextColor(R03OrbitHomeUi.noteColor(c));
        e.setTextSize(16);e.setBackground(solid(c,R03HomeUi.dark(c)?0xFF202B4A:0xFFF2F5FE, R03OrbitHomeUi.border(c),14));
        e.setMinHeight(UiKit.dp(c,52));e.setMinimumHeight(UiKit.dp(c,52));return e;
    }
    static Button button(Context c,String label,boolean primary){
        if(!R03Appearance.isOrbit(c))return primary?UiKit.primaryButton(c,label):UiKit.secondaryButton(c,label);
        Button b=R03HomeUi.button(c,label,primary);
        b.setTextSize(14);b.setMinimumHeight(UiKit.dp(c,48));b.setMinHeight(UiKit.dp(c,48));
        b.setTextColor(primary?R03OrbitHomeUi.INK:R03OrbitHomeUi.titleColor(c));
        if(primary){
            GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF6DDFFD,0xFFB8AAFF});
            g.setCornerRadius(UiKit.dp(c,16));g.setStroke(UiKit.dp(c,1),0xFF8CBBED);b.setBackground(g);
        }else b.setBackground(solid(c,R03OrbitHomeUi.panelColor(c),R03OrbitHomeUi.border(c),14));
        UiKit.touchFeedback(c,b,R03OrbitHomeUi.actionColor(c),14);return b;
    }
    private static GradientDrawable solid(Context c,int fill,int edge,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(UiKit.dp(c,radius));
        if(edge!=0)g.setStroke(UiKit.dp(c,1),edge);return g;
    }
}
