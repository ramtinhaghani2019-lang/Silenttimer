package com.example.silenttimer;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Orbit visual language, confined to the home; data and actions live in MainActivity. */
final class R03OrbitHomeUi {
    private R03OrbitHomeUi(){}
    static final int WHITE=0xFFF3F6FF, PALE=0xFFCEE5FF, CYAN=0xFF8EEFFF, INK=0xFF14234C;
    static final int BLUE=0xFF174A8F, PURPLE=0xFF5034A6, BUDGET_BLUE=0xFF253B71, BUDGET_PURPLE=0xFF343196;
    static int bg(Context c){return R03HomeUi.dark(c)?0xFF080C1D:0xFFE9EEFC;}
    static int panelColor(Context c){return R03HomeUi.dark(c)?0xFF151D37:0xFFFFFFFF;}
    static int border(Context c){return R03HomeUi.dark(c)?0xFF253355:0xFFD4DCF2;}
    static int actionColor(Context c){return R03HomeUi.dark(c)?0xFF8EEFFF:0xFF00677E;}
    static int titleColor(Context c){return R03HomeUi.dark(c)?WHITE:INK;}
    static int noteColor(Context c){return R03HomeUi.dark(c)?0xFFB3BEDB:0xFF59698F;}
    static int budgetNegative(){return 0xFFFFC1DA;}
    static void applyWindow(android.app.Activity a){
        R03HomeUi.applyWindow(a);int color=bg(a);
        a.getWindow().setStatusBarColor(color);a.getWindow().setNavigationBarColor(color);a.getWindow().getDecorView().setBackgroundColor(color);
    }
    private static GradientDrawable surface(Context c,int a,int b,int edge,int r){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TR_BL,new int[]{a,b});
        d.setCornerRadius(UiKit.dp(c,r));d.setStroke(UiKit.dp(c,1),edge);return d;
    }
    private static Drawable orbit(Context c,int first,int second,int radius){
        GradientDrawable bg=surface(c,first,second,0xFF7395DC,radius);
        Drawable lines=new Drawable(){
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas canvas){
                Rect b=getBounds();if(b.width()<1||b.height()<1)return;
                float r=UiKit.dp(c,radius);
                canvas.save();Path clip=new Path();clip.addRoundRect(new RectF(b),r,r,Path.Direction.CW);canvas.clipPath(clip);
                float origin=b.left+b.width()*.09f, cy=b.top+b.height()*.48f;
                float scale=Math.min(b.width()*.3f,b.height()*.45f);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(UiKit.dp(c,1));p.setColor(0x397AC9FF);
                for(int i=1;i<=5;i++)canvas.drawCircle(origin,cy,scale*i/2f,p);
                p.setStyle(Paint.Style.FILL);p.setColor(0x66D2F8FF);canvas.drawCircle(origin+scale,cy-scale*.58f,UiKit.dp(c,3),p);
                canvas.restore();
            }
            @Override public void setAlpha(int a){p.setAlpha(a);}
            @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        return new LayerDrawable(new Drawable[]{bg,lines});
    }
    static LinearLayout panel(Context c,boolean focus){
        LinearLayout p=R03HomeUi.panel(c,false);
        int a=panelColor(c),b=focus?(R03HomeUi.dark(c)?0xFF252A51:0xFFF1EDFF):a;
        p.setBackground(surface(c,a,b,border(c),23));
        p.setPadding(UiKit.dp(c,13),UiKit.dp(c,12),UiKit.dp(c,13),UiKit.dp(c,12));
        return p;
    }
    static LinearLayout masthead(Context c){
        LinearLayout p=R03HomeUi.panel(c,false);
        p.setBackgroundColor(bg(c));p.setPadding(UiKit.dp(c,4),UiKit.dp(c,7),UiKit.dp(c,4),UiKit.dp(c,2));
        return p;
    }
    static TextView heroTitle(Context c,String label,float size){
        TextView t=R03HomeUi.heading(c,label);t.setTextColor(titleColor(c));t.setTextSize(size);return t;
    }
    static TextView heroDetail(Context c,String label){
        TextView t=R03HomeUi.secondary(c,label);t.setTextColor(noteColor(c));return t;
    }
    static TextView overline(Context c,String label){
        TextView t=heroDetail(c,label);t.setTextColor(actionColor(c));t.setTypeface(UiKit.appFace(c,true));t.setTextSize(10f);t.setLetterSpacing(.08f);return t;
    }
    static FrameLayout heroAction(Context c,String kind,String description){
        FrameLayout f=R03HomeUi.headerAction(c,kind,description,actionColor(c));
        f.setBackground(surface(c,panelColor(c),panelColor(c),border(c),18));return f;
    }
    static Button heroButton(Context c,String label){
        Button b=R03HomeUi.button(c,label,false);b.setTextColor(titleColor(c));
        b.setBackground(surface(c,panelColor(c),panelColor(c),border(c),15));b.setTextSize(12.5f);return b;
    }
    static Button quickAction(Context c){
        Button b=R03HomeUi.button(c,"＋ ثبت سریع",true);b.setTextColor(INK);b.setTextSize(16f);
        b.setBackground(surface(c,0xFF6DDFFD,0xFFB8AAFF,0xFF8CBBED,18));
        b.setMinHeight(UiKit.dp(c,52));b.setContentDescription("ثبت سریع اطلاعات در نکسا");return b;
    }
    static LinearLayout agenda(Context c){
        LinearLayout p=panel(c,false);p.setBackground(orbit(c,BLUE,PURPLE,25));
        p.setMinimumHeight(UiKit.dp(c,156));p.setPadding(UiKit.dp(c,16),UiKit.dp(c,14),UiKit.dp(c,16),UiKit.dp(c,14));return p;
    }
    static TextView agendaText(Context c,String label,boolean strong,float size){
        TextView t=strong?R03HomeUi.heading(c,label):R03HomeUi.secondary(c,label);
        t.setTextColor(strong?WHITE:PALE);t.setTextSize(size);return t;
    }
    static LinearLayout metric(Context c,TextView value,String label){
        LinearLayout p=new LinearLayout(c);p.setOrientation(LinearLayout.VERTICAL);p.setGravity(Gravity.CENTER_HORIZONTAL);
        value.setGravity(Gravity.CENTER);value.setTextColor(WHITE);
        p.addView(value,UiKit.matchWrap(c));
        TextView text=agendaText(c,label,false,12);text.setGravity(Gravity.CENTER);
        p.addView(text,UiKit.matchWrap(c,2,1));return p;
    }
    static LinearLayout balanceCard(Context c,String title,String kind,int color,boolean featured){
        LinearLayout p=panel(c,false);p.setMinimumHeight(UiKit.dp(c,92));
        if(featured)p.setBackground(orbit(c,BUDGET_BLUE,BUDGET_PURPLE,23));
        LinearLayout top=new LinearLayout(c);top.setGravity(Gravity.CENTER_VERTICAL);top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView label=featured?agendaText(c,title,true,13):heroDetail(c,title);
        label.setTypeface(UiKit.appFace(c,true));label.setTextSize(13f);
        top.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        NexaOutlineIcon icon=new NexaOutlineIcon(c,kind,featured?CYAN:color);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(c,22),UiKit.dp(c,22)));p.addView(top);
        return p;
    }
    /** The real stored budget and expense tiles have a responsive asymmetric width.
     * Each remains independently tappable and voice accessible. */
    static void personalPair(Context c,LinearLayout root,View budget,View expense){
        LinearLayout row=new LinearLayout(c);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        boolean stack=R03HomeUi.compactGridNeedsStack(c);
        row.setOrientation(stack?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        if(stack){row.addView(budget,UiKit.matchWrap(c,0,6));row.addView(expense,UiKit.matchWrap(c));}
        else{
            LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-2,1.55f);a.setMarginEnd(UiKit.dp(c,5));row.addView(budget,a);
            LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,-2,1f);b.setMarginStart(UiKit.dp(c,5));row.addView(expense,b);
        }
        root.addView(row,UiKit.matchWrap(c,0,7));
    }
    static String budgetPercent(long cap,long expense){
        if(cap<=0||expense<0)return "";
        java.math.BigDecimal percent=java.math.BigDecimal.valueOf(expense).multiply(java.math.BigDecimal.valueOf(100))
                .divide(java.math.BigDecimal.valueOf(cap),1,java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        return R03HomeUi.faDigits(percent.toPlainString().replace('.', '٫'))+"٪ مصرف‌شده";
    }
    static int budgetProgress(long cap,long expense){
        if(cap<=0||expense<=0)return 0;
        if(expense>=cap)return 1000;
        return java.math.BigDecimal.valueOf(expense).multiply(java.math.BigDecimal.valueOf(1000))
                .divide(java.math.BigDecimal.valueOf(cap),0,java.math.RoundingMode.HALF_UP).intValue();
    }
    static LinearLayout miniShortcut(Context c,String kind,String title){
        LinearLayout card=panel(c,false);card.setPadding(UiKit.dp(c,4),UiKit.dp(c,9),UiKit.dp(c,4),UiKit.dp(c,9));
        card.setGravity(Gravity.CENTER);card.setMinimumHeight(UiKit.dp(c,92));
        int a=0xFF3454B4,b=0xFF5255AF;
        if("today".equals(kind)){a=0xFF2469AF;b=0xFF314AA6;}
        else if("reminders".equals(kind)){a=0xFF5445B5;b=0xFF7541AC;}
        else if("docs".equals(kind)){a=0xFF087E86;b=0xFF236EA9;}
        FrameLayout holder=new FrameLayout(c);holder.setBackground(surface(c,a,b,b,15));
        NexaOutlineIcon icon=new NexaOutlineIcon(c,kind,0xFFFFFFFF);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.addView(icon,new FrameLayout.LayoutParams(UiKit.dp(c,25),UiKit.dp(c,25),Gravity.CENTER));
        card.addView(holder,new LinearLayout.LayoutParams(UiKit.dp(c,42),UiKit.dp(c,42)));
        TextView t=heroTitle(c,title,12.5f);t.setGravity(Gravity.CENTER);t.setMaxLines(2);
        card.addView(t,UiKit.matchWrap(c,5,0));R03HomeUi.destination(c,card,"باز کردن "+title,actionColor(c));return card;
    }
    static LinearLayout bottomNav(Context c){
        LinearLayout nav=R03HomeUi.bottomNav(c);nav.setBackground(surface(c,panelColor(c),panelColor(c),border(c),23));
        View selected=nav.getChildAt(0);selected.setBackground(surface(c,0xFF285DC0,0xFF6443C0,0xFF6443C0,17));
        return nav;
    }
}
