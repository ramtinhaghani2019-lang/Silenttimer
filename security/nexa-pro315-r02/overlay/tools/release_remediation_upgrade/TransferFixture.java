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
        assertEquals("com.example.silenttimer.regression",base.getPackageName());assertEquals(315,BuildConfig.VERSION_CODE);
        int prior=Integer.parseInt(new String(Files.readAllBytes(new File(base.getFilesDir(),"upgrade-prior-version.fixture").toPath()),"UTF-8"));
        assertEquals("exact requested prior build",String.valueOf(prior),androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("nexaExpectedPrior",""));
        assertTrue(prior==297||prior==298||prior==299||prior==300||prior==302||prior==304||prior==305||prior==307||prior==308||prior==309||prior==310||prior==311||prior==312||prior==314);
        // Every allowed predecessor except 297/298 includes its independent seeded archive.
        boolean hasArchive=prior!=297&&prior!=298;
        boolean hasReceiptExport=prior==312||prior==314;
        File backup=new File(base.getFilesDir(),"synthetic-272.transfer");
        String raw=new String(Files.readAllBytes(backup.toPath()),"UTF-8");
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences("pilot_copy_"+name,mode);}};
        try{
            assertTrue(NexaStore.setPin(c,"9753"));
            SecurityGate.unlock(); BackupSchedule.saved(c,0,12345L);
            assertFalse(BackupHealth.check(c,BackupHealth.GENERAL,raw,null,"synthetic-transfer-272",SecurityGate.token()).isEmpty());
            File images=new File(base.getFilesDir(),"synthetic-photo.transfer");
            try(java.io.FileInputStream input=new java.io.FileInputStream(images)){
                assertTrue(BackupHealth.check(c,BackupHealth.PHOTOS,null,input,"synthetic-images-transfer",SecurityGate.token()).startsWith("1 "));
            }
            assertTrue(NexaStore.shoppingReceipts(c).isEmpty());
            images.delete();
            HomePresets.select(c,HomePresets.Mode.WORK);
            HomeRestore home=HomeRestore.review(c,raw,"synthetic-transfer-272",SecurityGate.token());
            assertTrue(home.apply(c,HomeRestore.ORDER));
            assertEquals(HomePresets.Mode.WORK,HomePresets.active(c));
            assertFalse(HomeLayout.load(c).cards.shown("finance"));
            assertTrue(NexaStore.shoppingReceipts(c).isEmpty());
            assertTrue(HomeUndo.apply(c,SecurityGate.token()));
            assertTrue(HomeLayout.load(c).cards.shown("finance"));
            assertEquals(HomePresets.Mode.WORK,HomePresets.active(c));
            // Decrypted payload and actual destination both need exact raw equality.
            org.json.JSONObject nexa=new org.json.JSONObject(PortableBackupUtil.open(raw,"synthetic-transfer-272")).getJSONObject("nexa");
            if(hasArchive){
                String sourceArchive=new String(Files.readAllBytes(new File(base.getFilesDir(),"upgrade-archive.fixture").toPath()),"UTF-8");
                assertEquals(sourceArchive,nexa.getString(MedicineHistoryArchive.KEY));
            }else assertFalse(nexa.has(MedicineHistoryArchive.KEY));
            long archived=System.currentTimeMillis()-2L*3600000L;
            org.json.JSONObject historical=new org.json.JSONObject().put("id","upgrade-archive-seeded").put("medicineId","upgrade-archive-parent")
                .put("name","synthetic historical").put("dose","fixture-dose").put("firstDose",archived-3600000L)
                .put("scheduledAt",archived).put("takenAt",0).put("status","skipped");
            String archive=new org.json.JSONArray().put(historical).toString();
            assertTrue(c.getSharedPreferences("nexa_store",0).edit().putString(MedicineHistoryArchive.KEY,archive).commit());
            String seededReceipt=null;
            if(prior==311){
                assertFalse(nexa.has(ReceiptLotCodec.KEY));
                ReceiptLotMath.Lot lot=new ReceiptLotMath.Lot(new ReceiptLotMath.Purchase("upgrade-receipt", "2.5","1000","3","400",1700000000000L,1700000001000L));
                seededReceipt=ReceiptLotCodec.encode(java.util.Collections.singletonList(new ReceiptLotCodec.Entry("upgrade-fixture","receipt","synthetic",lot)));
                assertTrue(NexaStore.replaceReceiptLots(c,null,seededReceipt,SecurityGate.token()));
            }
            // New 312/314 prior exports contain an actual partial-sale lot and two raw ledger stores.
            String priorReceipt=null;java.util.Map<String,String> priorLedger=new java.util.LinkedHashMap<>();
            if(hasReceiptExport){
                priorReceipt=new String(Files.readAllBytes(new File(base.getFilesDir(),"upgrade-receipt-unit.fixture").toPath()),"UTF-8");
                assertEquals("exact source receipt backup",priorReceipt,nexa.getString(ReceiptLotCodec.KEY));
                assertEquals(priorReceipt,ReceiptLotCodec.validate(nexa.get(ReceiptLotCodec.KEY)));
                java.util.List<ReceiptLotCodec.Entry> lots=ReceiptLotCodec.decode(priorReceipt);assertEquals(1,lots.size());
                ReceiptLotMath.Lot lot=lots.get(0).lot;assertEquals("upgrade-buy",lot.purchase.id);assertEquals("1000",lot.purchase.principal.toString());assertEquals(1,lot.events.size());
                assertEquals("upgrade-sale",lot.events.get(0).sale.id);assertEquals("1.25",ReceiptLotMath.quantityText(lot.remaining));
                assertEquals("700",lot.events.get(0).sale.gross.toString());
                for(String key:new String[]{"ledger_parties","ledger_entries"}){
                    String stored=new String(Files.readAllBytes(new File(base.getFilesDir(),"upgrade-"+key+".fixture").toPath()),"UTF-8");
                    assertEquals("exact source backup "+key,stored,nexa.getString(key));priorLedger.put(key,stored);
                }
                assertNull(NexaStore.receiptLotsRaw(c));assertTrue(NexaStore.ledgerEntries(c).isEmpty());assertTrue(NexaStore.ledgerParties(c).isEmpty());
            }
            PilotTransfer plan=PilotTransfer.review(c,raw,"synthetic-transfer-272",SecurityGate.token());
            assertNull(NexaStore.reminder(c,"phase_c_upgrade_reminder"));
            if(hasReceiptExport){assertNull("review must not write receipt",NexaStore.receiptLotsRaw(c));assertTrue(NexaStore.ledgerEntries(c).isEmpty());assertTrue(NexaStore.ledgerParties(c).isEmpty());}
            assertTrue(plan.apply(c)); assertEquals(HomePresets.Mode.CUSTOM,HomePresets.active(c)); assertEquals(12345L,BackupSchedule.last(c,0));
            String result=c.getSharedPreferences("nexa_store",0).getString(MedicineHistoryArchive.KEY,null);
            if(hasArchive){
                org.json.JSONArray rows=new org.json.JSONArray(result);
                assertEquals(2,rows.length());
                assertEquals(new org.json.JSONArray(archive).getJSONObject(0).toString(),rows.getJSONObject(0).toString());
                assertEquals(new org.json.JSONArray(nexa.getString(MedicineHistoryArchive.KEY)).getJSONObject(0).toString(),rows.getJSONObject(1).toString());
            }else assertEquals(archive,result);
            assertEquals(1,NexaStore.medicineDoseLogs(c).size());assertEquals("upgrade-med-log",NexaStore.medicineDoseLogs(c).get(0).id);
            assertEquals("fixture-clinician",NexaStore.medicine(c,"upgrade-medicine").doctor);
            if(prior==311)assertEquals("legacy 311 export must retain new receipt ledger byte-for-byte",seededReceipt,NexaStore.receiptLotsRaw(c));
            if(hasReceiptExport){
                assertEquals("restored receipt byte-for-byte",priorReceipt,NexaStore.receiptLotsRaw(c));
                org.json.JSONObject restored=new org.json.JSONObject(NexaStore.exportJson(c)).getJSONObject("nexa");
                assertEquals("re-exported receipt byte-for-byte",priorReceipt,restored.getString(ReceiptLotCodec.KEY));
                for(java.util.Map.Entry<String,String> entry:priorLedger.entrySet()){
                    assertEquals("restored "+entry.getKey(),entry.getValue(),c.getSharedPreferences("nexa_store",0).getString(entry.getKey(),null));
                    assertEquals("re-exported "+entry.getKey(),entry.getValue(),restored.getString(entry.getKey()));
                }
                assertEquals(1,NexaStore.ledgerEntries(c).size());assertEquals(1234567L,NexaStore.ledgerEntries(c).get(0).amount);
                assertEquals(1,NexaStore.ledgerParties(c).size());assertEquals("upgrade-ledger-party",NexaStore.ledgerParties(c).get(0).id);
            }
            assertTrue(NexaStore.verifyPin(c,"9753"));
            assertEquals("یادآوری آزمایشی",NexaStore.reminder(c,"phase_c_upgrade_reminder").title);
            assertEquals(45,c.getSharedPreferences("silent_timer_prefs",0).getInt("minutes",0));
            assertEquals("annual-fixture",c.getSharedPreferences("nexa_annual_occasions",0).getString("phase_c_upgrade_marker",""));
            assertFalse(c.getSharedPreferences("nexa_store",0).contains("vault"));
            File vault=new File(base.getFilesDir(),"synthetic-vault.transfer");
            String sealed=new String(Files.readAllBytes(vault.toPath()),"UTF-8");
            assertTrue(BackupHealth.check(c,BackupHealth.VAULT,sealed,null,"synthetic-vault-transfer",SecurityGate.token()).startsWith("1 "));
            assertFalse(c.getSharedPreferences("nexa_store",0).contains("vault"));
            VaultBackupUtil.Review check=new VaultBackupUtil.Review(c,sealed,"synthetic-vault-transfer",SecurityGate.token());
            assertEquals(1,check.incoming);assertEquals(0,check.current);
            assertTrue(check.apply(c,"synthetic-vault-transfer"));
            assertEquals("fixture-secret",VaultCrypto.decryptStrict(NexaStore.readVaultStrict(c).get(0).secretEncrypted));
            vault.delete();
            assertTrue(NexaStore.verifyPin(base,"2468"));
        }finally{SecurityGate.lock();backup.delete();}
    }
}
