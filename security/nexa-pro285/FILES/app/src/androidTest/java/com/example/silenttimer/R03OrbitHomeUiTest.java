package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;

/** Native layout and budget display test, isolated synthetic data. */
public class R03OrbitHomeUiTest {
 @Test public void actualBudgetProgressBoundedAndExact(){
  assertEquals("",R03OrbitHomeUi.budgetPercent(0,10));
  assertEquals("۱۲٫۵٪ مصرف‌شده",R03OrbitHomeUi.budgetPercent(20000000,2500000));
  assertEquals(125,R03OrbitHomeUi.budgetProgress(20000000,2500000));
  assertEquals("۱۵۰٪ مصرف‌شده",R03OrbitHomeUi.budgetPercent(100,150));
  assertEquals(1000,R03OrbitHomeUi.budgetProgress(100,150));
  assertEquals(0,R03OrbitHomeUi.budgetProgress(0,1));
  assertEquals(1000,R03OrbitHomeUi.budgetProgress(Long.MAX_VALUE,Long.MAX_VALUE));
  assertEquals("۰٪ مصرف‌شده",R03OrbitHomeUi.budgetPercent(100,0));
 }
 @Test public void orbitNativeWidgetsRenderBothThemes(){
  Context base=ApplicationProvider.getApplicationContext();String isolated="r03_orbit_"+UUID.randomUUID();
  Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:name,mode);}};
  try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
   for(boolean dark:new boolean[]{false,true}){
    R03HomeUi.setDark(c,dark);
    LinearLayout root=new LinearLayout(c);root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(R03OrbitHomeUi.bg(c));root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    LinearLayout head=R03OrbitHomeUi.masthead(c);head.addView(R03OrbitHomeUi.heroTitle(c,"نکسا پرو",24));root.addView(head);
    LinearLayout agenda=R03OrbitHomeUi.agenda(c);agenda.addView(R03OrbitHomeUi.agendaText(c,"مرکز فرمان امروز",true,20));TextView metric=R03OrbitHomeUi.agendaText(c,"۲",true,27);
    LinearLayout metrics=new LinearLayout(c);metrics.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    metrics.addView(R03OrbitHomeUi.metric(c,metric,"یادآور تا ۲۴ ساعت آینده"),new LinearLayout.LayoutParams(0,-2,1));
    metrics.addView(R03OrbitHomeUi.metric(c,R03OrbitHomeUi.agendaText(c,"۱",true,27),"کارهای انجام‌نشده"),new LinearLayout.LayoutParams(0,-2,1));
    agenda.addView(metrics,UiKit.matchWrap(c,9,5));root.addView(agenda,UiKit.matchWrap(c,4,8));
    LinearLayout budget=R03OrbitHomeUi.balanceCard(c,"مانده بودجهٔ ماه","assets",R03HomeUi.positive(c),true);
    budget.addView(R03HomeUi.money(c,"۱٬۷۵۰٬۰۰۰ تومان",R03OrbitHomeUi.WHITE));
    LinearLayout expense=R03OrbitHomeUi.balanceCard(c,"هزینه‌های امروز","bills",R03HomeUi.accent(c),false);expense.addView(R03HomeUi.money(c,"۲۵۰٬۰۰۰ تومان",R03OrbitHomeUi.titleColor(c)));
    R03OrbitHomeUi.personalPair(c,root,budget,expense);
    LinearLayout mini=R03OrbitHomeUi.miniShortcut(c,"today","امروز");root.addView(mini);
    LinearLayout nav=R03OrbitHomeUi.bottomNav(c);root.addView(nav);
    root.measure(View.MeasureSpec.makeMeasureSpec(UiKit.dp(c,340),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
    root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());
    Bitmap proof=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
    root.draw(new Canvas(proof));assertTrue(proof.getHeight()>0);
    // Only this synthetic widget proof is written, never live activity or personal data.
    java.io.File png=new java.io.File(base.getCacheDir(),dark?"orbit-native-dark.png":"orbit-native-light.png");
    try(java.io.FileOutputStream out=new java.io.FileOutputStream(png)){assertTrue(proof.compress(Bitmap.CompressFormat.PNG,100,out));}
    catch(java.io.IOException e){throw new AssertionError(e);}finally{proof.recycle();}
    assertEquals(R03OrbitHomeUi.WHITE,metric.getCurrentTextColor());
    assertTrue(nav.getChildAt(2).getMinimumHeight()>=UiKit.dp(c,48));assertTrue(nav.getChildAt(2).getContentDescription().toString().contains("ثبت سریع"));
    assertTrue(mini.isFocusable());assertTrue(mini.isClickable());assertEquals(5,nav.getChildCount());
    for(int i=0;i<5;i++){assertTrue(nav.getChildAt(i).isFocusable());assertTrue(nav.getChildAt(i).isClickable());}
   }
  });}finally{base.deleteSharedPreferences(isolated);}
 }
}
