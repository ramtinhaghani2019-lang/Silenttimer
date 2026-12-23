package com.example.silenttimer;
import android.content.Context;
import android.view.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public class TimerBubbleTest {
    private void send(View v,int action,int x){
        MotionEvent e=MotionEvent.obtain(0,1,action,x,20,0);
        try{assertTrue(v.onTouchEvent(e));}finally{e.recycle();}
    }
    @Test public void bubbleDragReturn(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            TimerBubbleView v=new TimerBubbleView(c);
            int[] state={0,0};
            v.setOnClickListener(view->state[0]++);
            v.setDrag((x,y)->state[1]+=x);
            send(v,0,10);send(v,2,310);assertEquals(300,state[1]);
            send(v,2,10);send(v,1,10);
            assertArrayEquals(new int[]{0,0},state);
            send(v,0,10);send(v,3,10);send(v,1,10);
            assertEquals(0,state[0]);
            send(v,0,10);send(v,1,10);
            assertEquals(1,state[0]);
            assertTrue(v.performClick());assertEquals(2,state[0]);
        });
    }
    @Test public void bubbleVolumeLabels(){
        Context c=ApplicationProvider.getApplicationContext();
        assertEquals("شدت صدا: ۰٪",SettingsActivity.volumeLabel(c,0,0));
        assertEquals("شدت صدا: ۹۵٪ (حداقل ایمن ۸۰٪)",SettingsActivity.volumeLabel(c,95,80));
    }
}
