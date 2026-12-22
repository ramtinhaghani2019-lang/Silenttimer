package com.example.silenttimer;
import android.content.Context;
import android.graphics.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class PerformanceTest {
    @Test public void perfCadence(){
        long start=120000L;
        int idle=0,live=0;
        for(long t=start;t<start+60000;t+=HomeRefreshGate.delay(t,0,t,start))idle++;
        for(long t=start;t<start+60000;t+=HomeRefreshGate.delay(t,start+60000,t,start))live++;
        assertEquals(2,idle);
        assertEquals(60,live);
        assertEquals(230,HomeRefreshGate.delay(start,start+230,start,start));
        assertEquals(100,HomeRefreshGate.delay(start-100,0,start,start));
        assertEquals(500,HomeRefreshGate.delay(start+29500,start,start,start));
    }
    @Test public void perfDraw(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            RingTimerView ring=new RingTimerView(c);
            ring.layout(0,0,300,300);
            Bitmap a=Bitmap.createBitmap(900,600,Bitmap.Config.ARGB_8888);
            Bitmap b=Bitmap.createBitmap(900,600,Bitmap.Config.ARGB_8888);
            ring.setProgress(0);ring.draw(new Canvas(a));
            ring.setProgress(1);ring.draw(new Canvas(b));
            assertFalse(a.sameAs(b));
            MarketHistoryView chart=new MarketHistoryView(c);
            chart.layout(0,0,800,400);
            chart.setSeries(Arrays.asList(10d,20d),Arrays.asList(1L,300000001L));
            chart.draw(new Canvas(a));
            a.eraseColor(0);b.eraseColor(0);
            chart.layout(0,0,900,600);
            chart.setSeries(Arrays.asList(10d,18d,12d),Arrays.asList(1L,10001L,20001L));
            chart.draw(new Canvas(a));
            assertFalse(a.sameAs(b));
            chart.draw(new Canvas(b));
            assertTrue(a.sameAs(b));
            a.recycle();b.recycle();
        });
    }
}
