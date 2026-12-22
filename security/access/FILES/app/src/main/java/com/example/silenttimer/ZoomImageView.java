package com.example.silenttimer;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.ImageView;

/** Lightweight pinch-to-zoom image view for receipt/document previews. */
public class ZoomImageView extends ImageView {
    private static final int NONE=0, DRAG=1, ZOOM=2;
    private final Matrix matrix=new Matrix();
    private final Matrix saved=new Matrix();
    private final PointF start=new PointF();
    private final PointF mid=new PointF();
    private int mode=NONE;
    private float oldDist=1f;
    private float scale=1f;

    public ZoomImageView(Context c){super(c);init();}
    public ZoomImageView(Context c, AttributeSet a){super(c,a);init();}
    public ZoomImageView(Context c, AttributeSet a,int s){super(c,a,s);init();}

    private boolean tap;
    private void describe(){
        setContentDescription(getContext().getString(matrix.isIdentity()?R.string.nx_zoom:R.string.nx_reset));
    }
    private void init(){
        setFocusable(true);setClickable(true);describe();
        setScaleType(ScaleType.MATRIX);
        setImageMatrix(matrix);
    }

    public void resetZoom(){
        matrix.reset();scale=1f;setImageMatrix(matrix);describe();invalidate();
    }

    @Override public boolean performClick(){
        if(matrix.isIdentity()){
            scale=2f;matrix.setScale(scale,scale,getWidth()/2f,getHeight()/2f);
            setImageMatrix(matrix);describe();
        }else resetZoom();
        super.performClick();
        return true;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                tap=true;saved.set(matrix);start.set(e.getX(),e.getY());mode=DRAG;break;
            case MotionEvent.ACTION_POINTER_DOWN:
                tap=false;oldDist=spacing(e);if(oldDist>10f){saved.set(matrix);midPoint(mid,e);mode=ZOOM;}break;
            case MotionEvent.ACTION_MOVE:
                if(mode==DRAG){
                    if(tap&&Math.hypot(e.getX()-start.x,e.getY()-start.y)<=android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop())break;
                    tap=false;matrix.set(saved);matrix.postTranslate(e.getX()-start.x,e.getY()-start.y);}
                else if(mode==ZOOM){float nd=spacing(e);if(nd>10f){float factor=nd/oldDist;float next=scale*factor;if(next<1f)factor=1f/scale;else if(next>6f)factor=6f/scale;matrix.set(saved);matrix.postScale(factor,factor,mid.x,mid.y);}}
                setImageMatrix(matrix);break;
            case MotionEvent.ACTION_CANCEL:
                tap=false;matrix.set(saved);setImageMatrix(matrix);mode=NONE;describe();break;
            case MotionEvent.ACTION_UP:
                if(tap&&mode==DRAG&&Math.hypot(e.getX()-start.x,e.getY()-start.y)<=android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop())performClick();
            case MotionEvent.ACTION_POINTER_UP:
                if(mode==ZOOM){float[] vals=new float[9];matrix.getValues(vals);scale=Math.max(1f,Math.min(6f,vals[Matrix.MSCALE_X]));}
                tap=false;mode=NONE;describe();break;
        }
        return true;
    }
    private float spacing(MotionEvent e){if(e.getPointerCount()<2)return 0;float x=e.getX(0)-e.getX(1),y=e.getY(0)-e.getY(1);return (float)Math.sqrt(x*x+y*y);}
    private void midPoint(PointF p,MotionEvent e){p.set((e.getX(0)+e.getX(1))/2f,(e.getY(0)+e.getY(1))/2f);}
}
