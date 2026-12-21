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
        File backup=new File(base.getFilesDir(),"synthetic-256.transfer");
        String raw=new String(Files.readAllBytes(backup.toPath()),"UTF-8");
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences("pilot_copy_"+name,mode);}};
        try{
            assertTrue(NexaStore.setPin(c,"9753"));
            SecurityGate.unlock();
            PilotTransfer plan=PilotTransfer.review(c,raw,"synthetic-transfer-256",SecurityGate.token());
            assertNull(NexaStore.reminder(c,"phase_c_upgrade_reminder"));
            assertTrue(plan.apply(c));
            assertTrue(NexaStore.verifyPin(c,"9753"));
            assertEquals("یادآوری آزمایشی",NexaStore.reminder(c,"phase_c_upgrade_reminder").title);
            assertEquals(45,c.getSharedPreferences("silent_timer_prefs",0).getInt("minutes",0));
            assertEquals("annual-fixture",c.getSharedPreferences("nexa_annual_occasions",0).getString("phase_c_upgrade_marker",""));
            assertFalse(c.getSharedPreferences("nexa_store",0).contains("vault"));
            File vault=new File(base.getFilesDir(),"synthetic-vault.transfer");
            String sealed=new String(Files.readAllBytes(vault.toPath()),"UTF-8");
            VaultBackupUtil.Review check=new VaultBackupUtil.Review(c,sealed,"synthetic-vault-transfer",SecurityGate.token());
            assertEquals(1,check.incoming);assertEquals(0,check.current);
            assertTrue(check.apply(c,"synthetic-vault-transfer"));
            assertEquals("fixture-secret",VaultCrypto.decryptStrict(NexaStore.readVaultStrict(c).get(0).secretEncrypted));
            vault.delete();
            assertTrue(NexaStore.verifyPin(base,"2468"));
        }finally{SecurityGate.lock();backup.delete();}
    }
}
