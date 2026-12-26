package com.example.silenttimer;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Premium home presentation only. Every metric and action is owned by MainActivity. */
final class R03LuxuryHomeUi {
    private R03LuxuryHomeUi(){}
    static final int IVORY=0xFFFFF8E8, CHAMPAGNE=0xFFF3D7A5, HERO_MUTED=0xFFE2DAF6;
    static final int HERO_DARK=0xFF211B39, HERO_MID=0xFF30234F, HERO_EDGE=0xFF40336B;
    private static GradientDrawable surface(Context c,int[] colors,int stroke,int radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TR_BL,colors);
        d.setCornerRadius(UiKit.dp(c,radius));d.setStroke(UiKit.dp(c,1),stroke);return d;
    }
    private static Drawable signature(Context c,int first,int second,int radius){
        GradientDrawable bg=surface(c,new int[]{first,second},0xFF796A9E,radius);
        // Decorative geometry only: no data, no animation, no additional input.
        Drawable engraving=new Drawable(){
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas canvas){
                Rect b=getBounds();if(b.width()==0||b.height()==0)return;
                canvas.save();Path clip=new Path();float r=UiKit.dp(c,radius);
                clip.addRoundRect(new RectF(b),r,r,Path.Direction.CW);canvas.clipPath(clip);
                float size=Math.min(b.width(),b.height())*0.68f;
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(UiKit.dp(c,1));p.setColor(0x24F3D7A5);
                for(int i=1;i<=5;i++)canvas.drawCircle(b.left+size*.12f,b.bottom-size*.03f,size*i/4f,p);
                p.setColor(0x12FFFFFF);canvas.drawLine(b.left,b.bottom-size,b.left+size,b.bottom,p);
                canvas.restore();
            }
            @Override public void setAlpha(int a){p.setAlpha(a);}
            @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        return new LayerDrawable(new Drawable[]{bg,engraving});
    }
    static LinearLayout masthead(Context c){
        LinearLayout p=R03HomeUi.panel(c,false);p.setBackground(signature(c,HERO_DARK,HERO_EDGE,28));
        p.setPadding(UiKit.dp(c,15),UiKit.dp(c,14),UiKit.dp(c,15),UiKit.dp(c,14));
        p.setElevation(UiKit.dp(c,R03HomeUi.dark(c)?2:5));return p;
    }
    static TextView heroTitle(Context c,String label,float size){
        TextView t=R03HomeUi.heading(c,label);t.setTextColor(IVORY);t.setTextSize(size);return t;
    }
    static TextView heroDetail(Context c,String label){
        TextView t=R03HomeUi.secondary(c,label);t.setTextColor(HERO_MUTED);return t;
    }
    static TextView overline(Context c,String label){
        TextView t=heroDetail(c,label);t.setTextColor(CHAMPAGNE);t.setTypeface(UiKit.appFace(c,true));t.setTextSize(10f);t.setLetterSpacing(0.10f);return t;
    }
    static FrameLayout heroAction(Context c,String kind,String description){
        FrameLayout f=R03HomeUi.headerAction(c,kind,description,CHAMPAGNE);
        f.setBackground(surface(c,new int[]{0xFF42345D,0xFF352949},0xFF76658A,17));
        return f;
    }
    static Button heroButton(Context c,String label){
        Button b=R03HomeUi.button(c,label,false);b.setTextColor(IVORY);
        b.setBackground(surface(c,new int[]{0xFF48365F,0xFF382D51},0xFF8A756B,16));
        b.setTextSize(12.5f);return b;
    }
    static Button quickAction(Context c){
        Button b=R03HomeUi.button(c,"＋ ثبت سریع",true);b.setTextColor(HERO_DARK);b.setTextSize(16f);
        b.setBackground(surface(c,new int[]{0xFFFFE6B9,0xFFE5BD79},0xFFBA975A,19));
        b.setMinHeight(UiKit.dp(c,56));b.setElevation(UiKit.dp(c,2));
        b.setContentDescription("ثبت سریع اطلاعات در نکسا");return b;
    }
    static LinearLayout panel(Context c,boolean accent){
        LinearLayout p=R03HomeUi.panel(c,accent);
        int a=R03HomeUi.dark(c)?0xFF2C2741:0xFFFFFFFF;
        int b=R03HomeUi.dark(c)?0xFF252438:(accent?0xFFF5F0FF:0xFFFCFAFF);
        p.setBackground(surface(c,new int[]{a,b},R03HomeUi.border(c),23));
        p.setPadding(UiKit.dp(c,14),UiKit.dp(c,13),UiKit.dp(c,14),UiKit.dp(c,13));
        p.setElevation(UiKit.dp(c,R03HomeUi.dark(c)?1:2));return p;
    }
    static LinearLayout balanceCard(Context c,String title,String kind,int color,boolean featured){
        LinearLayout card=panel(c,false);card.setMinimumHeight(UiKit.dp(c,128));
        if(featured)card.setBackground(signature(c,HERO_DARK,HERO_MID,23));
        LinearLayout top=new LinearLayout(c);top.setGravity(Gravity.CENTER_VERTICAL);top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        FrameLayout glyphBox=new FrameLayout(c);int iconTint=featured?CHAMPAGNE:color;
        int iconBg=featured?0xFF4A375D:R03HomeUi.subColor(c);
        glyphBox.setBackground(surface(c,new int[]{iconBg,iconBg},featured?0xFF89708A:R03HomeUi.border(c),13));
        NexaOutlineIcon glyph=new NexaOutlineIcon(c,kind,iconTint);
        glyphBox.addView(glyph,new FrameLayout.LayoutParams(UiKit.dp(c,23),UiKit.dp(c,23),Gravity.CENTER));
        top.addView(glyphBox,new LinearLayout.LayoutParams(UiKit.dp(c,42),UiKit.dp(c,42)));
        TextView label=featured?heroDetail(c,title):R03HomeUi.secondary(c,title);label.setTextSize(13.5f);label.setTypeface(UiKit.appFace(c,true));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMarginStart(UiKit.dp(c,8));top.addView(label,lp);card.addView(top);
        View line=new View(c);line.setBackgroundColor(featured?0x667B698C:R03HomeUi.border(c));card.addView(line,new LinearLayout.LayoutParams(-1,UiKit.dp(c,1)));
        return card;
    }
    static LinearLayout miniShortcut(Context c,String kind,String title){
        LinearLayout card=panel(c,false);card.setPadding(UiKit.dp(c,4),UiKit.dp(c,10),UiKit.dp(c,4),UiKit.dp(c,10));
        card.setGravity(Gravity.CENTER);card.setMinimumHeight(UiKit.dp(c,96));
        FrameLayout holder=new FrameLayout(c);
        holder.setBackground(surface(c,new int[]{R03HomeUi.subColor(c),R03HomeUi.cardColor(c)},R03HomeUi.border(c),16));
        NexaOutlineIcon icon=new NexaOutlineIcon(c,kind,R03HomeUi.accent(c));
        holder.addView(icon,new FrameLayout.LayoutParams(UiKit.dp(c,25),UiKit.dp(c,25),Gravity.CENTER));
        card.addView(holder,new LinearLayout.LayoutParams(UiKit.dp(c,44),UiKit.dp(c,44)));
        TextView label=R03HomeUi.heading(c,title);label.setTextSize(12.5f);label.setGravity(Gravity.CENTER);label.setMaxLines(2);
        card.addView(label,UiKit.matchWrap(c,6,0));R03HomeUi.destination(c,card,"باز کردن "+title,R03HomeUi.accent(c));return card;
    }
    static LinearLayout bottomNav(Context c){
        LinearLayout nav=R03HomeUi.bottomNav(c);nav.setBackground(surface(c,new int[]{R03HomeUi.cardColor(c),R03HomeUi.cardColor(c)},R03HomeUi.border(c),23));
        nav.setElevation(UiKit.dp(c,R03HomeUi.dark(c)?2:6));return nav;
    }
}
