package com.example.lab7.coach;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.example.lab7.BuildConfig;
import java.security.KeyStore;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class PhoneAccess {
    private static final String NAME = "coach.phone.access";
    static boolean required() { return !BuildConfig.AI_CERT.isEmpty(); }

    static String normalize(String input) {
        return input.trim().replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private static SecretKey secret() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(NAME)) return (SecretKey) store.getKey(NAME, null);
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(NAME,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    static boolean save(Context ctx, String code) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secret());
            cipher.updateAAD(BuildConfig.AI_URL.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] data = cipher.doFinal(code.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            ctx.getSharedPreferences(NAME, 0).edit()
                    .putString("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                    .putString("data", Base64.encodeToString(data, Base64.NO_WRAP)).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    static String read(Context ctx) {
        if (!required()) return BuildConfig.AI_KEY;
        var prefs = ctx.getSharedPreferences(NAME, 0);
        if (!prefs.contains("data")) return "";
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secret(), new GCMParameterSpec(128,
                    Base64.decode(prefs.getString("iv", ""), Base64.NO_WRAP)));
            cipher.updateAAD(BuildConfig.AI_URL.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return new String(cipher.doFinal(Base64.decode(prefs.getString("data", ""), Base64.NO_WRAP)),
                    java.nio.charset.StandardCharsets.US_ASCII);
        } catch (Exception e) { return ""; }
    }

    static void forget(Context ctx) {
        ctx.getSharedPreferences(NAME, 0).edit().clear().apply();
    }
}
