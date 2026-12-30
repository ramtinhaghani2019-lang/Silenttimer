package com.example.silenttimer;

import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;

/** Empty native inputs and isolated synthetic appearance state; no screenshots, PINs, or credential attempts. */
public class R03OrbitLoginUiTest {
    private static void horizontal(View v){
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){View child=g.getChildAt(i);
                assertTrue("horizontal bounds "+child.getClass().getSimpleName(),child.getLeft()>=0&&child.getRight()<=g.getWidth());
                horizontal(child);
            }
        }
        if(v instanceof TextView){TextView t=(TextView)v;if(t.getLayout()!=null)
            for(int j=0;j<t.getLayout().getLineCount();j++)assertEquals(0,t.getLayout().getEllipsisCount(j));}
    }
    @Test public void nativeEmptyLoginFitsReducedViewportBothModes(){
        Context base=ApplicationProvider.getApplicationContext();String isolated="r03_login_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return super.getSharedPreferences((R03Appearance.STORE.equals(name)||R03HomeUi.STORE.equals(name))?isolated+name:name,mode);
            }
        };
        try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{false,true}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                for(int width:new int[]{280,320,360,440}){
                    ScrollView scroll=R03OrbitLoginUi.scroll(c);LinearLayout root=R03OrbitLoginUi.root(c,true);scroll.addView(root);
                    LinearLayout form=root;
                    if(orbit){root.addView(R03OrbitLoginUi.hero(c,"ورود به نکسا","فضای شخصی و امن شما"),UiKit.matchWrap(c,0,14));form=R03OrbitLoginUi.panel(c);root.addView(form,UiKit.matchWrap(c));form.addView(R03OrbitLoginUi.heading(c,"احراز هویت"));}
                    else root.addView(UiKit.title(c,"NEXA"),UiKit.matchWrap(c));
                    EditText pin=R03OrbitLoginUi.field(c,new EditText(c),"رمز ورود (PIN)");
                    pin.setSaveEnabled(false);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
                    form.addView(pin,UiKit.matchWrap(c,0,12));
                    assertFalse(pin.isSaveEnabled());assertTrue(pin.getTransformationMethod() instanceof PasswordTransformationMethod);
                    assertEquals(0,pin.length());
                    Button ok=R03OrbitLoginUi.button(c,"ورود امن",true);form.addView(ok,UiKit.matchWrap(c,0,10));
                    Button last=null;
                    for(String title:new String[]{"تأیید با اثر انگشت","رمز را فراموش کرده‌ام","ورود با کد بازیابی","استفاده از قفل خود گوشی"}){
                        last=R03OrbitLoginUi.button(c,title,false);form.addView(last,UiKit.matchWrap(c,0,8));
                    }
                    int px=UiKit.dp(c,width),reduced=UiKit.dp(c,220);
                    scroll.measure(View.MeasureSpec.makeMeasureSpec(px,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(reduced,View.MeasureSpec.EXACTLY));
                    scroll.layout(0,0,scroll.getMeasuredWidth(),scroll.getMeasuredHeight());horizontal(root);
                    assertTrue(root.getHeight()>scroll.getHeight());assertTrue(ok.getHeight()>=UiKit.dp(c,48));
                    assertNotNull(last);assertTrue(last.getHeight()>=UiKit.dp(c,48));
                    scroll.fullScroll(View.FOCUS_DOWN);
                    if(orbit){assertEquals(R03OrbitHomeUi.INK,ok.getCurrentTextColor());assertEquals(R03OrbitHomeUi.titleColor(c),pin.getCurrentTextColor());}
                }
            }
        });}finally{base.deleteSharedPreferences(isolated+R03Appearance.STORE);base.deleteSharedPreferences(isolated+R03HomeUi.STORE);}
    }
    private static EditText findField(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText found=findField(g.getChildAt(i));if(found!=null)return found;}}
        return null;
    }
    @Test public void actualUnlockEntryReadOnlyAndSecure(){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        assertFalse("test emulator must not invoke biometric",NexaStore.biometricEnabled(c));
        assertFalse("no competing authentication",SecurityGate.isAuthenticationInProgress());
        UnlockActivity a=(UnlockActivity)inst.startActivitySync(new Intent(c,UnlockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{inst.waitForIdleSync();inst.runOnMainSync(()->{
            assertTrue(SecurityGate.isAuthenticationInProgress());
            assertEquals(!BuildConfig.NEXA_QA_CAPTURE,(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,a.getWindow().getAttributes().softInputMode&WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST);
            ViewGroup content=a.findViewById(android.R.id.content);assertTrue(content.getChildAt(0) instanceof ScrollView);
            EditText field=findField(content);assertNotNull(field);assertFalse(field.isSaveEnabled());assertEquals(0,field.length());assertTrue(field.getTransformationMethod() instanceof PasswordTransformationMethod);
            // Do not enter a credential, invoke recovery, request a device lock or alter any settings.
        });}finally{inst.runOnMainSync(a::finish);inst.waitForIdleSync();}
    }
}
