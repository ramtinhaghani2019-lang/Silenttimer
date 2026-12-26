package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
public class R03DocumentUiTest {
    @Test public void scopedColorsAndTypedWidget(){
        Context base=ApplicationProvider.getApplicationContext();
        String isolated="r03_document_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);
            }
        };
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                assertFalse(R03DocumentUi.enabled(base));
                assertTrue(R03DocumentUi.enabled(new AssetsActivity()));
                assertTrue(R03DocumentUi.enabled(new CaseActivity()));
                assertTrue(R03DocumentUi.enabled(new MedicineActivity()));
                assertTrue(R03DocumentUi.enabled(new FileCenterActivity()));
                for(boolean dark:new boolean[]{false,true}){
                    R03HomeUi.setDark(c,dark);
                    assertEquals(R03HomeUi.positive(c),R03DocumentUi.translate(c,UiKit.GREEN));
                    assertEquals(R03HomeUi.negative(c),R03DocumentUi.translate(c,UiKit.RED));
                    assertEquals(R03HomeUi.text(c),R03DocumentUi.translate(c,UiKit.TEXT));
                    assertEquals(UiKit.GREEN,R03DocumentUi.tone(c,UiKit.GREEN));
                    android.widget.ArrayAdapter<String> a=R03LifeUi.adapter(c,android.R.layout.simple_spinner_item,new String[]{"سند","پرونده"});
                    android.widget.LinearLayout host=new android.widget.LinearLayout(c);
                    android.widget.TextView row=(android.widget.TextView)a.getView(0,null,host);
                    assertEquals(R03HomeUi.text(c),row.getCurrentTextColor());
                    assertEquals("سند",row.getText().toString());
                }
            });
        } finally {base.deleteSharedPreferences(isolated);}
    }
}
