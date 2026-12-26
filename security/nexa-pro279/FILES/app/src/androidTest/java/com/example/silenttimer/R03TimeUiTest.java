package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Switch;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
public class R03TimeUiTest {
    @Test public void readThemeAndRenderLocalControls(){
        Context base=ApplicationProvider.getApplicationContext();
        String isolated="r03_time_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);
            }
        };
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                assertFalse(R03TimeUi.enabled(base));
                for(boolean dark:new boolean[]{false,true}){
                    R03HomeUi.setDark(c,dark);
                    LinearLayout metric=R03TimeUi.metric(c,"تایمر","۳۰",UiKit.GREEN);
                    assertEquals(2,metric.getChildCount());
                    assertEquals(R03HomeUi.muted(c),((TextView)metric.getChildAt(0)).getCurrentTextColor());
                    TextView card=R03TimeUi.navCard(c,"◷","آزمون","نمونه");
                    assertEquals(R03HomeUi.text(c),card.getCurrentTextColor());
                    assertTrue(card.isFocusable());
                    assertTrue(card.getMinHeight()>=UiKit.dp(c,56));
                    Switch status=R03TimeUi.styledSwitch(c);
                    assertEquals(R03HomeUi.text(c),status.getCurrentTextColor());
                    assertFalse(status.isChecked());
                    LinearLayout nav=R03TimeUi.bottomNav(c,-1,v->{},v->{},v->{},v->{});
                    assertEquals(1,nav.getChildCount());
                }
            });
        } finally {base.deleteSharedPreferences(isolated);}
    }
}
