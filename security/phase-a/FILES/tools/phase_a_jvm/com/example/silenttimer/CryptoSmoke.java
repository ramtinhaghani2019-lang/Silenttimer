package com.example.silenttimer;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.util.Base64;
public class CryptoSmoke {
    private static int count=0;
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);System.out.println("PASS "+label);count++;}
    interface Action{void run()throws Exception;}
    private static void fails(Action action,String label){boolean failed=false;try{action.run();}catch(Exception e){failed=true;}check(failed,label);}
    public static void main(String[] args)throws Exception{
        KeyGenerator g=KeyGenerator.getInstance("AES");g.init(256);SecretKey key=g.generateKey(),other=g.generateKey();
        String raw="فارسی 🔐 synthetic",enc=VaultCrypto.encryptWithKey(raw,key);
        check(raw.equals(VaultCrypto.decryptWithKey(enc,key)),"AES-GCM Unicode round trip");
        check(!enc.equals(VaultCrypto.encryptWithKey(raw,key)),"fresh IV");
        fails(()->VaultCrypto.decryptWithKey(enc,other),"wrong key rejected");
        byte[] bytes=Base64.getDecoder().decode(enc);bytes[bytes.length-1]^=1;
        fails(()->VaultCrypto.decryptWithKey(Base64.getEncoder().encodeToString(bytes),key),"tampered ciphertext rejected");
        fails(()->VaultCrypto.decryptWithKey("bad",key),"truncated rejected");
        bytes[0]=127;fails(()->VaultCrypto.decryptWithKey(Base64.getEncoder().encodeToString(bytes),key),"invalid IV length rejected");
        check(VaultCrypto.encryptStrict("").isEmpty()&&VaultCrypto.decryptStrict("").isEmpty(),"legitimate empty strict fields");
        fails(()->VaultCrypto.decryptStrict(null),"missing field rejected");
        fails(()->VaultCrypto.decryptStrict(enc),"missing AndroidKeyStore fails, not blank");
        check(VaultCrypto.decrypt(enc).isEmpty(),"legacy facade remains compatible");
        String hash=SecurityUtil.hashPin("1234");
        check(!hash.isEmpty()&&SecurityUtil.verifyPin("1234",hash),"existing PIN format");
        check(!SecurityUtil.verifyPin("5678",hash),"wrong PIN rejected");
        check(!hash.equals(SecurityUtil.hashPin("1234")),"random PIN salt");
        check(!SecurityUtil.verifyPin("1234","invalid"),"invalid PIN hash rejected");
        System.out.println("PASS "+count+" JVM checks");
    }
}
