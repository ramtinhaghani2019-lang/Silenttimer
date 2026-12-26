package com.example.silenttimer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Responsive Persian RTL market chart with accurate non-zero y-axis scaling.
 * Values are never interpolated, normalized to zero, or substituted. */
public final class MarketHistoryView extends View {
    public interface OnPointSelectedListener { void onSelect(long time,double price); }
    private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axis=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Double> values=new ArrayList<>();
    private final List<Long> times=new ArrayList<>();
    private OnPointSelectedListener listener;
    private int highlighted=-1;
    private String priceUnit="ریال";
    private int rangeDays=7;
    public void setPriceUnit(String unit){priceUnit=unit==null?"ریال":unit;invalidate();}
    public void setRangeDays(int days){rangeDays=Math.max(1,days);invalidate();}
    private final Path path=new Path(),area=new Path();
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        top=UiKit.dp(getContext(),22);
        bottom=h-UiKit.dp(getContext(),38);
        fill.setShader(bottom>top?new LinearGradient(0,top,0,bottom,
            R03DocumentUi.enabled(getContext())?UiKit.withAlpha(R03HomeUi.accent(getContext()),0x38):0x50E8BC6B,R03DocumentUi.enabled(getContext())?UiKit.withAlpha(R03HomeUi.accent(getContext()),0):0x00E8BC6B,Shader.TileMode.CLAMP):null);
    }
    private float left,top,right,bottom;
    public MarketHistoryView(Context c){
        super(c);setSeries(null,null);
        line.setColor(R03DocumentUi.tone(c,UiKit.GOLD));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(UiKit.dp(c,2));
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        dot.setColor(R03DocumentUi.tone(c,UiKit.GOLD));
        dot.setStyle(Paint.Style.FILL);
        axis.setColor(R03DocumentUi.enabled(c)?UiKit.withAlpha(R03HomeUi.muted(c),0x38):0x335C7796);
        axis.setStrokeWidth(UiKit.dp(c,1));
        label.setColor(R03DocumentUi.tone(c,UiKit.MUTED));
        label.setTextSize(UiKit.dp(c,10));
        setMinimumHeight(UiKit.dp(c,225));

    }
    public void setOnPointSelectedListener(OnPointSelectedListener l){listener=l;}
    public void setValues(List<Double> points){setSeries(points,null);}
    public void setSeries(List<Double> points,List<Long> dates){
        values.clear();times.clear();
        if(points!=null)for(int i=0;i<points.size();i++){
            double v=points.get(i);
            if(!Double.isFinite(v)||v<=0)continue;
            values.add(v);
            times.add(dates!=null&&i<dates.size()?dates.get(i):(long)i);
        }
        tapped=-1;highlighted=-1;
        setClickable(!values.isEmpty());setFocusable(!values.isEmpty());
        setContentDescription(getContext().getString(values.isEmpty()?R.string.nx_empty_chart:R.string.nx_chart));
        invalidate();
    }
    private String compact(double v){
        if(!Double.isFinite(v))return "—";
        if(Math.abs(v)>=1000000000d)return PersianFinancialDisplay.digits(String.format(Locale.US,"%.1f",v/1000000000d))+" میلیارد";
        if(Math.abs(v)>=1000000d)return PersianFinancialDisplay.digits(String.format(Locale.US,"%.1f",v/1000000d))+" میلیون";
        if(Math.abs(v)>=1000d)return PersianFinancialDisplay.digits(String.format(Locale.US,"%.1f",v/1000d))+" هزار";
        return PersianFinancialDisplay.amount2(v);
    }
    private float chartX(int i){
        if(values.size()<2)return left+(right-left)*0.5f;
        long start=times.get(0),end=times.get(times.size()-1);
        if(start<end){return left+(right-left)*(times.get(i)-start)/(float)(end-start);}
        return left+(right-left)*i/(float)(values.size()-1);
    }
    private float chartY(double v,double min,double max){
        return (float)(bottom-(bottom-top)*(v-min)/(max-min));
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight();
        left=UiKit.dp(getContext(),10);right=w-UiKit.dp(getContext(),98);

        label.setTextAlign(Paint.Align.LEFT);label.setColor(R03DocumentUi.tone(getContext(),UiKit.GOLD));
        c.drawText("مقیاس: "+priceUnit, left, UiKit.dp(getContext(),12),label);
        label.setColor(R03DocumentUi.tone(getContext(),UiKit.MUTED));
        if(right<=left||bottom<=top)return;
        for(int i=0;i<=4;i++){
            float y=top+(bottom-top)*i/4f;
            c.drawLine(left,y,right,y,axis);
        }
        if(values.isEmpty()){
            label.setTextAlign(Paint.Align.CENTER);
            c.drawText("داده‌ای برای این بازه ثبت نشده",w/2,h/2,label);
            return;
        }
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(double v:values){min=Math.min(min,v);max=Math.max(max,v);}
        double diff=max-min;
        double padding=diff>0?diff*0.09d:Math.max(Math.abs(min)*0.01d,1d);
        min=Math.max(0,min-padding);max=max+padding;
        if(max<=min)max=min+1d;
        label.setTextAlign(Paint.Align.LEFT);
        for(int i=0;i<=4;i++){
            double v=max-(max-min)*i/4d;
            float y=top+(bottom-top)*i/4f;
            c.drawText(compact(v),right+UiKit.dp(getContext(),5),y+UiKit.dp(getContext(),4),label);
        }
        if(values.size()==1){
            float x=chartX(0),y=chartY(values.get(0),min,max);
            c.drawCircle(x,y,UiKit.dp(getContext(),4),dot);
            drawDates(c);return;
        }
        // Never join observations across multi-day missing-data gaps.
        boolean hasLargeGap=false;
        path.rewind();
        for(int i=0;i<values.size();i++){
            float x=chartX(i),y=chartY(values.get(i),min,max);
            boolean gap=i>0 && times.get(i)-times.get(i-1)>48L*60*60*1000;
            if(gap)hasLargeGap=true;
            if(i==0||gap)path.moveTo(x,y);else path.lineTo(x,y);
        }
        if(!hasLargeGap){
            area.set(path);
            area.lineTo(chartX(values.size()-1),bottom);
            area.lineTo(chartX(0),bottom);
            area.close();

            c.drawPath(area,fill);
        }
        c.drawPath(path,line);
        int tip=highlighted>=0&&highlighted<values.size()?highlighted:values.size()-1;
        float x=chartX(tip),y=chartY(values.get(tip),min,max);
        c.drawCircle(x,y,UiKit.dp(getContext(),5),dot);
        if(highlighted>=0){
            c.drawLine(x,top,x,bottom,axis);
            dot.setColor(R03DocumentUi.enabled(getContext())?R03HomeUi.subColor(getContext()):UiKit.CARD_2);c.drawCircle(x,y,UiKit.dp(getContext(),2),dot);
            dot.setColor(R03DocumentUi.tone(getContext(),UiKit.GOLD));
        }
        drawDates(c);
    }
    /** Solar-date labels are based on actual timestamps rather than sample index. */
    private void drawDates(Canvas c){
        if(times.isEmpty())return;
        long start=times.get(0),end=times.get(times.size()-1);
        int ticks=rangeDays<=7?Math.min(7,getWidth()/UiKit.dp(getContext(),53)):
            rangeDays<=30?4:3;
        ticks=Math.max(2,ticks);
        label.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<ticks;i++){
            float f=i/(float)(ticks-1);
            long t=start+(long)((end-start)*f);
            int[] j=PersianDateUtil.fromMillis(t);
            String date=PersianFinancialDisplay.digits(String.format(Locale.US,"%02d/%02d",j[2],j[1]));
            c.drawText(date,left+(right-left)*f,bottom+UiKit.dp(getContext(),20),label);
        }
    }
    private int tapped=-1;
    private void select(int i){
        highlighted=i;invalidate();
        String date=times.get(i)>100000000000L?PersianDateUtil.pretty(times.get(i)):"";
        setContentDescription(PersianFinancialDisplay.digits(getContext().getString(R.string.nx_point,
            String.valueOf(i+1),String.valueOf(values.size()),PersianFinancialDisplay.amount2(values.get(i)),priceUnit,date)));
        if(listener!=null)listener.onSelect(times.get(i),values.get(i));
    }
    @Override public boolean performClick(){
        if(values.isEmpty())return false;
        int i=tapped>=0?tapped:(highlighted+1)%values.size();
        tapped=-1;select(i);
        super.performClick();return true;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(values.isEmpty())return super.onTouchEvent(e);
        if(e.getAction()==MotionEvent.ACTION_DOWN || e.getAction()==MotionEvent.ACTION_MOVE){
            int index=0;float best=Float.POSITIVE_INFINITY;
            for(int i=0;i<values.size();i++){
                float d=Math.abs(e.getX()-chartX(i));if(d<best){best=d;index=i;}
            }
            if(e.getAction()==MotionEvent.ACTION_DOWN)tapped=index;
            else if(index!=highlighted){tapped=-1;select(index);}
            return true;
        }
        if(e.getAction()==MotionEvent.ACTION_UP){if(tapped>=0)performClick();return true;}
        if(e.getAction()==MotionEvent.ACTION_CANCEL){tapped=-1;return true;}
        return super.onTouchEvent(e);
    }
}
