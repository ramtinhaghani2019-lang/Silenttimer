package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
public class R03FinanceUiTest {
    @Test public void financeSemanticsAndTheme(){
        Context base=ApplicationProvider.getApplicationContext();
        String isolated="r03_finance_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);
            }
        };
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                assertFalse(R03FinanceUi.enabled(base));
                for(boolean dark:new boolean[]{false,true}){
                    R03HomeUi.setDark(c,dark);
                    assertEquals(R03HomeUi.negative(c),R03FinanceUi.kind(c,"DEBT"));
                    assertEquals(R03HomeUi.positive(c),R03FinanceUi.kind(c,"PAYMENT"));
                    assertEquals(R03HomeUi.accent(c),R03FinanceUi.kind(c,"RECEIPT"));
                    assertEquals(R03HomeUi.text(c),R03FinanceUi.tone(c,UiKit.TEXT));
                    assertNotEquals(R03FinanceUi.kind(c,"DEBT"),R03FinanceUi.kind(c,"CREDIT"));
                    android.widget.ArrayAdapter<String> a=R03PlannerUi.plannerAdapter(c,
                            android.R.layout.simple_spinner_item,java.util.Arrays.asList("آزمون","دسته"));
                    android.widget.LinearLayout host=new android.widget.LinearLayout(c);
                    android.widget.TextView row=(android.widget.TextView)a.getView(0,null,host);
                    assertEquals(R03HomeUi.text(c),row.getCurrentTextColor());
                    assertEquals("آزمون",row.getText().toString());
                }
            });
        } finally {base.deleteSharedPreferences(isolated);}
    }
}
