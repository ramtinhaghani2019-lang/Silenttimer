package com.example.silenttimer;
import android.content.*;
import android.graphics.*;
import androidx.test.core.app.ApplicationProvider;
import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import static org.junit.Assert.*;

public class MediaTransferTest {
    private Context c,base;
    private String prefix,hash;
    private File root,photo;
    private byte[] png;
    private SharedPreferences prefs;
    private static final String PASS="media-fixture-test";
    private static void clean(File f){File[] children=f.listFiles();if(children!=null)for(File child:children)clean(child);f.delete();}
    @Before public void setup()throws Exception{
        base=ApplicationProvider.getApplicationContext();prefix="media_"+UUID.randomUUID()+"_";
        root=new File(base.getCacheDir(),prefix);assertTrue(root.mkdirs());
        c=new ContextWrapper(base){
            @Override public File getFilesDir(){return root;}
            @Override public SharedPreferences getSharedPreferences(String n,int mode){return base.getSharedPreferences(prefix+n,mode);}
        };
        prefs=c.getSharedPreferences("nexa_store",0);
        SecurityGate.unlock();
        Bitmap bitmap=Bitmap.createBitmap(100,90,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.BLUE);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes));png=bytes.toByteArray();
        photo=new File(AttachmentStore.moduleDir(c,"shopping"),"test.img");
        try(FileOutputStream out=new FileOutputStream(photo)){out.write(png);}
        hash=ReceiptMedia.digest(photo);row(photo.getPath(),hash);
    }
    private void row(String path,String h)throws Exception{
        JSONObject r=new JSONObject().put("id","sample").put("localPath",path).put("sha256",h).put("title","TEST");
        assertTrue(prefs.edit().putString("shopping_receipts",new JSONArray().put(r).toString()).commit());
    }
    private byte[] archive()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        assertEquals(1,ReceiptMedia.exportPhotos(c,out,PASS,SecurityGate.token()));return out.toByteArray();
    }
    private void verify()throws Exception{
        NexaStore.ShoppingReceipt r=NexaStore.shoppingReceipts(c).get(0);
        assertTrue(AttachmentStore.isOwnedPath(c,r.localPath));
        assertEquals(hash,ReceiptMedia.digest(new File(r.localPath)));assertEquals("TEST",r.title);
    }
    @After public void cleanup(){SecurityGate.lock();base.deleteSharedPreferences(prefix+"nexa_store");clean(root);}
    @Test public void authenticatedArchive()throws Exception{
        byte[] data=archive();assertTrue(photo.delete());row("/old/receipt.img",hash);
        assertEquals(1,ReceiptMedia.restore(c,new ByteArrayInputStream(data),PASS,SecurityGate.token()));verify();
        assertEquals(0,ReceiptMedia.restore(c,new ByteArrayInputStream(data),PASS,SecurityGate.token()));
    }
    @Test public void exactOriginalOnly()throws Exception{
        row("/old/receipt.img",hash);
        assertEquals(0,ReceiptMedia.original(c,new ByteArrayInputStream(new byte[]{4,7}),SecurityGate.token()));
        assertEquals(1,ReceiptMedia.original(c,new ByteArrayInputStream(png),SecurityGate.token()));verify();
    }
    @Test public void rejectDamagedAndWrongPassword()throws Exception{
        byte[] data=archive();row("/old/path.img",hash);
        for(int i=0;i<2;i++){
            try{ReceiptMedia.restore(c,new ByteArrayInputStream(data,0,data.length-i),i==0?"wrong-pass-123":PASS,SecurityGate.token());fail();}
            catch(Exception expected){}
            assertEquals("/old/path.img",NexaStore.shoppingReceipts(c).get(0).localPath);
        }
    }
    @Test public void changedImageUsesCurrentHash()throws Exception{
        row(photo.getPath(),"earlier");byte[] data=archive();row("/old/path.img","earlier");
        assertEquals(1,ReceiptMedia.restore(c,new ByteArrayInputStream(data),PASS,SecurityGate.token()));verify();
    }
    @Test public void lockedCancelsImport()throws Exception{
        long token=SecurityGate.token();SecurityGate.lock();
        try{ReceiptMedia.original(c,new ByteArrayInputStream(png),token);fail();}catch(IOException expected){}
    }
    @Test public void vaultRejectsChangedTarget()throws Exception{
        NexaStore.VaultEntry e=new NexaStore.VaultEntry();e.title="TEST";e.secretEncrypted=VaultCrypto.encryptStrict("fixture");
        e.usernameEncrypted=VaultCrypto.encryptStrict("fixture");e.noteEncrypted=VaultCrypto.encryptStrict("fixture");
        assertTrue(NexaStore.replaceVault(c,Collections.singletonList(e)));
        String raw=VaultBackupUtil.exportVault(c,PASS);
        VaultBackupUtil.Review review=new VaultBackupUtil.Review(c,raw,PASS,SecurityGate.token());
        assertTrue(NexaStore.replaceVault(c,Collections.emptyList()));
        assertFalse(review.apply(c,PASS));assertTrue(NexaStore.readVaultStrict(c).isEmpty());
        review=new VaultBackupUtil.Review(c,raw,PASS,SecurityGate.token());
        assertTrue(review.apply(c,PASS));assertFalse(review.apply(c,PASS));
        assertEquals("fixture",VaultCrypto.decryptStrict(NexaStore.readVaultStrict(c).get(0).secretEncrypted));
    }
    @Test public void healthPhotoDoesNotInstall()throws Exception{
        byte[] data=archive();assertTrue(photo.delete());row("/old/path.img",hash);
        Map<String,?> snapshot=prefs.getAll();
        assertTrue(BackupHealth.check(c,BackupHealth.PHOTOS,null,new ByteArrayInputStream(data),PASS,SecurityGate.token()).startsWith("1 "));
        assertEquals(snapshot,prefs.getAll());assertEquals(0,AttachmentStore.count(c));
    }
    @Test public void healthRejectsTruncatedArchive()throws Exception{
        byte[] data=archive();
        try{BackupHealth.check(c,BackupHealth.PHOTOS,null,new ByteArrayInputStream(data,0,data.length-1),PASS,SecurityGate.token());fail();}
        catch(Exception expected){}
        verify();
    }
    @Test public void healthGeneralDoesNotRestore()throws Exception{
        String raw=PortableBackupUtil.exportEncrypted(c,PASS);
        prefs.edit().putString("account_name","local").commit();
        Map<String,?> snapshot=prefs.getAll();
        assertFalse(BackupHealth.check(c,BackupHealth.GENERAL,raw,null,PASS,SecurityGate.token()).isEmpty());
        assertEquals(snapshot,prefs.getAll());
    }
    @Test public void healthRejectsWrongTypeAndPass()throws Exception{
        String raw=PortableBackupUtil.exportEncrypted(c,PASS);
        try{BackupHealth.check(c,BackupHealth.VAULT,raw,null,PASS,SecurityGate.token());fail();}catch(Exception expected){}
        try{BackupHealth.check(c,BackupHealth.GENERAL,raw,null,"different-test-password",SecurityGate.token());fail();}catch(Exception expected){}
    }
    @Test public void healthVaultNoDataLeak()throws Exception{
        NexaStore.VaultEntry e=new NexaStore.VaultEntry();e.title="private-value";
        e.secretEncrypted=VaultCrypto.encryptStrict("private-value");
        e.usernameEncrypted=VaultCrypto.encryptStrict("private-value");e.noteEncrypted=VaultCrypto.encryptStrict("private-value");
        assertTrue(NexaStore.replaceVault(c,Collections.singletonList(e)));
        String raw=VaultBackupUtil.exportVault(c,PASS);
        assertTrue(NexaStore.replaceVault(c,Collections.emptyList()));
        String label=BackupHealth.check(c,BackupHealth.VAULT,raw,null,PASS,SecurityGate.token());
        assertTrue(label.startsWith("1 "));assertFalse(label.contains("private-value"));
        assertTrue(NexaStore.readVaultStrict(c).isEmpty());
    }
    @Test public void healthRejectsMalformedVault()throws Exception{
        JSONObject root=new JSONObject().put("schema",1).put("vault",new JSONArray().put(new JSONObject().put("id","x")));
        String raw=VaultBackupUtil.seal(root.toString(),PASS);
        try{BackupHealth.check(c,BackupHealth.VAULT,raw,null,PASS,SecurityGate.token());fail();}catch(Exception expected){}
    }
    @Test public void healthStopsAfterLock()throws Exception{
        String raw=PortableBackupUtil.exportEncrypted(c,PASS);long token=SecurityGate.token();
        SecurityGate.lock();SecurityGate.unlock();
        try{BackupHealth.check(c,BackupHealth.GENERAL,raw,null,PASS,token);fail();}catch(IllegalStateException expected){}
    }
}
