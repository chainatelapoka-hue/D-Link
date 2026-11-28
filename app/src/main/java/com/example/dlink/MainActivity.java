package com.example.dlink;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SettingsStore store;
    private EditText hostInput, userInput, passInput, newSsidInput, newWifiPass;
    private TextView statusText, resultText;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        hostInput = findViewById(R.id.hostInput);
        userInput = findViewById(R.id.userInput);
        passInput = findViewById(R.id.passInput);
        newSsidInput = findViewById(R.id.newSsidInput);
        newWifiPass = findViewById(R.id.newWifiPass);
        statusText = findViewById(R.id.statusText);
        resultText = findViewById(R.id.resultText);

        try {
            store = new SettingsStore(this);
            hostInput.setText(store.host());
            userInput.setText(store.user());
        } catch (Exception e) {
            statusText.setText("সেটিংস লোড হয়নি: " + e.getMessage());
        }

        findViewById(R.id.saveButton).setOnClickListener(v -> {
            store.save(hostInput.getText().toString(), userInput.getText().toString(),
                    passInput.getText().toString());
            passInput.setText("");
            Toast.makeText(this, "সেভ হয়েছে", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.refreshButton).setOnClickListener(v -> refresh());
        findViewById(R.id.wifiButton).setOnClickListener(v -> confirmWifi());
    }

    private void refresh() {
        final String host = store.host();
        final String user = store.user();
        final String pass = store.password();
        if (pass.isEmpty()) {
            statusText.setText("পাসওয়ার্ড সেভ নেই। পাসওয়ার্ড আবার দিয়ে সেভ করুন।");
            return;
        }
        statusText.setText("লগইন হচ্ছে... (" + host + ")");
        resultText.setText("");
        io.execute(() -> {
            String out;
            try {
                RouterClient rc = new RouterClient(host);
                if (!rc.login(user, pass)) {
                    out = "লগইন ব্যর্থ। ইউজারনেম/পাসওয়ার্ড চেক করুন।";
                } else {
                    List<String[]> rows = StatusParser.rows(rc.fetchStatus());
                    StringBuilder sb = new StringBuilder();
                    for (String[] r : rows) sb.append(r[0]).append(": ").append(r[1]).append('\n');
                    out = sb.length() == 0 ? "কোনো তথ্য পাওয়া যায়নি" : sb.toString();
                }
            } catch (Throwable e) {
                out = "সংযোগ ব্যর্থ: " + e.getClass().getSimpleName() + " - " + e.getMessage();
            }
            final String result = out;
            ui.post(() -> {
                statusText.setText("হয়েছে");
                resultText.setText(result);
            });
        });
    }

    private void confirmWifi() {
        final String ssid = newSsidInput.getText().toString().trim();
        final String psk = newWifiPass.getText().toString();
        if (store.password().isEmpty()) {
            statusText.setText("আগে অ্যাডমিন পাসওয়ার্ড সেভ করুন");
            return;
        }
        if (ssid.isEmpty() || ssid.length() > 32) {
            Toast.makeText(this, "Wi-Fi নাম ১-৩২ অক্ষরের মধ্যে হতে হবে", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!psk.isEmpty() && (psk.length() < 8 || psk.length() > 63)) {
            Toast.makeText(this, "পাসওয়ার্ড ৮-৬৩ অক্ষর হতে হবে (বা খালি রাখুন)", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Wi-Fi বদলাবেন?")
                .setMessage("নতুন নাম: " + ssid
                        + (psk.isEmpty() ? "\nপাসওয়ার্ড: আগেরটাই থাকবে" : "\nনতুন পাসওয়ার্ড দেওয়া হয়েছে")
                        + "\n\nএতে ওয়াই-ফাই সংযোগ বিচ্ছিন্ন হতে পারে। নিশ্চিত?")
                .setPositiveButton("হ্যাঁ", (d, w) -> applyWifi(ssid, psk))
                .setNegativeButton("না", null)
                .show();
    }

    private void applyWifi(final String ssid, final String psk) {
        final String host = store.host();
        final String user = store.user();
        final String pass = store.password();
        statusText.setText("Wi-Fi সেটিংস পাঠানো হচ্ছে...");
        newWifiPass.setText("");
        io.execute(() -> {
            String out;
            try {
                RouterClient rc = new RouterClient(host);
                if (!rc.login(user, pass)) {
                    out = "লগইন ব্যর্থ। কিছু বদলানো হয়নি।";
                } else {
                    RouterClient.Wlan w = rc.fetchWlan();
                    rc.saveWlan(w, ssid, psk);
                    RouterClient.Wlan after = rc.fetchWlan();
                    out = ssid.equals(after.ssid)
                            ? "Wi-Fi আপডেট হয়েছে। নতুন নাম: " + after.ssid
                            : "আপডেট হয়নি। রাউটারে এখনও আছে: " + after.ssid;
                }
            } catch (Throwable e) {
                out = "পাঠানো হয়েছে, কিন্তু উত্তর পাওয়া যায়নি (Wi-Fi বদলে থাকতে পারে)। "
                        + "নতুন নাম দিয়ে যুক্ত হয়ে স্ট্যাটাস দেখুন। (" + e.getClass().getSimpleName() + ")";
            }
            final String result = out;
            ui.post(() -> {
                statusText.setText("হয়েছে");
                resultText.setText(result);
            });
        });
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }
}
