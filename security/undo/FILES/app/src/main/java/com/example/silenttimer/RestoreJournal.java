package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.system.Os;
import android.system.OsConstants;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Durable encrypted undo log for the portable preference stores.
 * Only portable keys are snapshotted; device credentials and live timers are never logged or written.
 * PREPARED is durable before the first edit; COMMITTED is durable only after all edits commit.
 * Startup recovery is idempotent. A failed recovery leaves the log intact and blocks normal startup.
 * Single app process; not a replacement for a database transaction among concurrent writers.
 */
final class RestoreJournal {
    private static final String ALIAS="nexa_restore_journal_aes_v1";
    private static final String NAME="nexa_restore_undo_v1.bin";
    private static final byte[] AAD="NEXA_RESTORE_JOURNAL_V1".getBytes(StandardCharsets.UTF_8);
    private static final int LIMIT=64*1024*1024, MAX_ENTRIES=200000;
    private static final int PREPARED=1, COMMITTED=2, HOME=3;
    private static final String[] STORES={"nexa_store","silent_timer_prefs","nexa_annual_occasions",HomeLayout.STORE,HomeSchedule.STORE};
    private RestoreJournal(){}
    static File file(Context c){return new File(c.getNoBackupFilesDir(),NAME);}
    private static File temp(Context c){return new File(c.getNoBackupFilesDir(),NAME+".tmp");}
    private static synchronized SecretKey key(boolean create)throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias(ALIAS)){
            java.security.Key k=store.getKey(ALIAS,null);
            if(!(k instanceof SecretKey))throw new IOException("Journal key unavailable");
            return (SecretKey)k;
        }
        if(!create)throw new IOException("Journal key unavailable");
        KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build());
        return generator.generateKey();
    }
    static String sealHome(String text)throws Exception{
        return VaultCrypto.encryptWithKey("home-undo-v1:"+text,key(true));
    }
    static String openHome(String packed)throws Exception{
        String raw=VaultCrypto.decryptWithKey(packed,key(false));
        String prefix="home-undo-v1:";
        if(!raw.startsWith(prefix))throw new IOException("Unexpected home checkpoint");
        return raw.substring(prefix.length());
    }
    private static void syncDir(Context c)throws Exception{
        java.io.FileDescriptor fd=Os.open(c.getNoBackupFilesDir().getAbsolutePath(),OsConstants.O_RDONLY,0);
        try{Os.fsync(fd);}finally{Os.close(fd);}
    }
    private static void write(Context c,byte[] plain)throws Exception{
        if(plain.length>LIMIT)throw new IOException("Journal too large");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));
        cipher.updateAAD(AAD);byte[] iv=cipher.getIV(),sealed=cipher.doFinal(plain);
        if(iv.length!=12)throw new IOException("Invalid journal nonce");
        File stage=temp(c);
        try(FileOutputStream out=new FileOutputStream(stage)){
            out.write(iv);out.write(sealed);out.flush();out.getFD().sync();
        }
        // Directory entry replacement is atomic; fsync makes the prepare/commit decision durable.
        Os.rename(stage.getAbsolutePath(),file(c).getAbsolutePath());syncDir(c);
    }
    private static byte[] read(Context c)throws Exception{
        File f=file(c);long n=f.length();
        if(n<28||n>LIMIT+28L)throw new IOException("Invalid journal size");
        byte[] bytes=new byte[(int)n];
        try(DataInputStream in=new DataInputStream(new FileInputStream(f))){in.readFully(bytes);if(in.read()!=-1)throw new IOException("Journal changed");}
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Arrays.copyOf(bytes,12)));
        cipher.updateAAD(AAD);return cipher.doFinal(bytes,12,bytes.length-12);
    }
    private static final class BoundedBytes extends ByteArrayOutputStream {
        @Override public synchronized void write(int b){if(count>=LIMIT)throw new IllegalArgumentException("Journal too large");super.write(b);}
        @Override public synchronized void write(byte[] b,int off,int len){if(len>LIMIT-count)throw new IllegalArgumentException("Journal too large");super.write(b,off,len);}
    }
    private static void string(DataOutputStream out,String value)throws IOException{
        // UTF-16 code units preserve exact SharedPreferences strings, without writeUTF's 64 KiB limit.
        if(value.length()>LIMIT/2)throw new IOException("Journal string too large");
        out.writeInt(value.length());for(int i=0;i<value.length();i++)out.writeChar(value.charAt(i));
    }
    private static String string(DataInputStream in)throws IOException{
        int n=in.readInt();if(n<0||n>in.available()/2)throw new IOException("Invalid journal string");
        char[] chars=new char[n];for(int i=0;i<n;i++)chars[i]=in.readChar();return new String(chars);
    }
    private static void count(DataOutputStream out,int n)throws IOException{
        if(n<0||n>MAX_ENTRIES)throw new IOException("Journal item limit");out.writeInt(n);
    }
    private static int count(DataInputStream in)throws IOException{
        int n=in.readInt();if(n<0||n>MAX_ENTRIES)throw new IOException("Invalid journal count");return n;
    }
    private static void value(DataOutputStream out,Object v)throws IOException{
        if(v instanceof String){out.writeByte(1);string(out,(String)v);}
        else if(v instanceof Boolean){out.writeByte(2);out.writeBoolean((Boolean)v);}
        else if(v instanceof Integer){out.writeByte(3);out.writeInt((Integer)v);}
        else if(v instanceof Long){out.writeByte(4);out.writeLong((Long)v);}
        else if(v instanceof Float){out.writeByte(5);out.writeInt(Float.floatToRawIntBits((Float)v));}
        else if(v instanceof Set){out.writeByte(6);Set<?> set=(Set<?>)v;count(out,set.size());for(Object x:set){if(!(x instanceof String))throw new IOException("Invalid journal set");string(out,(String)x);}}
        else throw new IOException("Unsupported journal value");
    }
    private static Object value(DataInputStream in)throws IOException{
        switch(in.readUnsignedByte()){
            case 1:return string(in);
            case 2:return in.readBoolean();
            case 3:return in.readInt();
            case 4:return in.readLong();
            case 5:return Float.intBitsToFloat(in.readInt());
            case 6:int n=count(in);Set<String> set=new HashSet<>();for(int i=0;i<n;i++){if(!set.add(string(in)))throw new IOException("Duplicate journal set item");}return set;
            default:throw new IOException("Invalid journal value");
        }
    }
    static void prepare(Context c,List<Map<String,?>> old)throws Exception{
        if(file(c).exists()||old.size()<2||(old.size()>3&&old.size()!=5))throw new IOException("Another restore is pending");
        stage(c,old,0);
    }
    static void prepareHome(Context c,Map<String,?> layout,Map<String,?> schedule)throws Exception{
        if(file(c).exists()||(layout==null&&schedule==null))throw new IOException("Cannot prepare home restore");
        List<Map<String,?>> old=new ArrayList<>();
        if(layout!=null)old.add(layout);
        if(schedule!=null)old.add(schedule);
        stage(c,old,layout!=null?3:4);
    }
    private static void stage(Context c,List<Map<String,?>> old,int first)throws Exception{
        BoundedBytes buffer=new BoundedBytes();
        try(DataOutputStream out=new DataOutputStream(buffer)){
            out.writeByte(first==0?PREPARED:HOME);
            if(first!=0)out.writeByte(first);
            out.writeByte(old.size());
            for(int i=0;i<old.size();i++){
                Map<String,?> portable=PortableBackupPolicy.portable(first+i,old.get(i));
                count(out,portable.size());
                for(Map.Entry<String,?> e:portable.entrySet()){string(out,e.getKey());value(out,e.getValue());}
            }
            // Optional trailer. Existing journals end immediately after the stores.
            if(first!=0||old.size()==5)string(out,HomeUndo.packed(c));
        }
        write(c,buffer.toByteArray());
    }
    static void complete(Context c)throws Exception{
        // A valid committed marker never contains personal data and must precede log cleanup.
        if(!file(c).exists())throw new IOException("No restore transaction");
        write(c,new byte[]{COMMITTED});cleanup(c);
    }
    private static void cleanup(Context c){
        // If removal fails, next startup sees the same authenticated decision and retries.
        try{if(temp(c).exists())temp(c).delete();if(file(c).exists())file(c).delete();syncDir(c);}catch(Exception ignored){}
    }
    static boolean recover(Context c){
        try{
            if(!file(c).exists()){if(temp(c).exists())temp(c).delete();return true;}
            byte[] plain=read(c);
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(plain))){
                int state=in.readUnsignedByte();
                if(state==COMMITTED){if(in.available()!=0)throw new IOException("Invalid commit marker");cleanup(c);return true;}
                if(state!=PREPARED&&state!=HOME)throw new IOException("Unknown journal state");
                int first=state==HOME?in.readUnsignedByte():0;
                int sections=in.readUnsignedByte();
                if(state==HOME){
                    if(first<3||first>4||sections<1||first+sections>5)throw new IOException("Invalid home sections");
                }else
                if(sections<2||(sections>3&&sections!=5))throw new IOException("Invalid journal sections");
                List<Map<String,Object>> old=new ArrayList<>();
                // Fully authenticate and decode before first rollback write; do not reinterpret types.
                for(int i=0;i<sections;i++){
                    Map<String,Object> map=new HashMap<>();int n=count(in);
                    for(int j=0;j<n;j++){
                        String k=string(in);if(PortableBackupPolicy.local(first+i,k)||map.containsKey(k))throw new IOException("Invalid journal key");
                        map.put(k,value(in));
                    }
                    old.add(map);
                }
                String checkpoint=(first!=0||sections==5)&&in.available()>0?string(in):null;
                if(in.available()!=0)throw new IOException("Unexpected journal data");
                for(int i=0;i<sections;i++){
                    SharedPreferences store=c.getSharedPreferences(STORES[first+i],Context.MODE_PRIVATE);
                    if(!NexaStore.replacePortablePrefs(store,first+i,old.get(i)))return false;
                }
                if(checkpoint!=null)HomeUndo.store(c,checkpoint);
                // Mark rollback durable before delete so a stale journal cannot undo later edits.
                complete(c);return true;
            }finally{Arrays.fill(plain,(byte)0);}
        }catch(Exception ignored){return false;}
    }
}
