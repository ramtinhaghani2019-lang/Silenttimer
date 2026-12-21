package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;
public class TransferFixture {
    @Test public void readPreviousExport()throws Exception{
        Context base=ApplicationProvider.getApplicationContext();
        File backup=new File(base.getFilesDir(),"synthetic-255.transfer");
        String raw=new String(Files.readAllBytes(backup.toPath()),"UTF-8");
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences("pilot_copy_"+name,mode);}};
        try{
            assertTrue(NexaStore.setPin(c,"9753"));
            SecurityGate.unlock();
            PilotTransfer plan=PilotTransfer.review(c,raw,"synthetic-transfer-255",SecurityGate.token());
            assertNull(NexaStore.reminder(c,"phase_c_upgrade_reminder"));
            assertTrue(plan.apply(c));
            assertTrue(NexaStore.verifyPin(c,"9753"));
            assertEquals("یادآوری آزمایشی",NexaStore.reminder(c,"phase_c_upgrade_reminder").title);
            assertEquals(45,c.getSharedPreferences("silent_timer_prefs",0).getInt("minutes",0));
            assertEquals("annual-fixture",c.getSharedPreferences("nexa_annual_occasions",0).getString("phase_c_upgrade_marker",""));
            assertFalse(c.getSharedPreferences("nexa_store",0).contains("vault"));
            assertTrue(NexaStore.verifyPin(base,"2468"));
        }finally{SecurityGate.lock();backup.delete();}
    }
}
