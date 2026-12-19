package android.security.keystore;
// Compilation stub only: AndroidKeyStore itself is never simulated as available.
public final class KeyGenParameterSpec implements java.security.spec.AlgorithmParameterSpec {
    public static class Builder {
        public Builder(String alias,int purposes){}
        public Builder setBlockModes(String... v){return this;}
        public Builder setEncryptionPaddings(String... v){return this;}
        public Builder setRandomizedEncryptionRequired(boolean v){return this;}
        public KeyGenParameterSpec build(){return new KeyGenParameterSpec();}
    }
}
