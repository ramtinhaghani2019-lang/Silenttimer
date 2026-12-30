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
    private static void findBack(View v,java.util.List<View> out){
        if(v==null)return;
        if(v instanceof Button&&"بازگشت".contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))out.add(v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)findBack(g.getChildAt(n),out);}
    }
    private static String geometry(View v){
        if(v==null)return "absent";
        int[] screen=new int[2],window=new int[2];v.getLocationOnScreen(screen);v.getLocationInWindow(window);
        android.graphics.Rect visible=new android.graphics.Rect();boolean localVisible=v.getLocalVisibleRect(visible);
        return v.getClass().getSimpleName()+" screen="+java.util.Arrays.toString(screen)+" window="+java.util.Arrays.toString(window)
            +" size="+v.getWidth()+"x"+v.getHeight()+" attached="+v.isAttachedToWindow()+" laidOut="+v.isLaidOut()
            +" shown="+v.isShown()+" visibility="+v.getVisibility()+" localVisible="+localVisible+" localRect="+visible.toShortString()
            +" pad="+v.getPaddingLeft()+","+v.getPaddingTop()+","+v.getPaddingRight()+","+v.getPaddingBottom();
    }
    private static int windowOriginY(View v){int[] s=new int[2],w=new int[2];v.getLocationOnScreen(s);v.getLocationInWindow(w);return s[1]-w[1];}
    private static int screenY(View v){int[] s=new int[2];v.getLocationOnScreen(s);return s[1];}
    private static boolean fullyShown(View v){
        if(v==null||!v.isAttachedToWindow()||!v.isLaidOut()||!v.isShown()||v.getWidth()<=0||v.getHeight()<=0)return false;
        android.graphics.Rect q=new android.graphics.Rect();return v.getLocalVisibleRect(q)&&q.left==0&&q.top==0&&q.right>=v.getWidth()&&q.bottom>=v.getHeight();
    }
    // Only called on target35 Android15+. Coordinate origin is verified separately before
    // testing the header, so an unusual window origin cannot masquerade as an overlap.
    @android.annotation.TargetApi(35)
    private static void actualTopSafe(Activity a,ViewGroup content,View surface,View decor,TextView heading){
        android.view.WindowInsets insets=decor.getRootWindowInsets();assertNotNull(insets);
        android.graphics.Insets status=insets.getInsets(android.view.WindowInsets.Type.statusBars());
        android.graphics.Insets cutout=insets.getInsets(android.view.WindowInsets.Type.displayCutout());
        android.graphics.Insets combined=insets.getInsets(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.displayCutout());
        android.graphics.Rect metrics=a.getWindowManager().getCurrentWindowMetrics().getBounds();
        android.graphics.Rect visibleFrame=new android.graphics.Rect();decor.getWindowVisibleDisplayFrame(visibleFrame);
        View row=heading.getParent() instanceof View?(View)heading.getParent():null;
        java.util.List<View> backs=new java.util.ArrayList<>();findBack(row,backs);View back=backs.size()==1?backs.get(0):null;
        String evidence="route="+a.getClass().getSimpleName()+" stage="+NexaNativeLifecycleTestHarness.resumed(a)+" focus="+a.hasWindowFocus()
            +" status="+status+" cutout="+cutout+" combined="+combined+" metrics="+metrics.toShortString()+" visibleFrame="+visibleFrame.toShortString()
            +" decor={"+geometry(decor)+"} content={"+geometry(content)+"} surface={"+geometry(surface)+"} row={"+geometry(row)+"} heading={"+geometry(heading)+"} back={"+geometry(back)+"}";
        android.util.Log.i("NexaInsetQA",evidence);System.out.println("NexaInsetQA "+evidence);
        assertTrue("actual resumed/focused native Activity: "+evidence,NexaNativeLifecycleTestHarness.resumed(a)&&a.hasWindowFocus()&&decor.isShown());
        assertTrue("positive status bar inset: "+evidence,status.top>0);
        assertNotNull("actual header row: "+evidence,row);assertNotNull("actual unique Back control: "+evidence,back);
        // No visible-or-geometry OR fallback. A stale/hidden view cannot prove inset safety.
        assertTrue("actual full visible row/title/back: "+evidence,fullyShown(row)&&fullyShown(heading)&&fullyShown(back));
        int origin=windowOriginY(decor);
        assertEquals("decor/window metric coordinate origin: "+evidence,metrics.top,origin);
        assertEquals("header/window coordinate origin: "+evidence,origin,windowOriginY(row));
        assertEquals("title/window coordinate origin: "+evidence,origin,windowOriginY(heading));
        assertEquals("back/window coordinate origin: "+evidence,origin,windowOriginY(back));
        int boundary=origin+combined.top;
        assertTrue("actual header must remain outside status-bar/cutout inset: "+evidence+" boundary="+boundary,
            screenY(row)>=boundary&&screenY(heading)>=boundary&&screenY(back)>=boundary);
    }
    private static void checkRoute(Class<? extends Activity> cls,String... texts){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        java.util.Set<Activity> existing=NexaNativeLifecycleTestHarness.snapshot(inst);
        Activity a=inst.startActivitySync(new Intent(c,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            if(android.os.Build.VERSION.SDK_INT>=35&&a.getApplicationInfo().targetSdkVersion>=35){
                assertSame("measure the actual started fixture, not a replacement",a,NexaNativeLifecycleTestHarness.awaitFocused(inst,cls,a,existing,"Orbit inset native focus",10000));
            }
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
                    TextView heading=exactText(content,texts[0]);assertNotNull(heading);
                    actualTopSafe(a,content,surface,decor,heading);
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
