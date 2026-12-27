package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** One in-app appearance destination. Opening and previews never persist preferences. */
public final class AppearanceActivity extends Activity {
    private long openedToken;
    private boolean sessionRequired;
    private ScrollView page;
    private boolean authorized(){
        if(isFinishing()||isDestroyed())return false;
        boolean required=NexaStore.pinConfigured(this)||NexaStore.lockEnabled(this);
        return (sessionRequired||required)?sessionRequired&&SecurityGate.matches(openedToken):true;
    }
    private boolean permit(){
        if(authorized())return true;
        getWindow().getDecorView().setVisibility(View.INVISIBLE);
        finish();return false;
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        sessionRequired=NexaStore.pinConfigured(this)||NexaStore.lockEnabled(this);
        openedToken=SecurityGate.token();
        if(permit())build(0);
    }
    @Override protected void onResume(){super.onResume();permit();}
    private Map<String,?> snapshot(String store){
        return new HashMap<>(getSharedPreferences(store,Context.MODE_PRIVATE).getAll());
    }
    private boolean current(String store,Map<String,?> old){return old.equals(snapshot(store));}
    private boolean layoutCurrent(Map<String,?> oldLayout,Map<String,?> oldSchedule){
        if(!permit())return false;
        if(current(HomeLayout.STORE,oldLayout)&&current(HomeSchedule.STORE,oldSchedule))return true;
        Toast.makeText(this,"چیدمان یا زمان‌بندی تغییر کرده است؛ دوباره بررسی کنید.",Toast.LENGTH_LONG).show();
        return false;
    }
    private LinearLayout column(){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }
    private void label(LinearLayout root,String text,boolean title){
        root.addView(title?UiKit.sectionTitle(this,text):UiKit.muted(this,text),UiKit.matchWrap(this,0,8));
    }
    private Button action(LinearLayout root,String title,boolean primary,Runnable work){
        Button b=primary?UiKit.primaryButton(this,title):UiKit.secondaryButton(this,title);
        b.setMinHeight(UiKit.dp(this,48));b.setSingleLine(false);
        b.setOnClickListener(v->{if(permit())work.run();});
        root.addView(b,UiKit.matchWrap(this,0,6));return b;
    }
    private void build(int oldY){
        if(!permit())return;
        UiKit.applyWindow(this);R03HomeUi.applyWindow(this);
        page=new ScrollView(this);page.setFillViewport(true);
        LinearLayout root=column();root.setPadding(UiKit.dp(this,16),UiKit.dp(this,14),UiKit.dp(this,16),UiKit.dp(this,24));
        root.setBackground(UiKit.screenBackground(this));page.addView(root);
        LinearLayout header=new LinearLayout(this);header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button back=UiKit.backButton(this);back.setOnClickListener(v->finish());header.addView(back);
        TextView title=UiKit.title(this,"ظاهر و چیدمان");header.addView(title,new LinearLayout.LayoutParams(0,-2,1f));
        root.addView(header,UiKit.matchWrap(this,0,12));
        label(root,"تغییر ظاهر فقط با تأیید شما انجام می‌شود؛ همه امکانات نکسا حفظ می‌شوند.",false);
        LinearLayout visual=UiKit.cardLayout(this);
        label(visual,"سبک و حالت نمایش",true);
        label(visual,"سبک فعلی: "+R03Appearance.label(this)+" • حالت "+(R03HomeUi.dark(this)?"تیره":"روشن"),false);
        action(visual,"تغییر سبک و حالت",true,this::visualDialog);
        root.addView(visual,UiKit.matchWrap(this,0,12));
        LinearLayout layout=UiKit.cardLayout(this);
        label(layout,"قالب صفحه اصلی",true);
        HomeSchedule h=HomeSchedule.load(this);LocalDateTime now=LocalDateTime.now();
        HomePresets.Mode base=HomePresets.active(this),effective=h.effective(base,now);
        label(layout,"انتخاب دستی: "+base.title,false);
        label(layout,"قالب مؤثر اکنون: "+effective.title,false);
        HomeSchedule.Rule rule=h.current(now);
        String status=!h.enabled()?"خاموش":rule==null?"روشن، بیرون از بازه":(h.overridden(now)?"دستی":"خودکار")+" تا "+HomeScheduleEditor.clock(rule.end);
        label(layout,"زمان‌بندی قالب‌ها: "+status,false);
        action(layout,"انتخاب قالب",true,this::layoutDialog);
        action(layout,"ویرایش چیدمان من",false,this::customDialog);
        action(layout,"زمان‌بندی قالب‌ها",false,this::scheduleDialog);
        root.addView(layout,UiKit.matchWrap(this));
        setContentView(page);ScrollView replacement=page;replacement.post(()->replacement.scrollTo(0,oldY));
    }
    private LinearLayout dialogBody(ScrollView wrap){
        LinearLayout body=column();int pad=UiKit.dp(this,16);
        body.setPadding(pad,pad,pad,pad);body.setBackground(UiKit.screenBackground(this));
        wrap.addView(body);return body;
    }
    private void mark(Button[] buttons,int selected){
        for(int i=0;i<buttons.length;i++){
            boolean active=i==selected;
            buttons[i].setSelected(active);buttons[i].setAlpha(1f);
            R03HomeUi.preset(this,buttons[i],active);
            String base=String.valueOf(buttons[i].getTag());
            buttons[i].setText((active?"✓ ":"")+base);
            buttons[i].setContentDescription(base+(active?"، انتخاب‌شده":""));
        }
    }
    private Button option(LinearLayout root,String title,Runnable runnable){
        Button b=action(root,title,false,runnable);b.setTag(title);return b;
    }
    private void previewPalette(LinearLayout preview,TextView sample,boolean orbit,boolean dark){
        int bg=orbit?(dark?0xFF080C1D:0xFFE9EEFC):(dark?0xFF081827:0xFFF7F2E7);
        int panel=orbit?(dark?0xFF151D37:0xFFFFFFFF):(dark?0xFF10283A:0xFFFFFDF7);
        int ink=orbit?(dark?R03OrbitHomeUi.WHITE:R03OrbitHomeUi.INK):(dark?0xFFF8F6EF:0xFF172B3B);
        int accent=orbit?(dark?0xFF8EEFFF:0xFF00677E):(dark?0xFFF0C66F:0xFF785019);
        GradientDrawable frame=new GradientDrawable();frame.setColor(bg);frame.setCornerRadius(UiKit.dp(this,12));frame.setStroke(UiKit.dp(this,2),accent);
        preview.setBackground(frame);
        GradientDrawable card=new GradientDrawable();card.setColor(panel);card.setCornerRadius(UiKit.dp(this,8));
        sample.setBackground(card);sample.setTextColor(ink);
        sample.setText("پیش‌نمایش نمونه • "+(orbit?"اوربیت مدرن":"سرمه‌ای و طلایی")+" • "+(dark?"تیره":"روشن"));
    }
    private void visualDialog(){
        final Map<String,?> style=snapshot(R03Appearance.STORE),tone=snapshot(R03HomeUi.STORE);
        final boolean[] orbit={R03Appearance.isOrbit(this)},dark={R03HomeUi.dark(this)};
        ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);
        label(body,"سبک ظاهری",true);
        Button[] styles=new Button[2],tones=new Button[2];
        LinearLayout preview=column();int pad=UiKit.dp(this,8);preview.setPadding(pad,pad,pad,pad);
        TextView sample=new TextView(this);sample.setTextSize(15f);sample.setPadding(pad,pad,pad,pad);preview.addView(sample,UiKit.matchWrap(this));
        Runnable refresh=()->{mark(styles,orbit[0]?0:1);mark(tones,dark[0]?1:0);previewPalette(preview,sample,orbit[0],dark[0]);};
        styles[0]=option(body,"اوربیت مدرن",()->{orbit[0]=true;refresh.run();});
        styles[1]=option(body,"سرمه‌ای و طلایی",()->{orbit[0]=false;refresh.run();});
        label(body,"حالت نمایش",true);
        tones[0]=option(body,"روشن",()->{dark[0]=false;refresh.run();});
        tones[1]=option(body,"تیره",()->{dark[0]=true;refresh.run();});
        body.addView(preview,UiKit.matchWrap(this,8,0));refresh.run();
        AlertDialog d=new AlertDialog.Builder(this).setTitle("سبک و حالت نمایش").setView(wrap)
            .setNegativeButton("انصراف",null).setPositiveButton("اعمال",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!permit()){d.dismiss();return;}
            if(!current(R03Appearance.STORE,style)||!current(R03HomeUi.STORE,tone)){d.dismiss();Toast.makeText(this,"ظاهر تغییر کرده است؛ دوباره بررسی کنید.",Toast.LENGTH_LONG).show();return;}
            boolean styleChanged=orbit[0]!=R03Appearance.isOrbit(this),toneChanged=dark[0]!=R03HomeUi.dark(this);
            if(styleChanged)R03Appearance.choose(this,orbit[0]);
            if(toneChanged)R03HomeUi.setDark(this,dark[0]);
            int y=page.getScrollY();d.dismiss();
            if(styleChanged||toneChanged)build(y);
        });
    }
    private String names(HomeLayout.Order order,String[] ids,String[] titles){
        ArrayList<String> shown=new ArrayList<>();
        for(String id:order.ids)if(order.shown(id)){int i=Arrays.asList(ids).indexOf(id);if(i>=0)shown.add(titles[i]);}
        return shown.isEmpty()?"بدون مورد":android.text.TextUtils.join("، ",shown);
    }
    private void layoutDialog(){
        final Map<String,?> layout=snapshot(HomeLayout.STORE),schedule=snapshot(HomeSchedule.STORE);
        final HomePresets.Mode[] selected={HomePresets.active(this)};
        ScrollView wrap=new ScrollView(this);LinearLayout body=dialogBody(wrap);
        Button[] choices=new Button[HomePresets.Mode.values().length];
        TextView preview=UiKit.muted(this,"");
        Runnable refresh=()->{mark(choices,selected[0].ordinal());HomeLayout h=selected[0].resolve(this);
            preview.setText("کارت‌ها: "+names(h.cards,HomeLayout.CARDS,HomeLayout.NAMES)+"\nمیان‌برها: "+names(h.links,HomeLayout.ICONS,HomeLayout.TITLES));};
        label(body,"یک قالب را برای پیش‌نمایش انتخاب کنید.",false);
        for(HomePresets.Mode mode:HomePresets.Mode.values())
            choices[mode.ordinal()]=option(body,mode.title,()->{selected[0]=mode;refresh.run();});
        body.addView(preview,UiKit.matchWrap(this,8,0));refresh.run();
        AlertDialog d=new AlertDialog.Builder(this).setTitle("انتخاب قالب صفحه اصلی").setView(wrap)
            .setNegativeButton("انصراف",null).setPositiveButton("اعمال",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!layoutCurrent(layout,schedule)){d.dismiss();return;}
            HomeSchedule h=HomeSchedule.load(this);LocalDateTime now=LocalDateTime.now();
            HomePresets.Mode active=HomePresets.active(this);
            // An unchanged selection is a true no-op unless a different scheduled
            // layout is effective; an explicit choice may then restore manual override.
            if(selected[0]!=active||h.effective(active,now)!=active){
                if(selected[0]!=active)HomePresets.select(this,selected[0]);
                h.override(this,now);
            }
            int y=page.getScrollY();d.dismiss();build(y);
        });
    }
    private void customDialog(){
        Map<String,?> layout=snapshot(HomeLayout.STORE),schedule=snapshot(HomeSchedule.STORE);
        new HomeLayout.Editor(this).open(()->layoutCurrent(layout,schedule),true,value->{
            HomeSchedule.load(this).override(this,LocalDateTime.now());build(page.getScrollY());
        });
    }
    private void scheduleDialog(){
        Map<String,?> layout=snapshot(HomeLayout.STORE),schedule=snapshot(HomeSchedule.STORE);
        new HomeScheduleEditor(this).open(()->layoutCurrent(layout,schedule),true,()->build(page.getScrollY()));
    }
}
