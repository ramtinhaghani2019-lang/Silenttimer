package com.example.silenttimer;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
/** Presentation only: preserves controls, destinations and persisted timer/alert behavior. */
final class R03TimeUi {
    private R03TimeUi(){}
    static boolean enabled(Context c){return c instanceof HistoryActivity||c instanceof ProfilesActivity||c instanceof SilentHubActivity||c instanceof SmartSilentActivity||c instanceof WeatherActivity;}
    static LinearLayout metric(Context c,String label,String value,int color){
        LinearLayout tile=R03HomeUi.panel(c,false);
        tile.addView(R03HomeUi.secondary(c,label),UiKit.matchWrap(c,0,5));
        TextView amount=R03HomeUi.heading(c,value);
        amount.setTextSize(18);amount.setTextColor(R03PlannerUi.plannerTone(c,color));
        tile.addView(amount);tile.setMinimumHeight(UiKit.dp(c,85));
        return tile;
    }
    static ScrollView dialogScroll(Context c,View fields){
        ScrollView sc=new ScrollView(c);sc.setFillViewport(false);sc.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(fields);return sc;
    }
    static Switch styledSwitch(Context c){
        Switch s=UiKit.styledSwitch(c);s.setTextColor(R03HomeUi.text(c));
        int[][] states={{android.R.attr.state_checked},{-android.R.attr.state_checked}};
        s.setThumbTintList(new ColorStateList(states,new int[]{R03HomeUi.accent(c),R03HomeUi.muted(c)}));
        s.setTrackTintList(new ColorStateList(states,new int[]{UiKit.withAlpha(R03HomeUi.accent(c),0xA5),UiKit.withAlpha(R03HomeUi.muted(c),0x75)}));
        return s;
    }
    static TextView navCard(Context c,String icon,String title,String subtitle){
        TextView t=R03HomeUi.heading(c,icon+"  "+title+"\n"+subtitle);
        t.setMaxLines(Integer.MAX_VALUE);
        t.setPadding(UiKit.dp(c,14),UiKit.dp(c,12),UiKit.dp(c,14),UiKit.dp(c,12));
        t.setMinHeight(UiKit.dp(c,56));t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setBackground(R03PageUi.card(c));R03HomeUi.destination(c,t,title+"، "+subtitle,R03HomeUi.accent(c));
        return t;
    }
    static LinearLayout bottomNav(Context c,int selected,View.OnClickListener home,View.OnClickListener today,View.OnClickListener add,View.OnClickListener history){
        LinearLayout outer=R03HomeUi.panel(c,false);outer.setPadding(UiKit.dp(c,3),UiKit.dp(c,4),UiKit.dp(c,3),UiKit.dp(c,4));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] labels={"خانه","امروز","ثبت سریع","خط زمانی","بیشتر"};
        String[] icons={"home","today","quick","timeline","modules"};
        View.OnClickListener[] actions={home,today,add,history,v->c.startActivity(new Intent(c,ModulesActivity.class))};
        boolean scroll=R03HomeUi.shouldStack(c);
        for(int i=0;i<labels.length;i++){
            boolean active=i==selected;
            LinearLayout tab=new LinearLayout(c);tab.setOrientation(LinearLayout.VERTICAL);tab.setGravity(Gravity.CENTER);
            tab.setMinimumHeight(UiKit.dp(c,62));
            if(active)tab.setBackground(R03PageUi.surface(c,R03HomeUi.primaryFill(c),R03HomeUi.primaryStroke(c),14));
            int tint=active?R03HomeUi.primaryInk(c):R03HomeUi.accent(c);
            NexaOutlineIcon glyph=new NexaOutlineIcon(c,icons[i],tint);glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(glyph,new LinearLayout.LayoutParams(UiKit.dp(c,24),UiKit.dp(c,24)));
            TextView label=R03HomeUi.secondary(c,labels[i]);label.setGravity(Gravity.CENTER);label.setTextColor(active?R03HomeUi.primaryInk(c):R03HomeUi.text(c));
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(label,UiKit.matchWrap(c,4,0));tab.setSelected(active);
            R03HomeUi.destination(c,tab,labels[i],R03HomeUi.accent(c));tab.setOnClickListener(actions[i]);
            row.addView(tab,scroll?new LinearLayout.LayoutParams(UiKit.dp(c,104),-2):new LinearLayout.LayoutParams(0,-2,1f));
        }
        if(scroll){HorizontalScrollView sc=new HorizontalScrollView(c);sc.setFillViewport(true);sc.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(row);outer.addView(sc);}
        else outer.addView(row);
        return outer;
    }
}
