package com.example.silenttimer;

import android.content.Context;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Compatible v1 envelope; an import validates/decrypts/encrypts everything before a single write. */
public final class VaultBackupUtil {
    public static final int MAX_FILE_CHARS=16*1024*1024;
    static final int MAX_ENTRIES=10000;
    private VaultBackupUtil(){}
    private static SecretKey key(String pass,byte[] salt)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,150000,256);
        try {return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally {spec.clearPassword();}
    }
    private static void checkPass(String pass){if(pass==null||pass.length()<8)throw new IllegalArgumentException("Invalid passphrase");}
    private static void checkSize(String value){if(value==null||value.length()>MAX_FILE_CHARS)throw new IllegalArgumentException("Invalid backup size");}
    private static void version(JSONObject o,String field)throws Exception{
        Object v=o.get(field);
        if(!(v instanceof Integer)||((Integer)v)!=1)throw new IllegalArgumentException("Unsupported backup version");
    }
    private static String string(JSONObject o,String field)throws Exception{
        Object value=o.get(field);
        if(!(value instanceof String))throw new IllegalArgumentException("Invalid Vault field");
        return (String)value;
    }
    public static String exportVault(Context c,String pass)throws Exception{
        checkPass(pass);
        List<NexaStore.VaultEntry> entries=NexaStore.readVaultStrict(c);
        if(entries.size()>MAX_ENTRIES)throw new IllegalArgumentException("Too many entries");
        JSONArray arr=new JSONArray();
        for(NexaStore.VaultEntry x:entries){
            JSONObject o=new JSONObject();o.put("id",x.id);o.put("type",x.type);o.put("title",x.title);
            o.put("username",VaultCrypto.decryptStrict(x.usernameEncrypted));
            o.put("secret",VaultCrypto.decryptStrict(x.secretEncrypted));
            o.put("note",VaultCrypto.decryptStrict(x.noteEncrypted));
            o.put("updated",x.updatedAt);arr.put(o);
        }
        JSONObject plain=new JSONObject();plain.put("schema",1);plain.put("vault",arr);
        return seal(plain.toString(),pass);
    }
    static String seal(String plain,String pass)throws Exception{
        checkPass(pass);checkSize(plain);
        SecureRandom r=new SecureRandom();byte[] salt=new byte[16],iv=new byte[12];r.nextBytes(salt);r.nextBytes(iv);
        Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,key(pass,salt),new GCMParameterSpec(128,iv));
        byte[] enc=cp.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        ByteBuffer bb=ByteBuffer.allocate(4+salt.length+4+iv.length+enc.length);bb.putInt(salt.length).put(salt).putInt(iv.length).put(iv).put(enc);
        JSONObject wrap=new JSONObject();wrap.put("type","NEXA_VAULT_BACKUP");wrap.put("v",1);wrap.put("data",Base64.encodeToString(bb.array(),Base64.NO_WRAP));
        String raw=wrap.toString();checkSize(raw);return raw;
    }
    static String open(String raw,String pass)throws Exception{
        checkPass(pass);checkSize(raw);
        JSONObject wrap=new JSONObject(raw);
        if(!"NEXA_VAULT_BACKUP".equals(string(wrap,"type")))throw new IllegalArgumentException("Invalid backup type");
        version(wrap,"v");
        byte[] all=Base64.decode(string(wrap,"data"),Base64.NO_WRAP);
        ByteBuffer bb=ByteBuffer.wrap(all);
        if(bb.remaining()<4)throw new IllegalArgumentException("Truncated backup");
        int sl=bb.getInt();if(sl<12||sl>32||bb.remaining()<sl+4)throw new IllegalArgumentException("Invalid salt");
        byte[] salt=new byte[sl];bb.get(salt);
        int il=bb.getInt();if(il<12||il>16||bb.remaining()<il+16)throw new IllegalArgumentException("Invalid nonce");
        byte[] iv=new byte[il];bb.get(iv);byte[] enc=new byte[bb.remaining()];bb.get(enc);
        Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.DECRYPT_MODE,key(pass,salt),new GCMParameterSpec(128,iv));
        return new String(cp.doFinal(enc),StandardCharsets.UTF_8);
    }
    static int inspect(String raw,String pass,long token)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        JSONObject plain=new JSONObject(open(raw,pass));version(plain,"schema");
        JSONArray a=plain.getJSONArray("vault");
        if(a.length()==0||a.length()>MAX_ENTRIES)throw new IllegalArgumentException();
        Set<String> ids=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);
            String id=string(o,"id");
            if(id.trim().isEmpty()||!ids.add(id)||string(o,"type").trim().isEmpty()||
                    string(o,"title").trim().isEmpty())throw new IllegalArgumentException();
            for(String k:new String[]{"username","secret","note"})string(o,k);
            if(o.has("updated")){
                Object t=o.get("updated");
                if(!(t instanceof Integer||t instanceof Long)||((Number)t).longValue()<0)throw new IllegalArgumentException();
            }
        }
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return a.length();
    }
    static final class Review {
        final int incoming,current;
        private final String snapshot;
        private final long token;
        private boolean consumed;
        Review(Context c,String raw,String pass,long session)throws Exception{
            if(!SecurityGate.matches(session))throw new IllegalStateException();
            token=session;
            incoming=inspect(raw,pass,session);
            if(incoming<1||incoming>MAX_ENTRIES||!SecurityGate.matches(session))throw new IllegalArgumentException();
            synchronized(NexaStore.class){
                snapshot=NexaStore.portableStore(c,0).getString("vault","[]");
                current=NexaStore.readVaultStrict(c).size();
            }
            source=raw;
        }
        private String source;
        synchronized boolean apply(Context c,String pass){
            if(consumed||!SecurityGate.matches(token))return false;
            consumed=true;
            try{return restore(c,source,pass,this);}finally{source=null;}
        }
    }
    public static boolean importVault(Context c,String raw,String pass){
        return restore(c,raw,pass,null);
    }
    private static boolean restore(Context c,String raw,String pass,Review review){
        try {
            JSONObject plain=new JSONObject(open(raw,pass));version(plain,"schema");
            JSONArray a=plain.getJSONArray("vault");if(a.length()>MAX_ENTRIES)return false;
            List<NexaStore.VaultEntry> out=new ArrayList<>();Set<String> ids=new HashSet<>();
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);NexaStore.VaultEntry x=new NexaStore.VaultEntry();
                x.id=string(o,"id");x.type=string(o,"type");x.title=string(o,"title");
                if(x.id.trim().isEmpty()||!ids.add(x.id)||x.type.trim().isEmpty()||x.title.trim().isEmpty())return false;
                x.usernameEncrypted=VaultCrypto.encryptStrict(string(o,"username"));
                x.secretEncrypted=VaultCrypto.encryptStrict(string(o,"secret"));
                x.noteEncrypted=VaultCrypto.encryptStrict(string(o,"note"));
                if(o.has("updated")){
                    Object updated=o.get("updated");
                    if(!(updated instanceof Integer||updated instanceof Long)||((Number)updated).longValue()<0)return false;
                    x.updatedAt=((Number)updated).longValue();
                }
                out.add(x);
            }
            if(review==null)return NexaStore.replaceVault(c,out);
            synchronized(NexaStore.class){
                android.content.SharedPreferences prefs=NexaStore.portableStore(c,0);
                if(!SecurityGate.matches(review.token)||!review.snapshot.equals(prefs.getString("vault","[]")))return false;
                if(!NexaStore.replaceVault(c,out))return false;
                try{
                    List<NexaStore.VaultEntry> saved=NexaStore.readVaultStrict(c);
                    if(saved.size()!=a.length())throw new IllegalStateException();
                    for(int i=0;i<saved.size();i++){
                        NexaStore.VaultEntry v=saved.get(i);JSONObject old=a.getJSONObject(i);
                        if(!v.id.equals(old.getString("id"))||!v.title.equals(old.getString("title"))||
                            !v.type.equals(old.getString("type"))||v.updatedAt!=out.get(i).updatedAt||
                            !VaultCrypto.decryptStrict(v.usernameEncrypted).equals(old.getString("username"))||
                            !VaultCrypto.decryptStrict(v.secretEncrypted).equals(old.getString("secret"))||
                            !VaultCrypto.decryptStrict(v.noteEncrypted).equals(old.getString("note")))throw new IllegalStateException();
                    }
                    return true;
                }catch(Exception invalid){
                    if(!prefs.edit().putString("vault",review.snapshot).commit())SecurityGate.lock();
                    return false;
                }
            }
        }catch(Exception e){return false;}
    }
}
