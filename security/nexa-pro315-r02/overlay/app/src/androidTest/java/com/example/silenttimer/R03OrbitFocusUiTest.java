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
    private static void padEquals(View v,int l,int t,int r,int b,String label){
        assertEquals(label+" left",l,v.getPaddingLeft());assertEquals(label+" top",t,v.getPaddingTop());
        assertEquals(label+" right",r,v.getPaddingRight());assertEquals(label+" bottom",b,v.getPaddingBottom());
    }
    private static android.graphics.Rect bounds(View v){int[] xy=new int[2];v.getLocationOnScreen(xy);return new android.graphics.Rect(xy[0],xy[1],xy[0]+v.getWidth(),xy[1]+v.getHeight());}
    private static void inside(View v,android.graphics.Rect safe,String label){
        assertTrue(label+" must be fully shown: "+geometry(v),fullyShown(v));assertTrue(label+" bounds="+bounds(v)+" safe="+safe,safe.contains(bounds(v)));
    }
    private static ScrollView scrollFor(View outer){return outer instanceof ScrollView?(ScrollView)outer:(ScrollView)((ViewGroup)outer).getChildAt(0);}
    private static Button lastButton(View v){
        if(v instanceof Button)return (Button)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=g.getChildCount()-1;n>=0;n--){Button b=lastButton(g.getChildAt(n));if(b!=null)return b;}}
        return null;
    }
    private static android.graphics.Rect viewport(ScrollView sc){android.graphics.Rect q=bounds(sc);q.left+=sc.getPaddingLeft();q.top+=sc.getPaddingTop();q.right-=sc.getPaddingRight();q.bottom-=sc.getPaddingBottom();return q;}
    private static void scrollEndAndBack(ScrollView sc,android.graphics.Rect safe,View row,View back,TextView heading){
        assertTrue("outer scroll clips safe padding",sc.getClipToPadding());
        android.graphics.Rect port=viewport(sc);assertTrue("scroll viewport="+port+" safe="+safe,safe.contains(port));
        View child=sc.getChildAt(0);int max=Math.max(0,child.getHeight()-(sc.getHeight()-sc.getPaddingTop()-sc.getPaddingBottom()));
        Button last=lastButton(child);assertNotNull("actual last route control",last);
        sc.scrollTo(0,max);assertEquals("full real scroll extent",max,sc.getScrollY());
        inside(last,port,"last actual button at scroll end");
        sc.scrollTo(0,0);assertEquals(0,sc.getScrollY());inside(row,safe,"header after return");inside(back,safe,"Back after return");inside(heading,safe,"title after return");
    }
    @android.annotation.TargetApi(35)
    private static void idempotentBaseControl(Activity a){
        // Detached synthetic view: dispatch in-memory inset objects, no system settings or real window mutation.
        View v=new View(a);v.setPadding(3,5,7,9);R03FocusWindowInsets.protect(a,v);
        android.view.WindowInsets one=new android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.statusBars(),android.graphics.Insets.of(3,10,5,0))
            .setInsets(android.view.WindowInsets.Type.displayCutout(),android.graphics.Insets.of(11,12,0,0))
            .setInsets(android.view.WindowInsets.Type.navigationBars(),android.graphics.Insets.of(0,0,9,20)).build();
        v.dispatchApplyWindowInsets(one);padEquals(v,14,17,16,29,"nonzero base incl cutout/nav");
        v.dispatchApplyWindowInsets(one);padEquals(v,14,17,16,29,"no double application");
        android.view.WindowInsets zero=new android.view.WindowInsets.Builder().build();v.dispatchApplyWindowInsets(zero);padEquals(v,3,5,7,9,"base restored when insets absent");
        v.dispatchApplyWindowInsets(one);padEquals(v,14,17,16,29,"changed/repeated inset retains immutable base");
    }
    @android.annotation.TargetApi(35)
    private static void actualSafeLayout(Activity a,ViewGroup content,View surface,View decor,TextView heading,boolean orbit,boolean dark){
        android.view.WindowInsets insets=decor.getRootWindowInsets();assertNotNull(insets);
        android.graphics.Insets status=insets.getInsets(android.view.WindowInsets.Type.statusBars());
        android.graphics.Insets cutout=insets.getInsets(android.view.WindowInsets.Type.displayCutout());
        android.graphics.Insets combined=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
        android.graphics.Rect metrics=a.getWindowManager().getCurrentWindowMetrics().getBounds();
        android.graphics.Rect visibleFrame=new android.graphics.Rect();decor.getWindowVisibleDisplayFrame(visibleFrame);
        View row=heading.getParent() instanceof View?(View)heading.getParent():null;
        java.util.List<View> backs=new java.util.ArrayList<>();findBack(row,backs);View back=backs.size()==1?backs.get(0):null;
        View outer=content.getChildAt(0);ScrollView sc=scrollFor(outer);
        String evidence="route="+a.getClass().getSimpleName()+" theme="+(orbit?"orbit":"classic")+" tone="+(dark?"dark":"light")+" stage="+NexaNativeLifecycleTestHarness.resumed(a)+" focus="+a.hasWindowFocus()
            +" status="+status+" cutout="+cutout+" combined="+combined+" metrics="+metrics.toShortString()+" visibleFrame="+visibleFrame.toShortString()
            +" decor={"+geometry(decor)+"} outer={"+geometry(outer)+"} scroll={"+geometry(sc)+"} row={"+geometry(row)+"} heading={"+geometry(heading)+"} back={"+geometry(back)+"}";
        android.util.Log.i("NexaInsetQA",evidence);System.out.println("NexaInsetQA "+evidence);
        assertTrue("actual resumed/focused native Activity: "+evidence,NexaNativeLifecycleTestHarness.resumed(a)&&a.hasWindowFocus()&&decor.isShown());
        assertTrue("positive status bar inset: "+evidence,status.top>0);assertNotNull("actual header row: "+evidence,row);assertNotNull("actual unique Back control: "+evidence,back);
        int origin=windowOriginY(decor);assertEquals("decor/window metric coordinate origin: "+evidence,metrics.top,origin);
        assertEquals("header/window coordinate origin: "+evidence,origin,windowOriginY(row));
        assertEquals("title/window coordinate origin: "+evidence,origin,windowOriginY(heading));
        assertEquals("back/window coordinate origin: "+evidence,origin,windowOriginY(back));
        android.graphics.Rect safe=new android.graphics.Rect(metrics.left+combined.left,metrics.top+combined.top,metrics.right-combined.right,metrics.bottom-combined.bottom);
        inside(row,safe,"actual header row outside all system insets");inside(heading,safe,"actual heading outside all system insets");inside(back,safe,"actual Back outside all system insets");
        // The three actual outer roots had zero base padding. Existing inner 10/18/30dp spacings remain untouched.
        padEquals(outer,combined.left,combined.top,combined.right,combined.bottom,"actual outer safe padding");
        outer.dispatchApplyWindowInsets(insets);outer.dispatchApplyWindowInsets(insets);
        padEquals(outer,combined.left,combined.top,combined.right,combined.bottom,"repeated actual inset dispatch");
        if(a instanceof SmartSilentActivity){View bottom=((ViewGroup)outer).getChildAt(1);inside(bottom,safe,"actual fixed bottom navigation");assertTrue(sc.getBottom()<=bottom.getTop());}
        scrollEndAndBack(sc,safe,row,back,heading);idempotentBaseControl(a);
    }
    @SuppressWarnings("unchecked") private static void restore(SharedPreferences prefs,java.util.Map<String,?> snapshot){
        SharedPreferences.Editor e=prefs.edit().clear();
        for(java.util.Map.Entry<String,?> item:snapshot.entrySet()){
            Object v=item.getValue();String k=item.getKey();if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof String)e.putString(k,(String)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Float)e.putFloat(k,(Float)v);else if(v instanceof java.util.Set)e.putStringSet(k,(java.util.Set<String>)v);else throw new AssertionError("unknown preference type");
        }assertTrue(e.commit());assertEquals(snapshot,prefs.getAll());
    }
    private static void checkRoute(Class<? extends Activity> cls,String... texts){
        Context c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        SharedPreferences style=c.getSharedPreferences(R03Appearance.STORE,0),tone=c.getSharedPreferences(R03HomeUi.STORE,0);
        java.util.Map<String,?> styles=new java.util.HashMap<>(style.getAll()),tones=new java.util.HashMap<>(tone.getAll());Throwable failed=null;
        try{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);assertEquals(orbit,R03Appearance.isOrbit(c));assertEquals(dark,R03HomeUi.dark(c));
                checkRouteTheme(cls,orbit,dark,texts);
            }
        }catch(RuntimeException|Error x){failed=x;throw x;}finally{NexaNativeLifecycleTestHarness.cleanup(failed,()->restore(style,styles),()->restore(tone,tones));}
    }
    private static void checkRouteTheme(Class<? extends Activity> cls,boolean orbit,boolean dark,String... texts){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        java.util.Set<Activity> existing=NexaNativeLifecycleTestHarness.snapshot(inst);Activity a=inst.startActivitySync(new Intent(c,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));Throwable failed=null;
        try{
            assertSame("measure actual started native fixture",a,NexaNativeLifecycleTestHarness.awaitFocused(inst,cls,a,existing,"Orbit inset native focus",10000));inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                assertEquals(orbit,R03Appearance.isOrbit(a));assertEquals(dark,R03HomeUi.dark(a));
                ViewGroup content=a.findViewById(android.R.id.content);for(String label:texts)assertTrue(label,containsText(content,label));
                int expected=R03OrbitHomeUi.bg(a);View outer=content.getChildAt(0);
                if(android.os.Build.VERSION.SDK_INT>=35&&a.getApplicationInfo().targetSdkVersion>=35){
                    assertEquals("Android 15 transparent status bar",android.graphics.Color.TRANSPARENT,a.getWindow().getStatusBarColor());
                    View decor=a.getWindow().getDecorView();assertTrue(decor.getBackground() instanceof android.graphics.drawable.ColorDrawable);
                    assertEquals(expected,((android.graphics.drawable.ColorDrawable)decor.getBackground()).getColor());
                    View surface=outer;if(surface instanceof ScrollView)surface=((ScrollView)surface).getChildAt(0);
                    assertTrue(surface.getBackground() instanceof android.graphics.drawable.ColorDrawable);assertEquals(expected,((android.graphics.drawable.ColorDrawable)surface.getBackground()).getColor());
                    TextView heading=exactText(content,texts[0]);assertNotNull(heading);actualSafeLayout(a,content,surface,decor,heading,orbit,dark);
                    assertEquals(!R03HomeUi.dark(a),(decor.getSystemUiVisibility()&View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)!=0);
                }else {
                    // Preserve the exact old status-bar color and verify no legacy inset padding change.
                    assertEquals(expected,a.getWindow().getStatusBarColor());padEquals(outer,0,0,0,0,"old outer unchanged");
                    View probe=new View(a);probe.setPadding(3,5,7,9);R03FocusWindowInsets.protect(a,probe);padEquals(probe,3,5,7,9,"old API nonzero base untouched");
                    android.util.Log.i("NexaInsetQA","route="+a.getClass().getSimpleName()+" theme="+(orbit?"orbit":"classic")+" tone="+(dark?"dark":"light")+" stage="+NexaNativeLifecycleTestHarness.resumed(a)+" focus="+a.hasWindowFocus()+" legacyColorAndPadding=true");
                }
                if(a instanceof SmartSilentActivity){
                    LinearLayout screen=(LinearLayout)content.getChildAt(0);assertEquals(2,screen.getChildCount());assertTrue(screen.getChildAt(0) instanceof ScrollView);
                    assertTrue(screen.getChildAt(0).getBottom()<=screen.getChildAt(1).getTop());assertEquals(5,((LinearLayout)screen.getChildAt(1)).getChildCount());
                }
            });
        }catch(RuntimeException|Error x){failed=x;throw x;}finally{NexaNativeLifecycleTestHarness.cleanup(failed,()->NexaNativeLifecycleTestHarness.finishFixtureActivities(inst,existing,cls));}
    }
    @Test public void actualSilentHubReadOnly(){checkRoute(SilentHubActivity.class,"سایلنت و تمرکز","سایلنت هوشمند","پروفایل‌های تمرکز","تماس‌های مجاز","تنظیم کد اضطراری");}
    @Test public void actualSmartSilentReadOnly(){checkRoute(SmartSilentActivity.class,"تمرکز و سکوت","مدت زمان","شروع تایمر","پایان تایمر و بازگشت صدا","انتخاب ساعت پایان");}
    @Test public void actualEmergencyReadOnly(){checkRoute(EmergencyActivity.class,"کارت اضطراری","ذخیره کارت اضطراری","تماس سریع","یادداشت عمومی");}
}
