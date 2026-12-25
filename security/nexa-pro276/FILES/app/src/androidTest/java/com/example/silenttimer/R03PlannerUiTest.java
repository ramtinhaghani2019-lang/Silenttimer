package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.widget.Button;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
/** Focused planner widget and scope check; no persistence or alarm operations. */
public class R03PlannerUiTest {
    @Test public void plannerScopeAndBothThemeButtons(){
        Context base=ApplicationProvider.getApplicationContext();
        String isolated="r03_planner_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);
            }
        };
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                assertTrue(R03PlannerUi.plannerEnabled(new RemindersActivity()));
                assertTrue(R03PlannerUi.plannerEnabled(new ReminderEditActivity()));
                assertTrue(R03PlannerUi.plannerEnabled(new DocsActivity()));
                assertFalse(R03PlannerUi.plannerEnabled(base));
                assertEquals(UiKit.RED,R03PlannerUi.plannerTone(base,UiKit.RED));
                for(boolean dark:new boolean[]{false,true}){
                    R03HomeUi.setDark(c,dark);
                    Button b=R03PlannerUi.plannerButton(c,"ذخیره",false,"nexa_secondary");
                    assertEquals(R03HomeUi.text(c),b.getCurrentTextColor());
                    assertEquals("nexa_secondary",b.getTag());
                    assertTrue(b.getMinimumHeight()>=UiKit.dp(c,48));
                    Button del=R03PlannerUi.plannerButton(c,"حذف",false,"nexa_secondary");
                    assertEquals(R03HomeUi.negative(c),del.getCurrentTextColor());
                }
            });
        } finally {base.deleteSharedPreferences(isolated);}
    }
}
