package com.example.silenttimer;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Orbit internal-page presentation. No preference writes, data or permission operations. */
final class R03OrbitInternalUi {
    private R03OrbitInternalUi(){}
    static LinearLayout panel(Context c){return R03OrbitHomeUi.panel(c,false);}
    static TextView heading(Context c,String label){return R03OrbitHomeUi.heroTitle(c,label,16);}
    static TextView note(Context c,String label){TextView v=R03OrbitHomeUi.heroDetail(c,label);v.setTextSize(13.5f);return v;}
    static GradientDrawable surface(Context c,int a,int b,int edge,int r){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TR_BL,new int[]{a,b});
        d.setCornerRadius(UiKit.dp(c,r));d.setStroke(UiKit.dp(c,1),edge);return d;
    }
    static Button button(Context c,String label,boolean primary){
        Button b=R03OrbitHomeUi.heroButton(c,label);
        b.setMinHeight(UiKit.dp(c,48));b.setMinimumHeight(UiKit.dp(c,48));
        b.setTextSize(13.5f);b.setSingleLine(false);
        if(primary){boolean orbit=R03Appearance.isOrbit(c);b.setTextColor(orbit?Color.WHITE:R03OrbitHomeUi.INK);b.setBackground(surface(c,orbit?R03OrbitHomeUi.BLUE:R03OrbitHomeUi.buttonFirst(c),orbit?R03OrbitHomeUi.PURPLE:R03OrbitHomeUi.buttonSecond(c),R03OrbitHomeUi.heroBorder(c),15));}
        else if("حذف".equals(label))b.setTextColor(R03HomeUi.negative(c));
        UiKit.touchFeedback(c,b,R03OrbitHomeUi.actionColor(c),15);
        return b;
    }
    static Switch toggle(Context c){
        Switch s=UiKit.styledSwitch(c);s.setTextColor(R03OrbitHomeUi.titleColor(c));s.setTypeface(UiKit.appFace(c,false));
        s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);s.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        s.setTextSize(14);s.setSingleLine(false);s.setSwitchPadding(UiKit.dp(c,10));
        int[][] states={{android.R.attr.state_checked},{-android.R.attr.state_checked}};
        int active=R03OrbitHomeUi.actionColor(c),inactive=R03HomeUi.dark(c)?0xFF8C9ABB:0xFF607193;
        s.setThumbTintList(new ColorStateList(states,new int[]{active,inactive}));
        s.setTrackTintList(new ColorStateList(states,new int[]{UiKit.withAlpha(active,0xA5),UiKit.withAlpha(inactive,0x70)}));
        return s;
    }
    static LinearLayout header(Context c,String title,View.OnClickListener back){
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button nav=button(c,"→",false);nav.setContentDescription("بازگشت");nav.setTextSize(23);nav.setMinWidth(UiKit.dp(c,48));nav.setMinimumWidth(UiKit.dp(c,48));nav.setPadding(0,0,0,0);nav.setOnClickListener(back);
        row.addView(nav,new LinearLayout.LayoutParams(UiKit.dp(c,48),UiKit.dp(c,48)));
        TextView name=R03OrbitHomeUi.heroTitle(c,title,20);name.setSingleLine(false);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMarginStart(UiKit.dp(c,12));row.addView(name,lp);
        return row;
    }
    static LinearLayout summary(Context c,int contacts,boolean allowed,boolean missed){
        LinearLayout host=panel(c);host.setBackground(surface(c,R03OrbitHomeUi.heroFirst(c),R03OrbitHomeUi.heroSecond(c),R03OrbitHomeUi.heroBorder(c),23));
        host.setPadding(UiKit.dp(c,14),UiKit.dp(c,13),UiKit.dp(c,14),UiKit.dp(c,13));
        host.addView(R03OrbitHomeUi.agendaText(c,"در یک نگاه",true,16));
        LinearLayout first=new LinearLayout(c);first.setGravity(Gravity.CENTER_VERTICAL);first.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView label=R03OrbitHomeUi.agendaText(c,"مخاطبان مجاز",false,13);first.addView(label,new LinearLayout.LayoutParams(0,-2,1f));
        TextView total=R03OrbitHomeUi.agendaText(c,R03HomeUi.faDigits(String.valueOf(contacts)),true,29);first.addView(total);
        host.addView(first,UiKit.matchWrap(c,7,9));
        boolean stack=R03HomeUi.compactGridNeedsStack(c);
        LinearLayout row=new LinearLayout(c);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);row.setOrientation(stack?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        LinearLayout a=status(c,"زنگ مجاز",allowed),b=status(c,"اعلان تماس",missed);
        if(stack){row.addView(a,UiKit.matchWrap(c,0,7));row.addView(b,UiKit.matchWrap(c));}
        else {LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginEnd(UiKit.dp(c,6));row.addView(a,lp);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
        host.addView(row,UiKit.matchWrap(c));return host;
    }
    private static LinearLayout status(Context c,String title,boolean enabled){
        LinearLayout p=new LinearLayout(c);p.setOrientation(LinearLayout.VERTICAL);p.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        p.setPadding(UiKit.dp(c,10),UiKit.dp(c,8),UiKit.dp(c,10),UiKit.dp(c,8));p.setBackground(surface(c,R03Appearance.isOrbit(c)?0xFF244279:0xFF142B3F,R03Appearance.isOrbit(c)?0xFF333B7C:0xFF071827,R03Appearance.isOrbit(c)?0xFF688ACD:0xFF9C7942,14));
        p.addView(R03OrbitHomeUi.agendaText(c,title,false,12.5f),UiKit.matchWrap(c));
        TextView value=R03OrbitHomeUi.agendaText(c,enabled?"روشن":"خاموش",true,15);value.setTextColor(enabled?0xFFB7F8D8:R03OrbitHomeUi.PALE);
        p.addView(value,UiKit.matchWrap(c,4,0));return p;
    }
    static LinearLayout contact(Context c,String displayName,String number){
        LinearLayout card=panel(c);card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout info=new LinearLayout(c);info.setOrientation(LinearLayout.VERTICAL);
        TextView name=heading(c,displayName==null||displayName.trim().isEmpty()?"بدون نام":displayName.trim());
        info.addView(name,UiKit.matchWrap(c));TextView phone=note(c,number==null?"":number);
        phone.setTextDirection(View.TEXT_DIRECTION_LTR);phone.setGravity(Gravity.START);info.addView(phone,UiKit.matchWrap(c,5,0));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginEnd(UiKit.dp(c,8));card.addView(info,lp);
        card.setContentDescription("مخاطب مجاز: "+name.getText());return card;
    }
    static LinearLayout empty(Context c){
        LinearLayout card=panel(c);card.setGravity(Gravity.CENTER);TextView title=heading(c,"هنوز شماره‌ای ثبت نشده");title.setGravity(Gravity.CENTER);card.addView(title);
        TextView hint=note(c,"برای عبور تماس‌های ضروری از حالت سکوت، مخاطب اضافه کن.");hint.setGravity(Gravity.CENTER);card.addView(hint,UiKit.matchWrap(c,8,0));return card;
    }
    /** Keep the original internal-page five destinations/callbacks, not the home-only routes. */
    static LinearLayout bottomNav(Context c,View.OnClickListener home,View.OnClickListener today,View.OnClickListener add,View.OnClickListener history){
        LinearLayout nav=panel(c);nav.setOrientation(LinearLayout.HORIZONTAL);nav.setGravity(Gravity.CENTER_VERTICAL);nav.setPadding(UiKit.dp(c,3),UiKit.dp(c,5),UiKit.dp(c,3),UiKit.dp(c,5));
        String[] names={"خانه","امروز","ثبت سریع","خط زمانی","بیشتر"};
        String[] icons={"home","today","quick","timeline","modules"};
        View.OnClickListener[] actions={home,today,add,history,v->c.startActivity(new Intent(c,ModulesActivity.class))};
        for(int i=0;i<names.length;i++){
            LinearLayout tab=new LinearLayout(c);tab.setOrientation(LinearLayout.VERTICAL);tab.setGravity(Gravity.CENTER);tab.setMinimumHeight(UiKit.dp(c,52));tab.setPadding(UiKit.dp(c,1),UiKit.dp(c,3),UiKit.dp(c,1),UiKit.dp(c,3));
            NexaOutlineIcon icon=new NexaOutlineIcon(c,icons[i],i==2?R03OrbitHomeUi.INK:R03OrbitHomeUi.actionColor(c));
            if(i==2){FrameLayout f=new FrameLayout(c);f.setBackground(surface(c,R03OrbitHomeUi.buttonFirst(c),R03OrbitHomeUi.buttonSecond(c),R03OrbitHomeUi.heroBorder(c),13));f.addView(icon,new FrameLayout.LayoutParams(UiKit.dp(c,22),UiKit.dp(c,22),Gravity.CENTER));tab.addView(f,new LinearLayout.LayoutParams(UiKit.dp(c,32),UiKit.dp(c,30)));}
            else tab.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(c,22),UiKit.dp(c,24)));
            TextView label=note(c,names[i]);label.setTextSize(10.5f);label.setGravity(Gravity.CENTER);label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(label,UiKit.matchWrap(c,4,0));R03HomeUi.destination(c,tab,names[i]+"، باز کردن",R03OrbitHomeUi.actionColor(c));tab.setOnClickListener(actions[i]);
            nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1f));
        }
        return nav;
    }
}
