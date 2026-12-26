package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Visible preset grid and read-only permission action labels; synthetic stores only. */
public class NexaHomePresentationTest {
    @Test public void allSixPresetsVisibleAndSelectableAcrossWidths(){
        Context base=ApplicationProvider.getApplicationContext();String isolated="preset_grid_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(HomeLayout.STORE.equals(name)?isolated:name,mode);}};
        try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            HomeLayout saved=new HomeLayout("day,-finance,links,timer,attention","-today,docs,lists");saved.save(c);
            for(int width:new int[]{240,280,320,360,440})for(float fs:new float[]{1f,1.15f,1.3f,1.6f}){
                HomeLayout[] shown={null};
                // Simulate width/font-dependent rows independently of the emulator screen.
                HomePresets.Picker p=new HomePresets.Picker(c,h->shown[0]=h,width,fs);
                int cols=HomePresets.columns(width,fs);
                assertEquals(1+(6+cols-1)/cols,p.strip.getChildCount());
                int px=UiKit.dp(c,width);
                p.strip.measure(View.MeasureSpec.makeMeasureSpec(px,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                p.strip.layout(0,0,p.strip.getMeasuredWidth(),p.strip.getMeasuredHeight());
                for(HomePresets.Mode m:HomePresets.Mode.values()){
                    Button b=p.choices[m.ordinal()];assertTrue(b.getParent() instanceof LinearLayout);
                    ViewGroup row=(ViewGroup)b.getParent();
                    assertTrue(b.getLeft()>=0&&b.getRight()<=row.getWidth());assertTrue(b.getHeight()>=UiKit.dp(c,48));
                    assertTrue(b.isFocusable()&&b.isClickable());assertTrue(b.performClick());
                    assertEquals(m,HomePresets.active(c));assertTrue(b.isSelected());
                    assertEquals(m.resolve(c).cards.encode(),shown[0].cards.encode());
                    assertEquals(saved.cards.encode(),HomeLayout.load(c).cards.encode());assertEquals(saved.links.encode(),HomeLayout.load(c).links.encode());
                }
            }
        });}finally{base.deleteSharedPreferences(isolated);}
    }
    private static boolean text(View v,String value){
        if(v instanceof TextView&&value.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(text(g.getChildAt(i),value))return true;}
        return false;
    }
    @Test public void actualCallsActionReflectsExistingOsStatusWithoutPermissionAction(){
        Context c=ApplicationProvider.getApplicationContext();assertEquals("com.example.silenttimer.regression",c.getPackageName());
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        assertEquals("بررسی مجوز نمایش تمام‌صفحه",AllowedCallsActivity.fullScreenActionLabel(true,true));
        assertEquals("اجازه نمایش تمام‌صفحه",AllowedCallsActivity.fullScreenActionLabel(false,true));
        assertEquals("نمایش وضعیت مجوز",AllowedCallsActivity.fullScreenActionLabel(true,false));
        assertEquals("بررسی دسترسی تماس هوشمند",AllowedCallsActivity.roleActionLabel(true,true));
        assertEquals("فعال‌سازی تماس هوشمند",AllowedCallsActivity.roleActionLabel(false,true));
        assertEquals("نمایش وضعیت تماس هوشمند",AllowedCallsActivity.roleActionLabel(false,false));
        boolean fs=Build.VERSION.SDK_INT<34||c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
        RoleManager rm=c.getSystemService(RoleManager.class);
        boolean supported=Build.VERSION.SDK_INT>=29&&rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING);
        boolean held=supported&&rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
        Activity a=inst.startActivitySync(new Intent(c,AllowedCallsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{inst.waitForIdleSync();inst.runOnMainSync(()->{
            View root=a.findViewById(android.R.id.content);
            assertTrue(text(root,AllowedCallsActivity.fullScreenActionLabel(fs,Build.VERSION.SDK_INT>=34)));
            assertTrue(text(root,AllowedCallsActivity.roleActionLabel(held,supported)));
        });}finally{inst.runOnMainSync(a::finish);inst.waitForIdleSync();}
        assertEquals(fs,Build.VERSION.SDK_INT<34||c.getSystemService(NotificationManager.class).canUseFullScreenIntent());
        assertEquals(held,supported&&rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING));
    }
}
