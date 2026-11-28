package com.example.dlink;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

/** Stores router host and admin password encrypted on the device. */
public final class SettingsStore {

    private static final String FILE = "router_prefs";
    private final SharedPreferences prefs;

    public SettingsStore(Context ctx) throws Exception {
        MasterKey key = new MasterKey.Builder(ctx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();
        prefs = EncryptedSharedPreferences.create(ctx, FILE, key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
    }

    public String host() { return prefs.getString("host", "192.168.0.1"); }
    public String user() { return prefs.getString("user", "Admin"); }
    public String password() { return prefs.getString("password", ""); }

    public void save(String host, String user, String password) {
        prefs.edit().putString("host", host).putString("user", user)
                .putString("password", password).apply();
    }
}
