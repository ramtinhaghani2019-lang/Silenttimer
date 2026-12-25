package com.example.silenttimer;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

/** Scoped native widgets; no preferences, live microphone, or financial writes. */
public class R03QuickAddUiTest {
    @Test public void tileAndFilterAreAccessible(){
        Context c=ApplicationProvider.getApplicationContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            for(boolean stacked:new boolean[]{false,true}){
                LinearLayout tile=R03QuickAddUi.tile(c,"ledger","ثبت درآمد یا هزینه","دفتر مستقل و بودجه",stacked);
                assertEquals(View.LAYOUT_DIRECTION_RTL,tile.getLayoutDirection());
                assertTrue(tile.isClickable());assertTrue(tile.isFocusable());
                assertTrue(tile.getMinimumHeight()>=UiKit.dp(c,48));
                assertTrue(tile.getContentDescription().toString().contains("هزینه"));
                assertEquals(2,tile.getChildCount());
                assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,tile.getChildAt(0).getImportantForAccessibility());
            }
            EditText field=R03QuickAddUi.field(c,"متن فرمان");
            assertEquals(R03HomeUi.text(c),field.getCurrentTextColor());
            assertEquals(R03HomeUi.muted(c),field.getCurrentHintTextColor());
            assertEquals(View.LAYOUT_DIRECTION_RTL,field.getLayoutDirection());
            assertTrue(field.getMinHeight()>=UiKit.dp(c,48));
        });
        assertTrue(QuickRouteFilter.matches("personal_finance","ثبت درآمد یا هزینه","دفتر مستقل و بودجه","مالی و دارایی","خرج"));
        assertTrue(QuickRouteFilter.matches("bills","قسط و قبض","موعد پرداخت","مالی و دارایی","اقساط"));
        assertFalse(QuickRouteFilter.matches("voice","ثبت صوتی","گفتار","روزمره","پرداخت"));
    }
}
