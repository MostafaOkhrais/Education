package tech.thamara.classroom;

import android.util.Base64;

import java.nio.ByteBuffer;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

// تشفير التوكن بمفتاح محفوظ بالـ Android Keystore (المفتاح ما بيطلع من الجهاز)
final class Secure {
    private static final String ALIAS = "thamara_classroom";

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator g = KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            g.init(new android.security.keystore.KeyGenParameterSpec.Builder(ALIAS,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build());
            return g.generateKey();
        }
        return (SecretKey) ks.getKey(ALIAS, null);
    }

    // لو الـ Keystore ما اشتغل على جهاز غريب، ما بنخلي الدخول يفشل: بنحفظ بدون تشفير ونعلّمه بـ p:
    static String enc(String plain) {
        if (plain == null) return null;
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = c.getIV(), ct = c.doFinal(plain.getBytes("UTF-8"));
            ByteBuffer b = ByteBuffer.allocate(1 + iv.length + ct.length);
            b.put((byte) iv.length).put(iv).put(ct);
            return "e:" + Base64.encodeToString(b.array(), Base64.NO_WRAP);
        } catch (Exception e) {
            return "p:" + plain;
        }
    }

    static String dec(String s) {
        if (s == null || s.length() < 2) return null;
        try {
            if (s.startsWith("p:")) return s.substring(2);
            byte[] all = Base64.decode(s.substring(2), Base64.NO_WRAP);
            int n = all[0];
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, all, 1, n));
            return new String(c.doFinal(all, 1 + n, all.length - 1 - n), "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }
}
