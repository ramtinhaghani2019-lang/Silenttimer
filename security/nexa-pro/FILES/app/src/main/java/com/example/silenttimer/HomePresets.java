package com.example.silenttimer;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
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
    static final class Picker {
        final HorizontalScrollView strip;
        final Button[] choices=new Button[Mode.values().length];
        Picker(Context c,HomeLayout.Apply apply){
            strip=new HorizontalScrollView(c);
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            strip.setHorizontalScrollBarEnabled(true);
            strip.setContentDescription("قالب صفحه اصلی");
            LinearLayout row=new LinearLayout(c);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            strip.addView(row);
            for(Mode m:Mode.values()){
                Button b=choices[m.ordinal()]=c instanceof MainActivity?R03HomeUi.button(c,m.title,false):UiKit.secondaryButton(c,m.title);
                b.setTextSize(13);b.setMinHeight(UiKit.dp(c,48));
                b.setOnClickListener(v->{
                    HomeLayout h=select(c,m);
                    mark(m);
                    apply.changed(h);
                });
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
                lp.setMarginEnd(UiKit.dp(c,6));row.addView(b,lp);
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
            Button chosen=choices[selected.ordinal()];
            strip.post(()->{
                if(!chosen.isAttachedToWindow())return;
                int left=chosen.getLeft(),right=chosen.getRight();
                int x=strip.getScrollX(),width=strip.getWidth();
                if(left<x)strip.scrollTo(left,0);
                else if(right>x+width)strip.scrollTo(right-width,0);
            });
        }
    }
}
