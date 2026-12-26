package com.example.silenttimer;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;

/** UI checks, no real calls, contact selection, settings/permissions or user data changes. */
public class R03OrbitInternalUiTest {
    private static void horizontalBounds(View v){
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View child=group.getChildAt(i);
                assertTrue("horizontal bounds "+child.getClass().getSimpleName(),child.getLeft()>=0&&child.getRight()<=group.getWidth());
                horizontalBounds(child);
            }
        }
        if(v instanceof TextView){
            TextView t=(TextView)v;
            if(t.getLayout()!=null)for(int i=0;i<t.getLayout().getLineCount();i++)assertEquals(0,t.getLayout().getEllipsisCount(i));
        }
    }
    private static void layout(LinearLayout root,Context c,int width){
        root.measure(View.MeasureSpec.makeMeasureSpec(UiKit.dp(c,width),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());horizontalBounds(root);
    }
    @Test public void actualOrbitInternalWidgetsNarrowBothThemes(){
        Context base=ApplicationProvider.getApplicationContext();String isolated="r03_orbit_internal_"+UUID.randomUUID();String isolatedStyle=isolated+"_style";
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03Appearance.STORE.equals(name)?isolatedStyle:R03HomeUi.STORE.equals(name)?isolated:name,mode);}};
        try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{false,true}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                for(int width:new int[]{280,320,360,440}){
                    LinearLayout page=new LinearLayout(c);page.setOrientation(LinearLayout.VERTICAL);page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);page.setPadding(UiKit.dp(c,14),UiKit.dp(c,14),UiKit.dp(c,14),UiKit.dp(c,14));page.setBackgroundColor(R03OrbitHomeUi.bg(c));
                    final int[] hit={0};
                    page.addView(R03OrbitInternalUi.header(c,"تماس‌های مجاز و اضطراری",v->hit[0]++),UiKit.matchWrap(c,0,10));
                    LinearLayout summary=R03OrbitInternalUi.summary(c,4,true,false);page.addView(summary,UiKit.matchWrap(c,0,10));
                    LinearLayout card=R03OrbitInternalUi.panel(c);card.addView(R03OrbitInternalUi.heading(c,"اعلان تماس از دست‌رفته"));Switch s=R03OrbitInternalUi.toggle(c);s.setText("نمایش اعلان تماس از دست‌رفته");s.setChecked(true);s.setOnCheckedChangeListener((b,on)->hit[0]++);card.addView(s,UiKit.matchWrap(c));page.addView(card);
                    Button action=R03OrbitInternalUi.button(c,"فعال‌سازی تماس هوشمند",true);page.addView(action,UiKit.matchWrap(c,8,8));
                    LinearLayout contact=R03OrbitInternalUi.contact(c,"نام آزمایشی بلند و چندبخشی","00000000000");contact.addView(R03OrbitInternalUi.button(c,"حذف",false));page.addView(contact,UiKit.matchWrap(c,0,8));
                    LinearLayout nav=R03OrbitInternalUi.bottomNav(c,v->hit[0]++,v->hit[0]++,v->hit[0]++,v->hit[0]++);page.addView(nav,UiKit.matchWrap(c));
                    layout(page,c,width);
                    assertEquals(5,nav.getChildCount());assertTrue(action.getHeight()>=UiKit.dp(c,48));
                    assertTrue(((ViewGroup)page.getChildAt(0)).getChildAt(0).performClick());
                    for(int i=0;i<4;i++){View tab=nav.getChildAt(i);assertTrue(tab.isClickable()&&tab.isFocusable());assertTrue(tab.performClick());}
                    s.performClick();assertEquals(6,hit[0]);
                    if(width==320){Bitmap proof=Bitmap.createBitmap(page.getWidth(),page.getHeight(),Bitmap.Config.ARGB_8888);page.draw(new Canvas(proof));
                        java.io.File file=new java.io.File(base.getCacheDir(),(orbit?"orbit":"classic")+"-internal-synthetic-"+(dark?"dark":"light")+".png");
                        try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){assertTrue(proof.compress(Bitmap.CompressFormat.PNG,100,out));}catch(java.io.IOException e){throw new AssertionError(e);}finally{proof.recycle();}}
                }
            }
        });}finally{base.deleteSharedPreferences(isolated);base.deleteSharedPreferences(isolatedStyle);}
    }
    private static boolean containsText(View v,String label){
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(containsText(g.getChildAt(i),label))return true;}
        return false;
    }
    @Test public void actualAllowedCallsEntryReadOnly(){
        Context c=ApplicationProvider.getApplicationContext();
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        AllowedCallsActivity a=(AllowedCallsActivity)inst.startActivitySync(new Intent(c,AllowedCallsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                ViewGroup content=a.findViewById(android.R.id.content);
                LinearLayout screen=(LinearLayout)content.getChildAt(0);
                assertEquals(2,screen.getChildCount());assertTrue(screen.getChildAt(0) instanceof ScrollView);
                LinearLayout nav=(LinearLayout)screen.getChildAt(1);
                assertEquals(5,nav.getChildCount());assertTrue(screen.getChildAt(0).getBottom()<=nav.getTop());
                assertTrue(containsText(screen,"تماس‌های مجاز و اضطراری"));assertTrue(containsText(screen,"نمایش اعلان تماس از دست‌رفته"));
                assertTrue(containsText(screen,"فعال‌سازی تماس هوشمند"));assertTrue(containsText(screen,"انتخاب از دفتر تلفن"));
                assertTrue(containsText(screen,"افزودن دستی"));assertFalse(containsText(screen,"Missed Call Lock Screen Guard"));
                // Do not click any real controls, request permissions or modify device settings.
            });
        }finally{inst.runOnMainSync(a::finish);}
    }
}
