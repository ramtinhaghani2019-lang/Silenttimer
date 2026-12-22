package com.example.silenttimer;
import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public class PersianUiTest {
    private static void checkStart(TextView v){
        v.measure(View.MeasureSpec.makeMeasureSpec(640,View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        v.layout(0,0,640,v.getMeasuredHeight());
        assertEquals(View.LAYOUT_DIRECTION_RTL,v.getLayoutDirection());
        assertEquals(Gravity.START,v.getGravity()&Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK);
        assertTrue(v.getMeasuredHeight()>0);
    }
    @Test public void persianFields(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            String title="نکسا ۲۷۰ — Android";
            for(TextView v:new TextView[]{UiKit.title(c,title),UiKit.sectionTitle(c,title),
                UiKit.muted(c,title),HomeUi.secondary(c,title),HomeUi.heading(c,title)}){
                checkStart(v);
                assertEquals(title,v.getText().toString());
            }
            EditText field=UiKit.styleField(c,new EditText(c),"عنوان");
            field.setText(title);
            checkStart(field);
            assertEquals(View.TEXT_DIRECTION_FIRST_STRONG_RTL,field.getTextDirection());
            assertEquals(title,field.getText().toString());
        });
    }
    @Test public void persianPhone(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            String n="+98 000 123 4567";
            LinearLayout info=(LinearLayout)NexaSafetyUi.contactCard(c,"آزمون",n).getChildAt(0);
            TextView phone=(TextView)info.getChildAt(1);
            checkStart(phone);
            assertEquals(View.TEXT_DIRECTION_LTR,phone.getTextDirection());
            assertEquals(View.TEXT_ALIGNMENT_VIEW_START,phone.getTextAlignment());
            assertEquals(n,phone.getText().toString());
        });
    }
}
