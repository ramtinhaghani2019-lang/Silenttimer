package com.example.silenttimer;

import android.util.Base64;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Strict methods distinguish an intentionally empty field from a cryptographic failure.
 * Legacy non-Vault callers retain their existing string-returning interface. */
public final class VaultCrypto {
    private static final String STORE = "AndroidKeyStore";
    private static final String ALIAS = "nexa_vault_aes_v1";
    private VaultCrypto() {}

    private static synchronized SecretKey key(boolean create) throws Exception {
        KeyStore ks = KeyStore.getInstance(STORE);
        ks.load(null);
        if (ks.containsAlias(ALIAS)) {
            SecretKey existing = (SecretKey) ks.getKey(ALIAS, null);
            if (existing == null) throw new java.security.KeyStoreException("Vault key unavailable");
            return existing;
        }
        // A read must never generate a replacement for a missing old key.
        if (!create) throw new java.security.KeyStoreException("Vault key unavailable");
        KeyGenerator kg = KeyGenerator.getInstance("AES", STORE);
        android.security.keystore.KeyGenParameterSpec spec =
                new android.security.keystore.KeyGenParameterSpec.Builder(
                        ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT |
                        android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true).build();
        kg.init(spec);
        return kg.generateKey();
    }
    public static String encryptStrict(String raw) throws Exception {
        if (raw == null) throw new IllegalArgumentException("Missing Vault field");
        if (raw.isEmpty()) return "";
        return encryptWithKey(raw, key(true));
    }
    public static String decryptStrict(String packed) throws Exception {
        if (packed == null) throw new IllegalArgumentException("Missing Vault field");
        if (packed.isEmpty()) return "";
        return decryptWithKey(packed, key(false));
    }
    // Package-private primitives share the exact production wire format with JVM tests.
    static String encryptWithKey(String raw, SecretKey key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV();
        byte[] out = cipher.doFinal(raw.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(ByteBuffer.allocate(4+iv.length+out.length)
                .putInt(iv.length).put(iv).put(out).array(), Base64.NO_WRAP);
    }
    static String decryptWithKey(String packed, SecretKey key) throws Exception {
        byte[] all = Base64.decode(packed, Base64.NO_WRAP);
        if (all.length < 4+12+16) throw new IllegalArgumentException("Invalid ciphertext");
        ByteBuffer bb = ByteBuffer.wrap(all);
        int ivLen = bb.getInt();
        if (ivLen < 12 || ivLen > 32 || bb.remaining() < ivLen+16)
            throw new IllegalArgumentException("Invalid ciphertext");
        byte[] iv = new byte[ivLen]; bb.get(iv);
        byte[] encrypted = new byte[bb.remaining()]; bb.get(encrypted);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128,iv));
        return new String(cipher.doFinal(encrypted),StandardCharsets.UTF_8);
    }
    public static String encrypt(String raw) {
        try { return encryptStrict(raw == null ? "" : raw); } catch (Exception e) { return ""; }
    }
    public static String decrypt(String packed) {
        try { return decryptStrict(packed == null ? "" : packed); } catch (Exception e) { return ""; }
    }
}
