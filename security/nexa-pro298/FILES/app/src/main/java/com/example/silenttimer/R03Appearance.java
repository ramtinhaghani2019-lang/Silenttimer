package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;

/** Appearance preference is independent of dark/light and the user's HomePresets layout.
 * The default is read-only and no key is created until an explicit confirmed UI choice. */
final class R03Appearance {
    private R03Appearance(){}
    static final String STORE="nexa_r03_visual_style";
    static final String KEY="style";
    static boolean isOrbit(Context c){
        Object value=c.getSharedPreferences(STORE,Context.MODE_PRIVATE).getAll().get(KEY);
        return !"classic".equals(value);
    }
    static void choose(Context c,boolean orbit){
        SharedPreferences p=c.getSharedPreferences(STORE,Context.MODE_PRIVATE);
        String desired=orbit?"orbit":"classic";
        if(!desired.equals(p.getAll().get(KEY)))p.edit().putString(KEY,desired).apply();
    }
    static int signature(Context c){return (isOrbit(c)?2:0)|(R03HomeUi.dark(c)?1:0);}
    static String label(Context c){return isOrbit(c)?"اوربیت":"سرمه‌ای و طلایی";}
}
