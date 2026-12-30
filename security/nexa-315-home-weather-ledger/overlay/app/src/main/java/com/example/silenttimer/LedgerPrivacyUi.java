package com.example.silenttimer;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared transient display only for home debt/receivable cards and ledger. */
final class LedgerPrivacyUi {
    private static final LedgerAmountVisibility state=new LedgerAmountVisibility();
    private LedgerPrivacyUi(){}
    static boolean shown(Context c){return state.shown(NexaStore.lockEnabled(c),SecurityGate.token(),SecurityGate.invalidation());}
    static void hide(){state.hide();}
    static Button eye(Context c,Runnable changed){
        Button b=UiKit.secondaryButton(c,"");
        b.setMinHeight(UiKit.dp(c,48));b.setMinimumHeight(UiKit.dp(c,48));b.setMinWidth(UiKit.dp(c,48));
        b.setTextSize(12f);b.setSingleLine(false);
        update(c,b,shown(c));
        b.setOnClickListener(v->{state.toggle(NexaStore.lockEnabled(c),SecurityGate.token(),SecurityGate.invalidation());changed.run();});
        return b;
    }
    static void update(Context c,Button b,boolean revealed){
        if(b==null)return;
        String action=revealed?"پنهان‌کردن مبالغ":"نمایش مبالغ";
        b.setText(action);b.setContentDescription((revealed?"مبالغ نمایش داده می‌شوند؛ ":"مبالغ پنهان هستند؛ ")+action);
        b.setSelected(revealed);
        Eye icon=new Eye(!revealed,b.getCurrentTextColor());
        int size=UiKit.dp(c,20);icon.setBounds(0,0,size,size);
        b.setCompoundDrawablesRelative(icon,null,null,null);b.setCompoundDrawablePadding(UiKit.dp(c,5));
    }
    static void text(TextView text,String value,boolean revealed){
        if(text==null)return;
        text.setText(LedgerAmountVisibility.display(revealed,value));
        // Never retain an old amount in accessibility description when hidden.
        text.setContentDescription(revealed?null:"مبلغ پنهان است");
    }
    private static final class Eye extends Drawable {
        private final boolean crossed;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Eye(boolean crossed,int color){this.crossed=crossed;paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.7f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);}
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();canvas.save();canvas.translate(b.left,b.top);canvas.scale(b.width()/24f,b.height()/24f);
            Path eye=new Path();eye.moveTo(2,12);eye.quadTo(12,1,22,12);eye.quadTo(12,23,2,12);eye.close();
            canvas.drawPath(eye,paint);canvas.drawCircle(12,12,3,paint);if(crossed)canvas.drawLine(4,3,20,21,paint);canvas.restore();
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
