package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;

/** Device-local style choice; no live settings or home layout changes. */
public class R03AppearanceTest {
 @Test public void defaultsReadOnlyAndTwoIndependentChoices(){
  Context base=ApplicationProvider.getApplicationContext();String id="nexa_test_appearance_"+UUID.randomUUID();
  String style=id+"_style", brightness=id+"_brightness";
  Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03Appearance.STORE.equals(name)?style:R03HomeUi.STORE.equals(name)?brightness:name,mode);}};
  try {
   SharedPreferences sp=c.getSharedPreferences(R03Appearance.STORE,0),dp=c.getSharedPreferences(R03HomeUi.STORE,0);
   assertTrue(sp.getAll().isEmpty());assertTrue(dp.getAll().isEmpty());
   assertTrue(R03Appearance.isOrbit(c));assertTrue(sp.getAll().isEmpty());assertFalse(R03HomeUi.dark(c));
   assertTrue(sp.edit().putString(R03Appearance.KEY,"future-unknown-style").commit());
   assertTrue(R03Appearance.isOrbit(c));assertEquals("future-unknown-style",sp.getString(R03Appearance.KEY,""));
   for(boolean dark:new boolean[]{false,true}){
    R03HomeUi.setDark(c,dark);
    for(boolean orbit:new boolean[]{true,false,true}){
     R03Appearance.choose(c,orbit);
     assertEquals(orbit,R03Appearance.isOrbit(c));assertEquals(dark,R03HomeUi.dark(c));
     assertEquals(1,sp.getAll().size());assertEquals(1,dp.getAll().size());
     assertEquals(orbit?"orbit":"classic",sp.getString(R03Appearance.KEY,null));
     assertEquals(orbit?(dark?0xFF080C1D:0xFFE9EEFC):(dark?0xFF081827:0xFFF7F2E7),R03OrbitHomeUi.bg(c));
     assertEquals(orbit?(dark?0xFF8EEFFF:0xFF00677E):(dark?0xFFF0C66F:0xFF785019),R03OrbitHomeUi.actionColor(c));
    }
   }
   InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
    for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{false,true}){
     R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
     LinearLayout page=new LinearLayout(c);page.setOrientation(LinearLayout.VERTICAL);page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
     page.setBackgroundColor(R03OrbitHomeUi.bg(c));
     TextView title=R03OrbitHomeUi.heroTitle(c,"نکسا پرو",24);page.addView(title);
     page.addView(R03OrbitHomeUi.agenda(c),UiKit.matchWrap(c));
     Button button=R03OrbitHomeUi.quickAction(c);page.addView(button);
     page.addView(R03OrbitHomeUi.bottomNav(c));
     page.measure(View.MeasureSpec.makeMeasureSpec(UiKit.dp(c,320),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
     page.layout(0,0,page.getMeasuredWidth(),page.getMeasuredHeight());
     assertEquals(R03OrbitHomeUi.titleColor(c),title.getCurrentTextColor());
     assertTrue(button.getHeight()>=UiKit.dp(c,48));
     assertEquals(5,((LinearLayout)page.getChildAt(3)).getChildCount());
     android.graphics.Bitmap proof=android.graphics.Bitmap.createBitmap(page.getWidth(),page.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
     page.draw(new android.graphics.Canvas(proof));
     java.io.File file=new java.io.File(base.getCacheDir(),(orbit?"orbit":"classic")+"-home-style-synthetic-"+(dark?"dark":"light")+".png");
     try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){assertTrue(proof.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}catch(java.io.IOException e){throw new AssertionError(e);}finally{proof.recycle();}
    }
   });
  }finally{base.deleteSharedPreferences(style);base.deleteSharedPreferences(brightness);}
 }
}
