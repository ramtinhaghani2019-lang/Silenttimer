package com.example.silenttimer;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Appearance and optional biometric status; isolated test preferences, no real data or OS action. */
public class NexaAppearanceCoherenceTest {
    @Test public void allFourModesShareTheExactOrbitOrClassicPalette(){
        Context base=ApplicationProvider.getApplicationContext();String prefix="theme_coherence_"+UUID.randomUUID();
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?prefix+"dark":R03Appearance.STORE.equals(name)?prefix+"style":name,mode);}};
        try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                assertEquals(R03OrbitHomeUi.bg(c),R03HomeUi.bg(c));
                assertEquals(R03OrbitHomeUi.panelColor(c),R03HomeUi.cardColor(c));
                assertEquals(R03OrbitHomeUi.border(c),R03HomeUi.border(c));
                assertEquals(R03OrbitHomeUi.titleColor(c),R03HomeUi.text(c));
                assertEquals(R03OrbitHomeUi.noteColor(c),R03HomeUi.muted(c));
                assertEquals(R03OrbitHomeUi.actionColor(c),R03HomeUi.accent(c));
                assertEquals(orbit?0xFF5D48CA:0xFFF0C66F,R03HomeUi.primaryFill(c));
                assertEquals(orbit?0xFFFFFFFF:R03OrbitHomeUi.INK,R03HomeUi.primaryInk(c));
                assertEquals(R03HomeUi.primaryInk(c),R03PageUi.chip(c,"نمونه",true).getCurrentTextColor());
                assertEquals(R03HomeUi.primaryInk(c),R03HomeUi.button(c,"نمونه",true).getCurrentTextColor());
                assertEquals(R03OrbitHomeUi.panelColor(c),((GradientDrawable)R03PageUi.card(c)).getColor().getDefaultColor());
                assertEquals((orbit?2:0)|(dark?1:0),R03Appearance.signature(c));
            }
            assertEquals(1,ModulesActivity.gridColumns(320,1f));
            assertEquals(2,ModulesActivity.gridColumns(360,1.15f));
            assertEquals(2,ModulesActivity.gridColumns(440,1.2f));
            assertEquals(1,ModulesActivity.gridColumns(440,1.5f));
        });}finally{base.deleteSharedPreferences(prefix+"dark");base.deleteSharedPreferences(prefix+"style");}
    }
    private static int frameColor(Activity a){
        ViewGroup group=a.findViewById(android.R.id.content);
        return ((ColorDrawable)group.getChildAt(0).getBackground()).getColor();
    }
    /** waitForIdleSync can return before a stopped Activity is resumed by the system. */
    private static void waitForSameActivityResumed(Instrumentation inst,Activity target){
        long deadline=android.os.SystemClock.elapsedRealtime()+8000;
        while(android.os.SystemClock.elapsedRealtime()<deadline){
            boolean[] resumed={false};
            inst.runOnMainSync(()->resumed[0]=!target.isFinishing()&&!target.isDestroyed()
                &&androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                    .getLifecycleStageOf(target)==androidx.test.runner.lifecycle.Stage.RESUMED
                &&target.hasWindowFocus());
            if(resumed[0])return;
            android.os.SystemClock.sleep(80);
        }
        fail("The original directory Activity did not resume and regain window focus");
    }
    @Test public void actualDirectoryReusedAfterAppearanceChangeKeepsQueryAndRecolors(){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences style=c.getSharedPreferences(R03Appearance.STORE,0),mode=c.getSharedPreferences(R03HomeUi.STORE,0);
        Object oldStyle=style.getAll().get(R03Appearance.KEY),oldMode=mode.getAll().get(R03HomeUi.MODE);
        R03Appearance.choose(c,false);R03HomeUi.setDark(c,true);
        Activity directory=null,today=null;
        try{
            directory=inst.startActivitySync(new Intent(c,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity d=directory;inst.runOnMainSync(()->{
                assertEquals(0xFF081827,frameColor(d));
                EditText search=((ViewGroup)d.findViewById(android.R.id.content)).findViewWithTag("nexa_directory_search_field");
                search.setText("دارو");
            });
            today=inst.startActivitySync(new Intent(c,TodayActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));inst.waitForIdleSync();
            final Activity t=today;inst.runOnMainSync(()->{
                R03Appearance.choose(c,true);R03HomeUi.setDark(c,true);t.finish();
            });today=null;waitForSameActivityResumed(inst,d);
            inst.runOnMainSync(()->{
                assertEquals(androidx.test.runner.lifecycle.Stage.RESUMED,
                    androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(d));
                assertTrue(d.hasWindowFocus());assertTrue(R03Appearance.isOrbit(d));assertTrue(R03HomeUi.dark(d));
                assertEquals(0xFF080C1D,frameColor(d));
                EditText search=((ViewGroup)d.findViewById(android.R.id.content)).findViewWithTag("nexa_directory_search_field");
                assertEquals("دارو",search.getText().toString());
            });
        }finally{
            if(today!=null){final Activity t=today;inst.runOnMainSync(t::finish);}
            if(directory!=null){final Activity d=directory;inst.runOnMainSync(d::finish);}
            SharedPreferences.Editor se=style.edit(),me=mode.edit();
            if(oldStyle instanceof String)se.putString(R03Appearance.KEY,(String)oldStyle);else se.remove(R03Appearance.KEY);
            if(oldMode instanceof Boolean)me.putBoolean(R03HomeUi.MODE,(Boolean)oldMode);else if(oldMode instanceof String)me.putString(R03HomeUi.MODE,(String)oldMode);else me.remove(R03HomeUi.MODE);
            se.commit();me.commit();inst.waitForIdleSync();
        }
    }
    @Test public void optionalBiometricStatusDoesNotChangeLocalSecurity(){
        Context c=ApplicationProvider.getApplicationContext();boolean configured=NexaStore.pinConfigured(c),enabled=NexaStore.biometricEnabled(c);
        assertTrue(BiometricSetupStatus.message(false,false,false).contains("در گوشی آماده نیست"));
        assertTrue(BiometricSetupStatus.message(true,false,false).contains("ابتدا PIN"));
        assertTrue(BiometricSetupStatus.message(true,true,false).contains("اختیاری"));
        assertTrue(BiometricSetupStatus.message(true,true,true).contains("فعال در نکسا"));
        if(!BiometricSetupStatus.legacyHardware(c))assertEquals(BiometricSetupStatus.message(BiometricSetupStatus.available(c),configured,enabled),BiometricSetupStatus.label(c));
        assertEquals(BiometricSetupStatus.available(c)||BiometricSetupStatus.legacyHardware(c),BiometricSetupStatus.canOffer(c));
        assertEquals(configured,NexaStore.pinConfigured(c));assertEquals(enabled,NexaStore.biometricEnabled(c));
    }
}
