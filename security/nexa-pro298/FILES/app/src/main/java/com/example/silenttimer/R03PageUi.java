package com.example.silenttimer;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
/** R03 appearance for the migrated agenda/directory pages. No global palette writes. */
final class R03PageUi {
    private R03PageUi(){}
    static boolean enabled(Context c){return c instanceof TodayActivity||c instanceof TimelineActivity||c instanceof ModulesActivity;}
    static void applyWindow(Activity a){R03HomeUi.applyWindow(a);}
    static GradientDrawable surface(Context c,int fill,int outline,int radius){
        GradientDrawable g=UiKit.rounded(c,fill,radius);
        if(outline!=0)g.setStroke(UiKit.dp(c,1),outline);return g;
    }
    static GradientDrawable screenBackground(Context c){return surface(c,R03HomeUi.bg(c),0,0);}
    static GradientDrawable card(Context c){return surface(c,R03HomeUi.cardColor(c),R03HomeUi.border(c),18);}
    static GradientDrawable field(Context c){return surface(c,R03HomeUi.subColor(c),R03HomeUi.border(c),13);}
    static GradientDrawable overdueCard(Context c){return surface(c,R03HomeUi.cardColor(c),R03HomeUi.negative(c),18);}
    static int tone(Context c,int legacy){
        if(!enabled(c))return legacy;
        if(legacy==UiKit.RED||legacy==UiKit.PINK)return R03HomeUi.negative(c);
        if(legacy==UiKit.GREEN||legacy==UiKit.TEAL)return R03HomeUi.positive(c);
        if(legacy==UiKit.MUTED)return R03HomeUi.muted(c);
        return R03HomeUi.accent(c);
    }
    static TextView muted(Context c,String label){return R03HomeUi.secondary(c,label);}
    static TextView sectionTitle(Context c,String label){return R03HomeUi.heading(c,label);}
    static LinearLayout cardLayout(Context c){return R03HomeUi.panel(c,false);}
    static LinearLayout colorfulCardLayout(Context c,int variant){return cardLayout(c);}
    static Button primaryButton(Context c,String label){return R03HomeUi.button(c,label,true);}
    static Button secondaryButton(Context c,String label){return R03HomeUi.button(c,label,false);}
    static TextView chip(Context c,String label,boolean chosen){
        TextView v=muted(c,label);v.setTextColor(chosen?R03HomeUi.primaryInk(c):R03HomeUi.text(c));
        v.setTextSize(13);v.setGravity(Gravity.CENTER);v.setMinHeight(UiKit.dp(c,48));
        v.setPadding(UiKit.dp(c,12),UiKit.dp(c,5),UiKit.dp(c,12),UiKit.dp(c,5));
        v.setBackground(surface(c,chosen?R03HomeUi.primaryFill(c):R03HomeUi.cardColor(c),
                chosen?R03HomeUi.primaryStroke(c):R03HomeUi.border(c),22));
        v.setFocusable(true);v.setSelected(chosen);UiKit.touchFeedback(c,v,R03HomeUi.accent(c),22);return v;
    }
    static LinearLayout header(Context c,String label,View.OnClickListener back){
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button nav=secondaryButton(c,"→");nav.setContentDescription("بازگشت");nav.setOnClickListener(back);
        nav.setMinWidth(UiKit.dp(c,48));nav.setMinimumWidth(UiKit.dp(c,48));nav.setTextSize(22);
        nav.setPadding(0,0,0,0);row.addView(nav,new LinearLayout.LayoutParams(UiKit.dp(c,48),UiKit.dp(c,48)));
        TextView title=sectionTitle(c,label);title.setTextSize(22f);title.setMaxLines(2);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(UiKit.dp(c,9));row.addView(title,lp);
        return row;
    }
    static TextView emptyState(Context c,String title,String detail){
        TextView v=muted(c,title+(detail==null||detail.isEmpty()?"":"\n"+detail));v.setTextColor(R03HomeUi.text(c));
        v.setGravity(Gravity.CENTER);v.setTextSize(14f);v.setPadding(UiKit.dp(c,18),UiKit.dp(c,18),UiKit.dp(c,18),UiKit.dp(c,18));
        v.setBackground(card(c));return v;
    }
    static LinearLayout collapsible(Context c,String key,String title,String subtitle,int variant,boolean important,View content){
        LinearLayout outer=cardLayout(c);
        outer.setPadding(UiKit.dp(c,11),UiKit.dp(c,7),UiKit.dp(c,11),UiKit.dp(c,8));
        android.content.SharedPreferences prefs=c.getSharedPreferences("nexa_ui_sections",Context.MODE_PRIVATE);
        boolean pinned=important||prefs.getBoolean(key+"_pinned",false);
        boolean open=important||prefs.getBoolean(key+"_open",false)||pinned;
        LinearLayout head=new LinearLayout(c);head.setGravity(Gravity.CENTER_VERTICAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);head.setMinimumHeight(UiKit.dp(c,48));
        TextView tt=sectionTitle(c,title);tt.setTextSize(15f);tt.setMaxLines(2);head.addView(tt,new LinearLayout.LayoutParams(0,-2,1f));
        TextView arrow=new TextView(c);arrow.setText(open?"⌃":"⌄");arrow.setTextColor(R03HomeUi.muted(c));
        arrow.setTextSize(20);arrow.setGravity(Gravity.CENTER);
        head.addView(arrow,new LinearLayout.LayoutParams(UiKit.dp(c,40),UiKit.dp(c,44)));
        outer.addView(head);
        LinearLayout body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);
        if(subtitle!=null&&!subtitle.trim().isEmpty()){
            TextView detail=muted(c,subtitle);detail.setTextSize(12.5f);
            body.addView(detail,UiKit.matchWrap(c,0,9));
        }
        body.addView(content);body.setVisibility(open?View.VISIBLE:View.GONE);
        if(!important){
            TextView pin=muted(c,pinned?"✓ همیشه باز":"○ همیشه باز");
            pin.setTextSize(13f);pin.setMinHeight(UiKit.dp(c,48));pin.setFocusable(true);
            pin.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);pin.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            pin.setContentDescription("ثابت نگه داشتن بخش "+title);
            body.addView(pin,UiKit.matchWrap(c,8,0));
            pin.setOnClickListener(v->{boolean now=!prefs.getBoolean(key+"_pinned",false);
                prefs.edit().putBoolean(key+"_pinned",now).apply();
                pin.setText(now?"✓ همیشه باز":"○ همیشه باز");
                if(now){body.setVisibility(View.VISIBLE);arrow.setText("⌃");
                    prefs.edit().putBoolean(key+"_open",true).apply();}
            });
        }
        outer.addView(body);
        if(!important){
            head.setClickable(true);head.setFocusable(true);
            head.setContentDescription((open?"بستن":"باز کردن")+" بخش "+title);
            UiKit.touchFeedback(c,head,R03HomeUi.accent(c),12);
            head.setOnClickListener(v->{boolean now=body.getVisibility()!=View.VISIBLE;
                body.setVisibility(now?View.VISIBLE:View.GONE);
                arrow.setText(now?"⌃":"⌄");
                head.setContentDescription((now?"بستن":"باز کردن")+" بخش "+title);
                prefs.edit().putBoolean(key+"_open",now).apply();});
        }
        return outer;
    }
}
