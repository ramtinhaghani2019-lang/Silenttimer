package com.example.silenttimer;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Native, concise dashboard components; no network or persistence side effects. */
final class R03HomeUi {
    private R03HomeUi(){}
    static final String STORE="nexa_r03_home_appearance", MODE="dark";
    static boolean dark(Context c){return Boolean.TRUE.equals(c.getSharedPreferences(STORE,0).getAll().get(MODE));}
    static void setDark(Context c,boolean value){c.getSharedPreferences(STORE,0).edit().putBoolean(MODE,value).apply();}
    private static boolean classicPage(Context c){
        return (c instanceof MainActivity||c instanceof AllowedCallsActivity)&&!R03Appearance.isOrbit(c);
    }
    static int bg(Context c){if(classicPage(c))return R03OrbitHomeUi.bg(c);return dark(c)?0xFF181724:0xFFF6F5FB;}
    static int cardColor(Context c){if(classicPage(c))return R03OrbitHomeUi.panelColor(c);return dark(c)?0xFF252438:0xFFFFFFFF;}
    static int subColor(Context c){if(classicPage(c))return dark(c)?0xFF183649:0xFFF4E8CC;return dark(c)?0xFF302B47:0xFFEEEBFA;}
    static int border(Context c){if(classicPage(c))return R03OrbitHomeUi.border(c);return dark(c)?0xFF49435D:0xFFE8E5F0;}
    static int text(Context c){if(classicPage(c))return R03OrbitHomeUi.titleColor(c);return dark(c)?0xFFF7F6FF:0xFF202036;}
    static int muted(Context c){if(classicPage(c))return R03OrbitHomeUi.noteColor(c);return dark(c)?0xFFC5BFD9:0xFF68637F;}
    static int accent(Context c){if(classicPage(c))return R03OrbitHomeUi.actionColor(c);return dark(c)?0xFFBBA8FF:0xFF5541B8;}
    static final int PRIMARY=0xFF5D48CA;
    static String faDigits(String value){StringBuilder out=new StringBuilder();for(char c:value.toCharArray())out.append(c>='0'&&c<='9'?(char)('۰'+c-'0'):c==','?'٬':c);return out.toString();}
    static int positive(Context c){return dark(c)?0xFF97E0C3:0xFF08735E;}
    static int negative(Context c){return dark(c)?0xFFFF98B8:0xFFAA385A;}
    static void applyWindow(android.app.Activity a){
        int color=bg(a); a.getWindow().setStatusBarColor(color);a.getWindow().setNavigationBarColor(color);
        View decor=a.getWindow().getDecorView();decor.setBackgroundColor(color);decor.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int flags=decor.getSystemUiVisibility();
        int light=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        decor.setSystemUiVisibility(dark(a)?flags&~light:flags|light);
    }
    static GradientDrawable field(Context c){return shape(c,subColor(c),border(c),13);}
    static android.widget.Button button(Context c,String label,boolean primary){
        android.widget.Button b=new android.widget.Button(c);b.setTag("nexa_r03_home");
        b.setAllCaps(false);b.setText(label);b.setTextColor(primary?(classicPage(c)?R03OrbitHomeUi.INK:0xFFFFFFFF):text(c));
        b.setTextSize(13);b.setTypeface(UiKit.appFace(c,true));b.setMinHeight(UiKit.dp(c,48));
        b.setPadding(UiKit.dp(c,12),UiKit.dp(c,6),UiKit.dp(c,12),UiKit.dp(c,6));
        b.setBackground(shape(c,primary?(classicPage(c)?0xFFF0C66F:PRIMARY):cardColor(c),primary?(classicPage(c)?0xFFB79A62:PRIMARY):border(c),15));
        UiKit.touchFeedback(c,b,accent(c),15);return b;
    }
    static void preset(Context c,android.widget.Button b,boolean selected){
        b.setTextColor(selected?(classicPage(c)?R03OrbitHomeUi.INK:0xFFFFFFFF):text(c));
        b.setBackground(shape(c,selected?(classicPage(c)?0xFFF0C66F:PRIMARY):cardColor(c),selected?(classicPage(c)?0xFFB79A62:PRIMARY):border(c),24));
    }
    static boolean shouldStack(Context c){
        float density=c.getResources().getDisplayMetrics().density;
        float width=c.getResources().getDisplayMetrics().widthPixels/density;
        return width<440f||c.getResources().getConfiguration().fontScale>1.10f;
    }
    /** Keep the reference-style two-column grid on ordinary phones.
     * Accessibility users with very large fonts still get full-width rows. */
    static boolean compactGridNeedsStack(Context c){
        float density=c.getResources().getDisplayMetrics().density;
        float widthDp=c.getResources().getDisplayMetrics().widthPixels/Math.max(0.1f,density);
        return widthDp<350f || c.getResources().getConfiguration().fontScale>=1.45f;
    }
    private static GradientDrawable shape(Context c,int fill,int stroke,int radius){
        GradientDrawable bg=new GradientDrawable();
        // Subtle directional light gives native cards depth without bitmaps.
        int upper=fill;
        bg.setOrientation(GradientDrawable.Orientation.TL_BR);
        bg.setColors(new int[]{upper,fill});
        bg.setCornerRadius(UiKit.dp(c,radius));
        bg.setStroke(UiKit.dp(c,1),stroke);
        return bg;
    }
    static LinearLayout panel(Context c,boolean focus){
        LinearLayout p=new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        p.setPadding(UiKit.dp(c,12),UiKit.dp(c,11),UiKit.dp(c,12),UiKit.dp(c,11));
        p.setBackground(shape(c,focus?subColor(c):cardColor(c),border(c),17));
        // Prevent tiny targets when the system font is enlarged.
        p.setMinimumHeight(UiKit.dp(c,48));
        return p;
    }
    static TextView secondary(Context c,String s){
        TextView t=new TextView(c);
        t.setText(s);t.setTextColor(muted(c));t.setTextSize(12);
        t.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);t.setGravity(Gravity.START);t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        t.setIncludeFontPadding(false);t.setLineSpacing(UiKit.dp(c,3),1.10f);
        return t;
    }
    static TextView heading(Context c,String s){
        TextView t=new TextView(c);
        t.setText(s);t.setTextColor(text(c));t.setTextSize(15);
        t.setTypeface(UiKit.appFace(c,true));
        t.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);t.setLineSpacing(UiKit.dp(c,2),1.05f);
        // Semantic heading improves navigation for screen readers (API 28+).
        if(android.os.Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);
        return t;
    }
    static TextView sectionLabel(Context c,String s){
        TextView v=heading(c,s);
        v.setTextSize(15f);v.setTextColor(accent(c));v.setPadding(UiKit.dp(c,2),UiKit.dp(c,3),UiKit.dp(c,2),UiKit.dp(c,3));
        return v;
    }
    static TextView badge(Context c,String s,int color){
        TextView v=secondary(c,s);v.setTextSize(12f);v.setTextColor(text(c));
        v.setGravity(Gravity.CENTER);v.setPadding(UiKit.dp(c,11),UiKit.dp(c,7),UiKit.dp(c,11),UiKit.dp(c,7));
        v.setBackground(shape(c,subColor(c),border(c),100));
        return v;
    }
    static LinearLayout headerRow(Context c,String s,String action){
        LinearLayout line=new LinearLayout(c);line.setGravity(Gravity.CENTER_VERTICAL);
        TextView t=heading(c,s);line.addView(t,new LinearLayout.LayoutParams(0,-2,1f));
        TextView a=secondary(c,action);a.setTextColor(accent(c));a.setTextSize(12);
        line.addView(a);
        return line;
    }
    /** Consistent 48dp+ touch feedback and TalkBack names for dashboard destinations. */
    static void destination(Context c,View view,String description,int rippleColor){
        view.setClickable(true);
        view.setFocusable(true);
        view.setContentDescription(description);
        UiKit.touchFeedback(c,view,rippleColor,20);
    }
    static LinearLayout balanceCard(Context c,String title,int color){
        LinearLayout card=panel(c,false);
        boolean featured=color==UiKit.GREEN;
        GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                featured?new int[]{0xFF292349,0xFF4935A0}:new int[]{cardColor(c),cardColor(c)});
        surface.setCornerRadius(UiKit.dp(c,19));
        surface.setStroke(UiKit.dp(c,1),featured?0xFF4935A0:border(c));
        card.setBackground(surface);
        card.setPadding(UiKit.dp(c,12),UiKit.dp(c,12),UiKit.dp(c,12),UiKit.dp(c,12));
        NexaOutlineIcon glyph=new NexaOutlineIcon(c,"ledger",featured?0xFFFFFFFF:accent(c));
        glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(glyph,new LinearLayout.LayoutParams(UiKit.dp(c,28),UiKit.dp(c,28)));
        TextView titleView=secondary(c,title);
        titleView.setTextColor(featured?0xFFE4DDFA:muted(c));titleView.setTextSize(13f);
        titleView.setTypeface(UiKit.appFace(c,true));
        card.addView(titleView,UiKit.matchWrap(c,6,0));
        card.setMinimumHeight(UiKit.dp(c,120));
        return card;
    }
    static TextView money(Context c,String s,int color){
        TextView v=heading(c,s);
        v.setTextSize(20f);v.setTextColor(color);v.setMaxLines(2);
        // Currency is rendered separately; auto-size prevents long Persian
        // digit balances from being cropped inside the financial card.
        v.setAutoSizeTextTypeUniformWithConfiguration(13,20,1,
                TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        v.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
        return v;
    }
    /** Amount and currency share one row to avoid a third oversized line in every finance tile. */
    static LinearLayout compactAmount(Context c,TextView amount){
        LinearLayout row=new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView currency=secondary(c,"تومان");
        currency.setTextSize(12f);currency.setTextColor(amount.getCurrentTextColor());
        currency.setMinWidth(UiKit.dp(c,36));
        row.addView(currency,new LinearLayout.LayoutParams(-2,-2));
        row.addView(amount,new LinearLayout.LayoutParams(0,-2,1f));
        return row;
    }

    /** Native compact destination cards; use the same outline icon family as the directory. */
    static LinearLayout shortcut(Context c,String icon,String title,String subtitle){
        LinearLayout card=panel(c,false);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(UiKit.dp(c,8),UiKit.dp(c,13),UiKit.dp(c,8),UiKit.dp(c,12));
        card.setMinimumHeight(UiKit.dp(c,116));
        String kind="modules";
        if(title.contains("یادآور"))kind="reminders";
        else if(title.contains("مناسبت"))kind="occasions";
        else if(title.contains("حساب"))kind="ledger";
        else if(title.contains("فهرست"))kind="lists";
        else if(title.contains("دارو"))kind="medicine";
        else if(title.contains("شارژ"))kind="battery";
        else if(title.contains("جست"))kind="search";
        else if(title.contains("خط زمان"))kind="timeline";
        NexaOutlineIcon symbol=new NexaOutlineIcon(c,kind,accent(c));
        symbol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(symbol,new LinearLayout.LayoutParams(UiKit.dp(c,32),UiKit.dp(c,32)));
        TextView name=heading(c,title);
        name.setGravity(Gravity.CENTER);
        name.setTextSize(13.5f);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(name,UiKit.matchWrap(c,8,1));
        TextView description=secondary(c,subtitle);
        description.setGravity(Gravity.CENTER);
        description.setTextSize(10.5f);
        description.setMaxLines(2);
        description.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(description);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        description.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        destination(c,card,title+"؛ "+subtitle,accent(c));
        return card;
    }

    /** Reference-aligned circular header action with a real vector icon and 48dp touch target. */
    static FrameLayout headerAction(Context c,String kind,String description,int tint){
        FrameLayout frame=new FrameLayout(c);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{cardColor(c),cardColor(c)});
        bg.setCornerRadius(UiKit.dp(c,40));
        bg.setStroke(UiKit.dp(c,1),border(c));
        frame.setBackground(bg);
        NexaOutlineIcon symbol=new NexaOutlineIcon(c,kind,tint);
        FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(UiKit.dp(c,23),UiKit.dp(c,23),Gravity.CENTER);
        frame.addView(symbol,ip);
        frame.setMinimumWidth(UiKit.dp(c,48));
        frame.setMinimumHeight(UiKit.dp(c,48));
        destination(c,frame,description,tint);
        return frame;
    }
    /** Short reference-style action: symbol above a Persian label. */
    static LinearLayout miniShortcut(Context c,String kind,String title){
        LinearLayout card=panel(c,false);
        card.setGravity(Gravity.CENTER);
        card.setPadding(UiKit.dp(c,3),UiKit.dp(c,8),UiKit.dp(c,3),UiKit.dp(c,7));
        card.setMinimumHeight(UiKit.dp(c,86));
        int glyphFill=subColor(c),glyphTint=accent(c);
        if(!dark(c)){
            if("bills".equals(kind)||"ledger".equals(kind)){glyphFill=0xFFF9E8D9;glyphTint=0xFFA35B22;}
            else if("today".equals(kind)||"medicine".equals(kind)||"docs".equals(kind)){glyphFill=0xFFE2F4EE;glyphTint=0xFF08735E;}
            else if("reminders".equals(kind)||"lists".equals(kind)){glyphFill=0xFFEFE3F5;glyphTint=0xFF8E489F;}
        }
        FrameLayout holder=new FrameLayout(c);
        holder.setBackground(shape(c,glyphFill,glyphFill,16));
        NexaOutlineIcon icon=new NexaOutlineIcon(c,kind,glyphTint);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.addView(icon,new FrameLayout.LayoutParams(UiKit.dp(c,24),UiKit.dp(c,24),Gravity.CENTER));
        card.addView(holder,new LinearLayout.LayoutParams(UiKit.dp(c,40),UiKit.dp(c,40)));
        TextView text=heading(c,title);
        text.setTextSize(12f);
        text.setGravity(Gravity.CENTER);
        text.setMaxLines(2);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(text,UiKit.matchWrap(c,5,0));
        destination(c,card,"باز کردن "+title,accent(c));
        return card;
    }

    static TextView directoryLink(Context c,String label){
        TextView t=heading(c,label);t.setGravity(Gravity.CENTER);
        t.setTextColor(text(c));t.setTextSize(14f);
        t.setMinHeight(UiKit.dp(c,48));t.setFocusable(true);
        t.setBackground(shape(c,subColor(c),border(c),16));
        UiKit.touchFeedback(c,t,UiKit.PURPLE,16);
        t.setContentDescription("باز کردن فهرست همه بخش‌ها و ابزارهای Nexa");
        return t;
    }

    static LinearLayout bottomNav(Context c){return bottomNav(c,0);}
    static LinearLayout bottomNav(Context c,int selected){
        LinearLayout nav=new LinearLayout(c);nav.setGravity(Gravity.CENTER);nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        nav.setBackground(shape(c,cardColor(c),border(c),19));nav.setPadding(UiKit.dp(c,4),UiKit.dp(c,5),UiKit.dp(c,4),UiKit.dp(c,5));
        String[] labels={"خانه","مالی","برنامه","ابزار","بیشتر"};
        String[] icons={"home","ledger","today","modules","settings"};
        Class<?>[] destinations={MainActivity.class,PersonalFinanceActivity.class,TodayActivity.class,ModulesActivity.class,SettingsActivity.class};
        for(int i=0;i<labels.length;i++){
            final int index=i;
            LinearLayout tab=new LinearLayout(c);tab.setOrientation(LinearLayout.VERTICAL);tab.setGravity(Gravity.CENTER);
            tab.setMinimumHeight(UiKit.dp(c,62));
            if(i==selected)tab.setBackground(shape(c,classicPage(c)?0xFF18364A:PRIMARY,classicPage(c)?0xFFB79A62:PRIMARY,19));
            NexaOutlineIcon icon=new NexaOutlineIcon(c,icons[i],i==selected?0xFFFFFFFF:muted(c));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(c,24),UiKit.dp(c,24)));
            TextView label=secondary(c,labels[i]);label.setTextColor(i==selected?0xFFFFFFFF:text(c));label.setGravity(Gravity.CENTER);label.setTextSize(12);
            label.setMaxLines(2);label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tab.addView(label,UiKit.matchWrap(c,4,0));tab.setSelected(i==selected);
            destination(c,tab,labels[i]+(i==selected?"، برگه انتخاب‌شده":"، باز کردن"),accent(c));
            tab.setOnClickListener(v->{
                if(index==selected)return;
                if(index==4){
                    String[] more={"ثبت سریع","حسابداری قبلی","خط زمانی","تنظیمات","جست‌وجو","تاریخچه"};
                    Class<?>[] pages={QuickAddActivity.class,LedgerActivity.class,TimelineActivity.class,SettingsActivity.class,SearchActivity.class,HistoryActivity.class};
                    new android.app.AlertDialog.Builder(c).setTitle("دسترسی‌های بیشتر")
                        .setItems(more,(dialog,which)->c.startActivity(new android.content.Intent(c,pages[which]))).show();
                }else{c.startActivity(new android.content.Intent(c,destinations[index]));}
            });
            nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1f));
        }
        return nav;
    }
}
