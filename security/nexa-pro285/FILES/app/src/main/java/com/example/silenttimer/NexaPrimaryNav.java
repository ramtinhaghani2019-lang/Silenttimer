package com.example.silenttimer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The five primary routes have exactly one meaning throughout Nexa. */
final class NexaPrimaryNav {
    private NexaPrimaryNav(){}
    enum Tab {
        HOME("خانه","home",MainActivity.class),
        TODAY("امروز","today",TodayActivity.class),
        ADD("ثبت سریع","quick",QuickAddActivity.class),
        FINANCE("مالی","ledger",PersonalFinanceActivity.class),
        ALL("بخش‌ها","modules",ModulesActivity.class);
        final String label,icon;final Class<? extends Activity> target;
        Tab(String label,String icon,Class<? extends Activity> target){this.label=label;this.icon=icon;this.target=target;}
    }
    interface Route {void open(Tab tab);}
    static Tab selected(Context c){
        for(Tab tab:Tab.values())if(tab.target.isInstance(c))return tab;
        return null;
    }
    static LinearLayout render(Context c){return render(c,selected(c));}
    static LinearLayout render(Context c,Tab selected){
        return build(c,selected,tab->{
            Intent i=new Intent(c,tab.target);
            // Reuse a primary screen already in this task, but never clear the task
            // or finish existing editors with in-memory drafts.
            i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            if(!(c instanceof Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        });
    }
    static LinearLayout build(Context c,Tab selected,Route route){
        LinearLayout nav=new LinearLayout(c);nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(UiKit.dp(c,3),UiKit.dp(c,4),UiKit.dp(c,3),UiKit.dp(c,4));
        nav.setBackground(R03OrbitInternalUi.surface(c,R03OrbitHomeUi.panelColor(c),R03OrbitHomeUi.panelColor(c),R03OrbitHomeUi.border(c),22));
        for(Tab tab:Tab.values()){
            boolean active=tab==selected, primary=tab==Tab.ADD;
            LinearLayout cell=new LinearLayout(c);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);
            cell.setPadding(UiKit.dp(c,1),UiKit.dp(c,4),UiKit.dp(c,1),UiKit.dp(c,4));cell.setMinimumHeight(UiKit.dp(c,57));
            cell.setSelected(active);
            if(active)cell.setBackground(R03OrbitInternalUi.surface(c,R03OrbitHomeUi.heroFirst(c),R03OrbitHomeUi.heroSecond(c),R03OrbitHomeUi.heroBorder(c),15));
            FrameLayout iconBox=new FrameLayout(c);
            if(primary)iconBox.setBackground(R03OrbitInternalUi.surface(c,R03OrbitHomeUi.buttonFirst(c),R03OrbitHomeUi.buttonSecond(c),R03OrbitHomeUi.heroBorder(c),13));
            NexaOutlineIcon icon=new NexaOutlineIcon(c,tab.icon,primary?R03OrbitHomeUi.INK:active?Color.WHITE:R03OrbitHomeUi.actionColor(c));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            iconBox.addView(icon,new FrameLayout.LayoutParams(UiKit.dp(c,23),UiKit.dp(c,23),Gravity.CENTER));
            cell.addView(iconBox,new LinearLayout.LayoutParams(UiKit.dp(c,primary?34:27),UiKit.dp(c,31)));
            TextView label=R03OrbitHomeUi.heroDetail(c,tab.label);label.setTextSize(10f);label.setGravity(Gravity.CENTER);
            label.setTextColor(active?Color.WHITE:R03OrbitHomeUi.titleColor(c));label.setSingleLine(false);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(label,UiKit.matchWrap(c,2,0));
            R03HomeUi.destination(c,cell,tab.label+(active?"، برگه انتخاب‌شده":"، باز کردن"),R03OrbitHomeUi.actionColor(c));
            cell.setOnClickListener(v->{if(!active)route.open(tab);});
            nav.addView(cell,new LinearLayout.LayoutParams(0,-2,1f));
        }
        return nav;
    }
}
