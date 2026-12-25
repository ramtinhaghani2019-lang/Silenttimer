package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
public class R03LifeUiTest {
    @Test public void typedLifeWidgetsInBothModes(){
        Context base=ApplicationProvider.getApplicationContext();
        String isolated="r03_life_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);
            }
        };
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                assertFalse(R03LifeUi.enabled(base));
                for(boolean dark:new boolean[]{false,true}){
                    R03HomeUi.setDark(c,dark);
                    android.widget.ArrayAdapter<String> a=R03LifeUi.adapter(c,android.R.layout.simple_spinner_item,new String[]{"خرید","کار"});
                    android.widget.LinearLayout host=new android.widget.LinearLayout(c);
                    android.widget.TextView row=(android.widget.TextView)a.getView(0,null,host);
                    assertEquals(R03HomeUi.text(c),row.getCurrentTextColor());
                    assertEquals("خرید",row.getText().toString());
                    android.widget.TextView drop=(android.widget.TextView)a.getDropDownView(1,null,host);
                    assertEquals(R03HomeUi.text(c),drop.getCurrentTextColor());
                    android.widget.Button b=R03HomeUi.button(c,"کارهای روزانه",false);
                    R03LifeUi.tab(c,b,true);
                    assertTrue(b.isSelected());
                    assertEquals(0xFFFFFFFF,b.getCurrentTextColor());
                    R03LifeUi.tab(c,b,false);
                    assertFalse(b.isSelected());
                    assertEquals(R03HomeUi.text(c),b.getCurrentTextColor());
                }
            });
        } finally {base.deleteSharedPreferences(isolated);}
    }
}
