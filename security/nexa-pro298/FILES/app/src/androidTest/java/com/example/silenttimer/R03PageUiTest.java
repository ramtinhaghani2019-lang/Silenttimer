package com.example.silenttimer;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

/** Device test definitions; execute only when Android instrumentation is available. */
public class R03PageUiTest {
    @Test public void navigationSelectionAndPageStyle(){
        Context c=ApplicationProvider.getApplicationContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            assertFalse(R03PageUi.enabled(c));
            assertEquals(UiKit.RED,R03PageUi.tone(c,UiKit.RED));
            for(int selected:new int[]{-1,0,1,2,3}){
                LinearLayout nav=R03HomeUi.bottomNav(c,selected);
                assertEquals(5,nav.getChildCount());
                for(int i=0;i<5;i++){
                    assertEquals(i==selected,nav.getChildAt(i).isSelected());
                    assertTrue(nav.getChildAt(i).isFocusable());
                    assertNotNull(nav.getChildAt(i).getContentDescription());
                }
            }
            TextView active=R03PageUi.chip(c,"آزمایشی",true);
            assertTrue(active.isSelected());
            assertEquals(R03HomeUi.primaryInk(c),active.getCurrentTextColor());
            assertTrue(active.getMinHeight()>=UiKit.dp(c,48));
        });
    }
}
