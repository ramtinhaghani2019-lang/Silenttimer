package com.example.silenttimer;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.TextView;

/** A drag stays a drag even if the pointer returns to its starting point. */
public final class TimerBubbleView extends TextView {
    interface Drag { void move(int dx,int dy); }
    private final int slop;
    private float downX,downY;
    private boolean tracking,dragged;
    private Drag drag;
    public TimerBubbleView(Context context){
        super(context);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
    }
    void setDrag(Drag callback){drag=callback;}
    @Override public boolean performClick(){return super.performClick();}
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            tracking=true;dragged=false;
            downX=e.getRawX();downY=e.getRawY();
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
            tracking=false;
            return true;
        }
        if(!tracking)return true;
        int dx=Math.round(e.getRawX()-downX),dy=Math.round(e.getRawY()-downY);
        if(Math.hypot(dx,dy)>slop)dragged=true;
        if(action==MotionEvent.ACTION_MOVE&&dragged&&drag!=null){
            drag.move(dx,dy);
            downX+=dx;downY+=dy;
        }
        if(action==MotionEvent.ACTION_UP){
            tracking=false;
            if(!dragged)performClick();
        }
        return true;
    }
}
