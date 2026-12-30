package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Actual native widgets and read-only routes. No service starts, calls, permissions or data writes. */
public class R03OrbitFocusUiTest {
    private static void horizontalBounds(View v){
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                View child=g.getChildAt(i);
                assertTrue("horizontal "+child.getClass().getSimpleName(),child.getLeft()>=0&&child.getRight()<=g.getWidth());
                horizontalBounds(child);
            }
        }
        if(v instanceof TextView){
            TextView t=(TextView)v;if(t.getLayout()!=null)
                for(int i=0;i<t.getLayout().getLineCount();i++)assertEquals(0,t.getLayout().getEllipsisCount(i));
        }
    }

    private static boolean containsText(View v,String label){
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(containsText(g.getChildAt(i),label))return true;}
        return false;
    }

    @Test public void actualTwoStyleFocusWidgetsFitFourWidths(){
        Context base=ApplicationProvider.getApplicationContext();
        String id="r03_focus284_"+UUID.randomUUID();
        String style=id+"_style";
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03Appearance.STORE.equals(name)?style:R03HomeUi.STORE.equals(name)?id:name,mode);}
        };
        try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                for(int width:new int[]{280,320,360,440}){
                    LinearLayout page=new LinearLayout(c);page.setOrientation(LinearLayout.VERTICAL);page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                    page.setPadding(UiKit.dp(c,14),UiKit.dp(c,14),UiKit.dp(c,14),UiKit.dp(c,14));
                    page.setBackgroundColor(R03OrbitHomeUi.bg(c));final int[] hit={0};
                    page.addView(R03OrbitInternalUi.header(c,"سایلنت و تمرکز",v->hit[0]++),UiKit.matchWrap(c));
                    page.addView(R03OrbitFocusUi.metrics(c,"در یک نگاه",new String[]{"پروفایل‌ها","زمان‌بندی فعال","کل زمان‌بندی‌ها"},new String[]{"۴","۲","۵"}),UiKit.matchWrap(c,4,4));
                    LinearLayout route=R03OrbitFocusUi.route(c,"سایلنت هوشمند","تایمر، بی‌صدا یا لرزش و خروج در ساعت مشخص");route.setOnClickListener(v->hit[0]++);page.addView(route,UiKit.matchWrap(c,4,4));
                    LinearLayout row=new LinearLayout(c);TextView chip=R03OrbitFocusUi.chip(c,"بی‌صدا",true),other=R03OrbitFocusUi.chip(c,"لرزش",false);
                    row.addView(chip,new LinearLayout.LayoutParams(0,-2,1));row.addView(other,new LinearLayout.LayoutParams(0,-2,1));page.addView(row,UiKit.matchWrap(c,4,4));
                    page.addView(R03OrbitFocusUi.metrics(c,"وضعیت کارت",new String[]{"کارت اضطراری","مخاطب اول","مخاطب دوم"},new String[]{"غیرفعال","ثبت‌شده","خالی"}),UiKit.matchWrap(c,4,4));
                    EditText field=R03OrbitFocusUi.field(c,new EditText(c),"نام نمایشی");page.addView(field,UiKit.matchWrap(c,4,4));
                    Button disabled=R03OrbitFocusUi.secondary(c,"تماس با مخاطب");disabled.setEnabled(false);page.addView(disabled,UiKit.matchWrap(c,4,4));
                    page.measure(View.MeasureSpec.makeMeasureSpec(UiKit.dp(c,width),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    page.layout(0,0,page.getMeasuredWidth(),page.getMeasuredHeight());horizontalBounds(page);
                    assertTrue(chip.isSelected());assertFalse(other.isSelected());assertFalse(disabled.isEnabled());
                    assertTrue(chip.getMeasuredHeight()>=UiKit.dp(c,48));assertTrue(field.getMeasuredHeight()>=UiKit.dp(c,48));
                    assertTrue(route.performClick());assertEquals(1,hit[0]);assertTrue(containsText(page,"کل زمان‌بندی‌ها"));
                    if(width==320){
                        android.graphics.Bitmap proof=android.graphics.Bitmap.createBitmap(page.getWidth(),page.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
                        page.draw(new android.graphics.Canvas(proof));
                        java.io.File file=new java.io.File(base.getCacheDir(),(orbit?"orbit":"classic")+"-focus-synthetic-"+(dark?"dark":"light")+".png");
                        try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){assertTrue(proof.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}catch(java.io.IOException e){throw new AssertionError(e);}finally{proof.recycle();}
                    }
                }
            }
        });}finally{base.deleteSharedPreferences(id);base.deleteSharedPreferences(style);}
    }

    private static TextView exactText(View v,String label){
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return (TextView)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView found=exactText(g.getChildAt(i),label);if(found!=null)return found;}}
        return null;
    }
    private static void checkRoute(Class<? extends Activity> cls,String... texts){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Activity a=inst.startActivitySync(new Intent(c,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                ViewGroup content=a.findViewById(android.R.id.content);
                for(String label:texts)assertTrue(label,containsText(content,label));
                int expected=R03OrbitHomeUi.bg(a);
                if(android.os.Build.VERSION.SDK_INT>=35&&a.getApplicationInfo().targetSdkVersion>=35){
                    assertEquals("Android 15 transparent status bar",android.graphics.Color.TRANSPARENT,a.getWindow().getStatusBarColor());
                    View decor=a.getWindow().getDecorView();
                    assertTrue(decor.getBackground() instanceof android.graphics.drawable.ColorDrawable);
                    assertEquals(expected,((android.graphics.drawable.ColorDrawable)decor.getBackground()).getColor());
                    View surface=content.getChildAt(0);
                    if(surface instanceof ScrollView)surface=((ScrollView)surface).getChildAt(0);
                    assertTrue(surface.getBackground() instanceof android.graphics.drawable.ColorDrawable);
                    assertEquals(expected,((android.graphics.drawable.ColorDrawable)surface.getBackground()).getColor());
                    android.view.WindowInsets insets=decor.getRootWindowInsets();assertNotNull(insets);
                    int top=insets.getInsets(android.view.WindowInsets.Type.statusBars()).top;
                    assertTrue(top>0);
                    TextView heading=exactText(content,texts[0]);assertNotNull(heading);
                    int[] loc=new int[2];heading.getLocationOnScreen(loc);
                    assertTrue("actual header must remain outside status-bar inset",heading.isShown()&&loc[1]>=top);
                    assertEquals(!R03HomeUi.dark(a),(decor.getSystemUiVisibility()&View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)!=0);
                }else assertEquals(expected,a.getWindow().getStatusBarColor());
                if(a instanceof SmartSilentActivity){
                    LinearLayout screen=(LinearLayout)content.getChildAt(0);
                    assertEquals(2,screen.getChildCount());
                    assertTrue(screen.getChildAt(0) instanceof ScrollView);
                    assertTrue(screen.getChildAt(0).getBottom()<=screen.getChildAt(1).getTop());
                    assertEquals(5,((LinearLayout)screen.getChildAt(1)).getChildCount());
                }
            });
        }finally{inst.runOnMainSync(a::finish);}
    }
    @Test public void actualSilentHubReadOnly(){checkRoute(SilentHubActivity.class,"سایلنت و تمرکز","سایلنت هوشمند","پروفایل‌های تمرکز","تماس‌های مجاز","تنظیم کد اضطراری");}
    @Test public void actualSmartSilentReadOnly(){checkRoute(SmartSilentActivity.class,"تمرکز و سکوت","مدت زمان","شروع تایمر","پایان تایمر و بازگشت صدا","انتخاب ساعت پایان");}
    @Test public void actualEmergencyReadOnly(){checkRoute(EmergencyActivity.class,"کارت اضطراری","ذخیره کارت اضطراری","تماس سریع","یادداشت عمومی");}
}
