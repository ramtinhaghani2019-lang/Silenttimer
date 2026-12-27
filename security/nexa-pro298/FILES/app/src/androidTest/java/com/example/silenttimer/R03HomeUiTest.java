package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.LinearLayout;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;

/** Device-side tests for the scoped appearance preference, palette, home controls. */
public class R03HomeUiTest {
    @Test public void appearancePreferenceIsSeparateAndReversible() {
        Context base=ApplicationProvider.getApplicationContext();
        String isolated="r03_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:R03Appearance.STORE.equals(name)?isolated+"_style":name,mode);
            }
        };
        try {
            java.util.Map<String,?> layoutBefore=c.getSharedPreferences(HomeLayout.STORE,0).getAll();
            assertFalse(R03HomeUi.dark(c));
            assertEquals(0xFFE9EEFC,R03HomeUi.bg(c));
            R03HomeUi.setDark(c,true);
            assertTrue(R03HomeUi.dark(c));
            assertEquals(0xFF080C1D,R03HomeUi.bg(c));
            R03HomeUi.setDark(c,false);
            assertFalse(R03HomeUi.dark(c));
            assertEquals(layoutBefore,c.getSharedPreferences(HomeLayout.STORE,0).getAll());
            c.getSharedPreferences(R03HomeUi.STORE,0).edit().putString(R03HomeUi.MODE,"invalid").apply();
            assertFalse(R03HomeUi.dark(c));
        } finally {base.deleteSharedPreferences(isolated);base.deleteSharedPreferences(isolated+"_style");}
    }
    @Test public void r03ViewConstructionAndRoutes(){
        Context c=ApplicationProvider.getApplicationContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Button primary=R03HomeUi.button(c,"ثبت سریع",true);
            assertEquals(R03HomeUi.primaryInk(c),primary.getCurrentTextColor());
            assertTrue(primary.getMinHeight()>=UiKit.dp(c,48));
            LinearLayout nav=R03HomeUi.bottomNav(c);
            assertEquals(5,nav.getChildCount());
            for(int i=0;i<5;i++){
                assertTrue(nav.getChildAt(i).isFocusable());
                assertTrue(nav.getChildAt(i).isClickable());
                assertNotNull(nav.getChildAt(i).getContentDescription());
            }
            assertTrue(nav.getChildAt(0).isSelected());
            assertEquals(6,HomePresets.Mode.values().length);
            LinearLayout panel=R03HomeUi.balanceCard(c,"دریافت",UiKit.GREEN);
            assertEquals(2,panel.getChildCount()); // icon and real metric label, no mock data.
        });
    }
}
