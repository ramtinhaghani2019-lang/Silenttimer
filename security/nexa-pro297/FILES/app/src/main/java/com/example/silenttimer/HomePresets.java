package com.example.silenttimer;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import java.util.Arrays;

/** Presets are independent of the saved custom card and shortcut order. */
final class HomePresets {
    static final String KEY="active_preset";
    enum Mode {
        CUSTOM("custom","چیدمان من","",""),
        PERSONAL("personal","شخصی","day,attention,links,timer,finance","today,reminders,quick,lists"),
        MONEY("money","مالی","finance,links,attention,day","ledger,bills,assets,docs"),
        WORK("work","مدیریتی","attention,day,links,finance","lists,timeline,quick,docs,reminders,ledger,bills,modules"),
        HEALTH("health","سلامت","day,links,attention,timer","medicine,reminders,today,timeline"),
        MINIMAL("minimal","مینیمال","links,attention","quick,modules");
        final String id,title,cards,links;
        Mode(String id,String title,String cards,String links){
            this.id=id;this.title=title;this.cards=cards;this.links=links;
        }
        HomeLayout resolve(Context c){
            if(this==CUSTOM)return HomeLayout.load(c);
            HomeLayout result=new HomeLayout(cards,links);
            result.cards.hidden.clear();
            result.links.hidden.clear();
            for(String key:HomeLayout.CARDS)if(!Arrays.asList(cards.split(",")).contains(key))result.cards.hidden.add(key);
            for(String key:HomeLayout.ICONS)if(!Arrays.asList(links.split(",")).contains(key))result.links.hidden.add(key);
            return result;
        }
    }
    static Mode active(Context c){
        Object id=c.getSharedPreferences(HomeLayout.STORE,0).getAll().get(KEY);
        for(Mode mode:Mode.values())if(mode.id.equals(id))return mode;
        return Mode.CUSTOM;
    }
    static HomeLayout select(Context c,Mode mode){
        c.getSharedPreferences(HomeLayout.STORE,0).edit().putString(KEY,mode.id).apply();
        return mode.resolve(c);
    }
    /** All six layouts remain visible in a responsive grid; no hidden horizontal choices. */
    static int columns(float widthDp,float fontScale){
        if(!Float.isFinite(widthDp)||!Float.isFinite(fontScale)||widthDp<260f||fontScale>1.5f)return 1;
        return widthDp>=360f&&fontScale<=1.15f?3:2;
    }
    static final class Picker {
        final LinearLayout strip;
        final Button[] choices=new Button[Mode.values().length];
        Picker(Context c,HomeLayout.Apply apply){
            this(c,apply,c.getResources().getDisplayMetrics().widthPixels/Math.max(0.1f,c.getResources().getDisplayMetrics().density),
                c.getResources().getConfiguration().fontScale);
        }
        Picker(Context c,HomeLayout.Apply apply,float widthDp,float fontScale){
            strip=new LinearLayout(c);strip.setOrientation(LinearLayout.VERTICAL);
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            strip.setContentDescription("چیدمان صفحهٔ اصلی");
            android.widget.TextView label=c instanceof MainActivity?R03HomeUi.heading(c,"چیدمان صفحهٔ اصلی"):UiKit.sectionTitle(c,"چیدمان صفحهٔ اصلی");
            label.setTextSize(13);strip.addView(label,UiKit.matchWrap(c,0,5));
            int cols=columns(widthDp,fontScale);LinearLayout row=null;
            for(Mode m:Mode.values()){
                if(m.ordinal()%cols==0){
                    row=new LinearLayout(c);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                    strip.addView(row,UiKit.matchWrap(c,0,4));
                }
                Button b=choices[m.ordinal()]=c instanceof MainActivity?R03HomeUi.button(c,m.title,false):UiKit.secondaryButton(c,m.title);
                b.setTextSize(13);b.setMinHeight(UiKit.dp(c,48));b.setSingleLine(false);
                b.setPadding(UiKit.dp(c,5),UiKit.dp(c,6),UiKit.dp(c,5),UiKit.dp(c,6));
                b.setOnClickListener(v->{
                    HomeLayout h=select(c,m);
                    mark(m);
                    apply.changed(h);
                });
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);
                if(m.ordinal()%cols!=0)lp.setMarginStart(UiKit.dp(c,4));
                row.addView(b,lp);
            }
            mark(active(c));
        }
        void mark(Mode selected){
            for(Mode mode:Mode.values()){
                boolean current=mode==selected;
                Button b=choices[mode.ordinal()];
                b.setSelected(current);
                if(b.getContext() instanceof MainActivity)R03HomeUi.preset(b.getContext(),b,current);
                else b.setTextColor(current?UiKit.GOLD:UiKit.TEXT);
                String text=(current?"✓ ":"")+mode.title;
                b.setText(text);
                b.setContentDescription("قالب "+mode.title+(current?"، فعال":""));
            }
        }
    }
}
