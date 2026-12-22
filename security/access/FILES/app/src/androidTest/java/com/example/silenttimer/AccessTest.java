package com.example.silenttimer;
import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class AccessTest {
    private void send(View v,int action,int x){
        MotionEvent e=MotionEvent.obtain(0,1,action,x,20,0);
        try{assertTrue(v.onTouchEvent(e));}finally{e.recycle();}
    }
    @Test public void accessChart(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            MarketHistoryView chart=new MarketHistoryView(c);
            assertFalse(chart.performClick());
            chart.setValues(Arrays.asList(10d,20d));
            double[] last={0};
            chart.setOnPointSelectedListener((t,p)->last[0]=p);
            assertTrue(chart.isFocusable());
            assertTrue(chart.performClick());
            assertEquals(10,last[0],0);
            assertTrue(chart.performClick());
            assertEquals(20,last[0],0);
            assertTrue(chart.getContentDescription().toString().contains("ریال"));
            chart.performClick();assertEquals(10,last[0],0);
            chart.setValues(null);assertFalse(chart.isClickable());
        });
    }
    @Test public void accessImage(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            ZoomImageView v=new ZoomImageView(c);
            v.setImageDrawable(new android.graphics.drawable.BitmapDrawable(c.getResources(),
                android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888)));
            v.layout(0,0,320,320);
            send(v,0,10);send(v,1,10);
            assertEquals(2,v.getImageMatrix().mapRadius(1),0.01);
            send(v,0,10);send(v,2,200);send(v,1,200);
            assertEquals(2,v.getImageMatrix().mapRadius(1),0.01);
            assertTrue(v.performClick());assertTrue(v.getImageMatrix().isIdentity());
        });
    }
    @Test public void accessWidget(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            View v=LayoutInflater.from(c).inflate(R.layout.nexa_widget,null);
            assertEquals("۳۰ دقیقه",((TextView)v.findViewById(R.id.widget_30)).getText().toString());
            assertEquals("۶۰ دقیقه",((TextView)v.findViewById(R.id.widget_60)).getText().toString());
            assertEquals("توقف",((TextView)v.findViewById(R.id.widget_stop)).getText().toString());
        });
    }
}
