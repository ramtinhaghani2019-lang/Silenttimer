package com.example.silenttimer;


import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;

final class HomeLayout {
    static final String STORE="nexa_home_layout_v1";
    static final String TIMER="timer", QUICK="links";
    static final String[] CARDS={"finance","day","attention",QUICK,TIMER};
    static final String[] NAMES={"وضعیت مالی","امروز در نکسا","نیازمند توجه","دسترسی سریع","سایلنت و تمرکز"};
    static final String[] ICONS={"today","reminders","quick","modules","assets","ledger","bills","medicine","docs","lists","timeline","settings"};
    static final String[] TITLES={"امروز","یادآورها","ثبت سریع","بخش‌ها","دارایی‌ها","حسابداری","اقساط","دارو","مدارک","فهرست‌ها","خط زمانی","تنظیمات"};
    static final Class<?>[] TARGETS={TodayActivity.class,RemindersActivity.class,QuickAddActivity.class,ModulesActivity.class,
        AssetsActivity.class,LedgerActivity.class,BillsActivity.class,MedicineActivity.class,DocsActivity.class,
        NexaListActivity.class,TimelineActivity.class,SettingsActivity.class};
    static final class Order {
        final List<String> ids=new ArrayList<>();
        final Set<String> hidden=new HashSet<>();
        Order(String[] keys,int initial,String raw){
            List<String> known=Arrays.asList(keys);
            if(raw!=null)for(String token:raw.split(",")){
                boolean off=token.startsWith("-");
                String key=off?token.substring(1):token;
                if(!known.contains(key)||ids.contains(key))continue;
                ids.add(key);
                if(off)hidden.add(key);
            }
            for(int i=0;i<keys.length;i++)if(!ids.contains(keys[i])){
                ids.add(keys[i]);
                if(i>=initial)hidden.add(keys[i]);
            }
        }
        boolean shown(String id){return !hidden.contains(id);}
        void move(String id,int delta){
            int from=ids.indexOf(id),to=from+delta;
            if(from>=0&&to>=0&&to<ids.size())Collections.swap(ids,from,to);
        }
        String encode(){
            List<String> out=new ArrayList<>();
            for(String id:ids)out.add((shown(id)?"":"-")+id);
            return android.text.TextUtils.join(",",out);
        }
    }
    final Order cards,links;
    HomeLayout(String cardOrder,String linkOrder){
        cards=new Order(CARDS,CARDS.length,cardOrder);
        links=new Order(ICONS,4,linkOrder);
    }
    boolean showCard(String id,boolean running){
        return cards.shown(id)||(TIMER.equals(id)&&running);
    }
    static HomeLayout load(Context c){
        SharedPreferences p=c.getSharedPreferences(STORE,0);
        try{return new HomeLayout(p.getString("cards",null),p.getString("links",null));}
        catch(ClassCastException e){return new HomeLayout(null,null);}
    }
    void save(Context c){
        c.getSharedPreferences(STORE,0).edit().putString("cards",cards.encode()).putString("links",links.encode()).putString(HomePresets.KEY,HomePresets.Mode.CUSTOM.id).apply();
    }
    interface Apply {void changed(HomeLayout value);}
    static final class Editor {
        final Context host;
        final LinearLayout body;
        final ScrollView scroll;
        HomeLayout draft;
        Editor(Context a){
            host=a;
            draft=load(a);
            scroll=new ScrollView(a);
            body=new LinearLayout(a);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            body.setBackgroundColor(host instanceof AppearanceActivity?R03HomeUi.bg(host):0xff102236);
            int pad=UiKit.dp(a,12);
            body.setPadding(pad,pad,pad,pad);
            scroll.addView(body);
            render();
        }
        void render(){
            body.removeAllViews();
            body.addView(UiKit.muted(host,"با ذخیره، «چیدمان من» فعال می‌شود. تیک هر مورد برای نمایش است. با پیکان‌ها ترتیب را عوض کن."),UiKit.matchWrap(host,4,8));
            group("کارت‌ها",draft.cards,CARDS,NAMES);
            body.addView(UiKit.muted(host,"تایمر فعال تا زمان توقف نمایش داده می‌شود. کارت نیازمند توجه فقط هنگام وجود موردی برای بررسی ظاهر می‌شود."),UiKit.matchWrap(host,5,10));
            group("میان‌برها",draft.links,ICONS,TITLES);
            body.addView(UiKit.muted(host,"برای نمایش میان‌برها، کارت دسترسی سریع را هم روشن کن. اولین میان‌بر از سمت راست است."),UiKit.matchWrap(host,6,8));
            Button reset=UiKit.secondaryButton(host,"بازگرداندن چیدمان پیش‌فرض");
            reset.setOnClickListener(v->{draft=new HomeLayout(null,null);render();scroll.post(()->scroll.scrollTo(0,0));});
            body.addView(reset,UiKit.matchWrap(host,4,10));
        }
        private void group(String title,Order order,String[] keys,String[] labels){
            body.addView(UiKit.sectionTitle(host,title),UiKit.matchWrap(host,8,4));
            LinearLayout rows=new LinearLayout(host);rows.setOrientation(LinearLayout.VERTICAL);
            body.addView(rows);
            for(String key:order.ids){
                String label=labels[Arrays.asList(keys).indexOf(key)];
                LinearLayout row=new LinearLayout(host);row.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox check=new CheckBox(host);
                check.setText(label);check.setTextColor(host instanceof AppearanceActivity?R03HomeUi.text(host):Color.WHITE);check.setTextSize(14);
                if(host instanceof AppearanceActivity)check.setMinHeight(UiKit.dp(host,48));
                check.setButtonTintList(android.content.res.ColorStateList.valueOf(host instanceof AppearanceActivity?R03HomeUi.accent(host):UiKit.TEAL));
                check.setChecked(order.shown(key));
                check.setOnCheckedChangeListener((v,on)->{if(on)order.hidden.remove(key);else order.hidden.add(key);});
                row.addView(check,new LinearLayout.LayoutParams(0,-2,1f));
                for(int step:new int[]{-1,1}){
                    Button move=UiKit.secondaryButton(host,step<0?"↑":"↓");
                    move.setPadding(0,0,0,0);move.setTextSize(20);
                    move.setContentDescription((step<0?"بالاتر بردن ":"پایین‌تر بردن ")+label);
                    int size=UiKit.dp(host,48);
                    row.addView(move,new LinearLayout.LayoutParams(size,size));
                    move.setOnClickListener(v->{
                        int pos=rows.indexOfChild(row)+step;
                        if(pos<0||pos>=rows.getChildCount())return;
                        order.move(key,step);
                        rows.removeView(row);rows.addView(row,pos);bounds(rows);
                        row.post(()->{
                            row.requestRectangleOnScreen(new android.graphics.Rect(0,0,row.getWidth(),row.getHeight()));
                            row.announceForAccessibility(label+"، جایگاه "+(pos+1));
                        });
                    });
                }
                rows.addView(row,UiKit.matchWrap(host,2,2));
            }
            bounds(rows);
        }
        void bounds(LinearLayout rows){
            for(int i=0;i<rows.getChildCount();i++){
                LinearLayout row=(LinearLayout)rows.getChildAt(i);
                for(int j=1;j<=2;j++){
                    boolean enabled=j==1?i>0:i<rows.getChildCount()-1;
                    row.getChildAt(j).setEnabled(enabled);
                    row.getChildAt(j).setAlpha(enabled?1f:0.3f);
                }
            }
        }
        void open(Apply apply){open(()->true,false,apply);}
        void open(java.util.function.BooleanSupplier authorized,boolean skipUnchanged,Apply apply){
            AlertDialog dialog=new AlertDialog.Builder(host).setTitle("ویرایش چیدمان من").setView(scroll)
                .setPositiveButton("ذخیره",(d,w)->{
                    if(!authorized.getAsBoolean())return;
                    if(skipUnchanged){
                        HomeLayout old=load(host);
                        boolean same=old.cards.encode().equals(draft.cards.encode())&&old.links.encode().equals(draft.links.encode());
                        if(same&&HomePresets.active(host)==HomePresets.Mode.CUSTOM){
                            if(HomeSchedule.load(host).effective(HomePresets.Mode.CUSTOM,java.time.LocalDateTime.now())!=HomePresets.Mode.CUSTOM)apply.changed(draft);
                            return;
                        }
                    }
                    draft.save(host);apply.changed(draft);
                })
                .setNegativeButton("انصراف",null).create();
            if(skipUnchanged)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            dialog.show();
        }
    }
}
