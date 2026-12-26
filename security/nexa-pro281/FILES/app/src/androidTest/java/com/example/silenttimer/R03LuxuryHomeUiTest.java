package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
/** Native widgets without device data or action execution. */
public class R03LuxuryHomeUiTest {
 @Test public void premiumWidgetsBothModesAndDrawableRender(){
  Context base=ApplicationProvider.getApplicationContext();String isolated="r03_luxury_"+UUID.randomUUID();
  Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);}};
  try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
   for(boolean dark:new boolean[]{false,true}){
    R03HomeUi.setDark(c,dark);
    LinearLayout masthead=R03LuxuryHomeUi.masthead(c);
    TextView title=R03LuxuryHomeUi.heroTitle(c,"نکسا پرو",25f);masthead.addView(title);
    masthead.addView(R03LuxuryHomeUi.heroAction(c,"search","جستجو"));
    masthead.measure(android.view.View.MeasureSpec.makeMeasureSpec(UiKit.dp(c,340),android.view.View.MeasureSpec.EXACTLY),android.view.View.MeasureSpec.makeMeasureSpec(0,android.view.View.MeasureSpec.UNSPECIFIED));
    masthead.layout(0,0,masthead.getMeasuredWidth(),masthead.getMeasuredHeight());
    Bitmap rendered=Bitmap.createBitmap(masthead.getWidth(),masthead.getHeight(),Bitmap.Config.ARGB_8888);
    masthead.draw(new Canvas(rendered));assertTrue(rendered.getWidth()>0);rendered.recycle();
    assertEquals(R03LuxuryHomeUi.IVORY,title.getCurrentTextColor());
    Button quick=R03LuxuryHomeUi.quickAction(c);assertTrue(quick.getMinHeight()>=UiKit.dp(c,56));assertEquals(R03LuxuryHomeUi.HERO_DARK,quick.getCurrentTextColor());
    LinearLayout card=R03LuxuryHomeUi.balanceCard(c,"هزینه‌های امروز","bills",R03HomeUi.accent(c),true);assertEquals(2,card.getChildCount());
    LinearLayout nav=R03LuxuryHomeUi.bottomNav(c);assertEquals(5,nav.getChildCount());
    for(int i=0;i<5;i++){assertTrue(nav.getChildAt(i).isFocusable());assertTrue(nav.getChildAt(i).isClickable());}
   }
  });}finally{base.deleteSharedPreferences(isolated);}
 }
}
