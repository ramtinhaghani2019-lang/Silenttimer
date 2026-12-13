package com.example.silenttimer;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class NexaVisualAuditTest {
    @Test public void capturesTheUpdatedListsAndEntryForms() throws Exception{
        Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
        Context context=instrumentation.getTargetContext();
        NexaStore.saveAccount(context,"آزمایش نکسا","","");
        AppPrefs.setSetupCompleted(context,true);
        NexaStore.setMarketRefreshMode(context,0);
        NexaStore.Vehicle vehicle=new NexaStore.Vehicle();
        vehicle.name="خودروی آزمایشی";
        vehicle.currentKm=45000;
        NexaStore.addVehicle(context,vehicle);
        String profile=InstrumentationRegistry.getArguments().getString("nexaVisualProfile","normal");
        File folder=new File(context.getFilesDir(),"visual-audit/"+profile);
        assertTrue(folder.mkdirs()||folder.isDirectory());

        Class<?>[] pages={DocsActivity.class,HomeCareActivity.class,GarageActivity.class,CaseActivity.class,
            FileCenterActivity.class,SearchActivity.class,SettingsActivity.class,
            HistoryActivity.class,AnnualOccasionsActivity.class,VehicleActivity.class};
        for(Class<?> page:pages){
            Intent intent=new Intent(context,page);
            if(page==VehicleActivity.class)intent.putExtra("id",vehicle.id);
            try(ActivityScenario<Activity> scenario=ActivityScenario.launch(intent)){
                scenario.onActivity(activity->assertTrue(page.getSimpleName(),
                        activity.findViewById(android.R.id.content).isShown()));
                capture(instrumentation,folder,page.getSimpleName());
            }
        }
        captureForm(instrumentation,context,folder,DocsActivity.class,"مدرک جدید","DocumentForm");
        captureForm(instrumentation,context,folder,HomeCareActivity.class,"سرویس جدید منزل","HomeServiceForm");
        captureForm(instrumentation,context,folder,CaseActivity.class,"پرونده جدید","CaseForm");
        assertEquals(13,folder.list().length);
    }

    private void captureForm(Instrumentation instrumentation,Context context,File folder,
            Class<?> activity,String title,String filename) throws Exception{
        Intent intent=new Intent(context,activity).putExtra("quick_add",true);
        try(ActivityScenario<Activity> scenario=ActivityScenario.launch(intent)){
            long deadline=SystemClock.uptimeMillis()+6000L;
            boolean visible=false;
            while(!visible&&SystemClock.uptimeMillis()<deadline){
                AccessibilityNodeInfo root=instrumentation.getUiAutomation().getRootInActiveWindow();
                if(root!=null)visible=root.findAccessibilityNodeInfosByText(title).stream()
                        .anyMatch(AccessibilityNodeInfo::isVisibleToUser);
                if(!visible)SystemClock.sleep(80L);
            }
            assertTrue("Editor heading should be visible for "+activity.getSimpleName(),visible);
            capture(instrumentation,folder,filename);
        }
    }

    private void capture(Instrumentation instrumentation,File folder,String name) throws Exception{
        instrumentation.waitForIdleSync();
        SystemClock.sleep(220L);
        Bitmap bitmap=instrumentation.getUiAutomation().takeScreenshot();
        assertNotNull(name,bitmap);
        try(FileOutputStream file=new FileOutputStream(new File(folder,name+".png"))){
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,file));
        }finally{bitmap.recycle();}
    }
}
