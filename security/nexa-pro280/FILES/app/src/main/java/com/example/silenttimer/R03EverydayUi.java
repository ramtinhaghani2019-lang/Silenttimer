package com.example.silenttimer;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Explicit light/dark presentation scope only. No actions, permissions or persistence. */
final class R03EverydayUi {
    private R03EverydayUi(){}
    static boolean enabled(Context c) {
        return c instanceof SharedEntitiesActivity || c instanceof BatteryGuardActivity || c instanceof EmergencyActivity;
    }

    /** Recolor the existing reference strip; retain its actual listeners and destinations. */
    static LinearLayout referenceBottomNav(Context c,int selected) {
        LinearLayout nav=UiKit.referenceBottomNav(c,selected);
        if(!enabled(c))return nav;
        nav.setBackground(R03PageUi.card(c));
        String[] glyphs={"home","today","ledger","modules","settings"};
        for(int i=0;i<nav.getChildCount()&&i<glyphs.length;i++){
            View child=nav.getChildAt(i);
            if(!(child instanceof LinearLayout))continue;
            LinearLayout tab=(LinearLayout)child;
            if(tab.getChildCount()<2||!(tab.getChildAt(0) instanceof FrameLayout)||!(tab.getChildAt(1) instanceof TextView))continue;
            FrameLayout holder=(FrameLayout)tab.getChildAt(0);
            TextView label=(TextView)tab.getChildAt(1);
            boolean active=i==selected;
            holder.removeAllViews();
            holder.setBackground(active?R03HomeUi.field(c):null);
            NexaOutlineIcon icon=new NexaOutlineIcon(c,glyphs[i],R03HomeUi.accent(c));
            holder.addView(icon,new FrameLayout.LayoutParams(UiKit.dp(c,23),UiKit.dp(c,23),Gravity.CENTER));
            label.setTextColor(active?R03HomeUi.accent(c):R03HomeUi.text(c));
            // Child labels keep their existing text and parent click targets.
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            holder.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        return nav;
    }
}
