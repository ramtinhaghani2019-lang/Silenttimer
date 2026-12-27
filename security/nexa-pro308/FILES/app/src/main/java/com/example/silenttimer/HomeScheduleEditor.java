package com.example.silenttimer;

import android.app.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import static com.example.silenttimer.HomeSchedule.*;

final class HomeScheduleEditor {
    final Activity c;
    final HomeSchedule draft;
    final LinearLayout body;
    final ScrollView scroll;
    HomeScheduleEditor(Activity a){
        c=a;draft=load(c);
        scroll=new ScrollView(c);
        body=new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setBackgroundColor(c instanceof AppearanceActivity?R03HomeUi.bg(c):0xff102236);
        int pad=UiKit.dp(c,12);body.setPadding(pad,pad,pad,pad);
        scroll.addView(body);render();
    }
    static String clock(int t){return String.format(Locale.US,"%02d:%02d",t/60,t%60);}
    static String days(Rule r){
        List<String> selected=new ArrayList<>();
        for(int i=0;i<7;i++)if(r.day(i))selected.add(DAYS[i]);
        return r.days==127?"هر روز":android.text.TextUtils.join("، ",selected);
    }
    Button button(LinearLayout parent,String text,View.OnClickListener action){
        Button b=UiKit.secondaryButton(c,text);
        b.setSingleLine(false);b.setMaxLines(5);b.setOnClickListener(action);
        parent.addView(b,UiKit.matchWrap(c,2,4));return b;
    }
    void time(Rule r,boolean start){
        int t=start?r.start:r.end;
        new TimePickerDialog(c,(v,h,m)->{
            if(start)r.start=60*h+m;else r.end=60*h+m;
            render();
        },t/60,t%60,true).show();
    }
    void chooseDays(Rule r){
        boolean[] selected=new boolean[7];
        for(int i=0;i<7;i++)selected[i]=r.day(i);
        new AlertDialog.Builder(c).setTitle("روزهای شروع بازه")
            .setMultiChoiceItems(DAYS,selected,(d,i,on)->selected[i]=on)
            .setPositiveButton("تأیید",(d,w)->{
                int bits=0;
                for(int i=0;i<7;i++)if(selected[i])bits|=1<<i;
                if(bits==0){Toast.makeText(c,"حداقل یک روز لازم است. روزهای قبلی حفظ شد.",Toast.LENGTH_LONG).show();return;}
                r.days=bits;render();
            }).setNegativeButton("انصراف",null).show();
    }
    void render(){
        body.removeAllViews();
        body.addView(UiKit.muted(c,"ساعت گوشی و روز شروع هر بازه ملاک است. بیرون از بازه‌ها، آخرین قالب دستی فعال می‌شود. انتخاب دستی در یک بازه تا پایان آن اولویت دارد. ذخیره، زمان‌بندی را دوباره اعمال می‌کند."),UiKit.matchWrap(c,0,8));
        int index=0;
        for(Rule r:draft.rules){
            LinearLayout card=UiKit.colorfulCardLayout(c,index%6);
            Switch enabled=UiKit.styledSwitch(c);
            String name="بازه "+(++index)+" • "+r.mode.title;
            enabled.setText(name);enabled.setTextColor(c instanceof AppearanceActivity?R03HomeUi.text(c):UiKit.TEXT);
            enabled.setChecked(r.on);enabled.setMinHeight(UiKit.dp(c,48));
            enabled.setOnCheckedChangeListener((v,on)->r.on=on);
            card.addView(enabled,UiKit.matchWrap(c));
            button(card,"قالب • "+r.mode.title,v->{
                HomePresets.Mode[] modes=HomePresets.Mode.values();
                String[] titles=new String[modes.length];
                for(int i=0;i<modes.length;i++)titles[i]=modes[i].title;
                new AlertDialog.Builder(c).setTitle("انتخاب قالب").setSingleChoiceItems(titles,r.mode.ordinal(),(d,i)->{
                    r.mode=modes[i];d.dismiss();render();
                }).setNegativeButton("انصراف",null).show();
            });
            button(card,days(r),v->chooseDays(r));
            button(card,"شروع  "+clock(r.start),v->time(r,true));
            button(card,"پایان  "+clock(r.end)+(r.end<r.start?"  روز بعد":""),v->time(r,false));
            button(card,"حذف بازه",v->{draft.rules.remove(r);render();});
            body.addView(card,UiKit.matchWrap(c,0,10));
        }
        button(body,"افزودن بازه",v->{
            draft.rules.add(new Rule(127,420,480,HomePresets.Mode.PERSONAL,true));
            render();scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
        });
    }
    void open(Runnable saved){open(()->true,false,saved);}
    void open(java.util.function.BooleanSupplier authorized,boolean skipUnchanged,Runnable saved){
        AlertDialog d=new AlertDialog.Builder(c).setTitle("زمان‌بندی قالب‌ها").setView(scroll)
            .setPositiveButton("ذخیره",null).setNegativeButton("انصراف",null).create();
        if(skipUnchanged)d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!authorized.getAsBoolean()){d.dismiss();return;}
            if(skipUnchanged){
                HomeSchedule old=load(c);boolean same=old.rules.size()==draft.rules.size();
                if(same)for(int i=0;i<old.rules.size();i++)if(!old.rules.get(i).encode().equals(draft.rules.get(i).encode())){same=false;break;}
                if(same){d.dismiss();return;}
            }
            if(!draft.save(c)){Toast.makeText(c,draft.error(),Toast.LENGTH_LONG).show();return;}
            d.dismiss();saved.run();
        });
    }
}
