package com.example.silenttimer;

import android.content.Context;
import android.util.Base64;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Versioned, authenticated general backup; distinct from the existing Vault format. */
public final class PortableBackupUtil {
    static final String TYPE="NEXA_GENERAL_BACKUP";
    static final int MIN_PASSWORD=12;
    private static final int ITERATIONS=210000;
    private static final byte[] AAD=(TYPE+":1").getBytes(StandardCharsets.UTF_8);
    private PortableBackupUtil(){}
    private static void checkSize(String s){if(s==null||s.length()>VaultBackupUtil.MAX_FILE_CHARS)throw new IllegalArgumentException("Invalid backup size");}
    private static SecretKeySpec key(String pass,byte[] salt)throws Exception{
        if(pass==null||pass.length()<MIN_PASSWORD)throw new IllegalArgumentException("Invalid password");
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,ITERATIONS,256);
        try{return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally{spec.clearPassword();}
    }
    static String seal(String raw,String pass)throws Exception{
        checkSize(raw);byte[] salt=new byte[16],iv=new byte[12];SecureRandom r=new SecureRandom();r.nextBytes(salt);r.nextBytes(iv);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(pass,salt),new GCMParameterSpec(128,iv));cipher.updateAAD(AAD);
        byte[] data=cipher.doFinal(raw.getBytes(StandardCharsets.UTF_8));
        JSONObject o=new JSONObject();o.put("type",TYPE);o.put("v",1);o.put("salt",Base64.encodeToString(salt,Base64.NO_WRAP));o.put("iv",Base64.encodeToString(iv,Base64.NO_WRAP));o.put("data",Base64.encodeToString(data,Base64.NO_WRAP));
        String out=o.toString();checkSize(out);return out;
    }
    static String open(String raw,String pass)throws Exception{
        checkSize(raw);JSONObject o=new JSONObject(raw);
        if(!TYPE.equals(o.optString("type"))||!(o.opt("v") instanceof Integer)||o.getInt("v")!=1)throw new IllegalArgumentException("Unsupported backup");
        byte[] salt=Base64.decode(o.getString("salt"),Base64.NO_WRAP),iv=Base64.decode(o.getString("iv"),Base64.NO_WRAP),data=Base64.decode(o.getString("data"),Base64.NO_WRAP);
        if(salt.length!=16||iv.length!=12||data.length<16)throw new IllegalArgumentException("Invalid backup");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(pass,salt),new GCMParameterSpec(128,iv));cipher.updateAAD(AAD);
        String plain=new String(cipher.doFinal(data),StandardCharsets.UTF_8);checkSize(plain);return plain;
    }
    static boolean encrypted(String raw)throws Exception{checkSize(raw);JSONObject o=new JSONObject(raw);if(o.has("type")){if(!TYPE.equals(o.optString("type")))throw new IllegalArgumentException("Wrong backup type");return true;}if(!o.has("nexa")||!o.has("silent"))throw new IllegalArgumentException("Not a Nexa backup");return false;}
    public static String exportEncrypted(Context c,String password)throws Exception{return seal(NexaStore.exportJson(c),password);}
    public static boolean restore(Context c,String raw,String pass,boolean allowLegacy){
        try{if(encrypted(raw))return NexaStore.importJson(c,open(raw,pass));return allowLegacy&&NexaStore.importJson(c,raw);}
        catch(Exception e){return false;}
    }
    static boolean restoreAuthorized(Context c,String raw,String pass,boolean allowLegacy,long token){
        try{
            if(!SecurityGate.matches(token))return false;
            boolean sealed=encrypted(raw);
            if(!sealed&&!allowLegacy)return false;
            String plain=sealed?open(raw,pass):raw;
            return SecurityGate.matches(token)&&NexaStore.importJson(c,plain,token,true);
        }catch(Exception e){return false;}
    }
}
