package com.example.dlink;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SettingsStore store;
    private EditText hostInput, userInput, passInput;
    private TextView statusText, resultText;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        hostInput = findViewById(R.id.hostInput);
        userInput = findViewById(R.id.userInput);
        passInput = findViewById(R.id.passInput);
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

        ((Button) findViewById(R.id.refreshButton)).setOnClickListener(v -> refresh());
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

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }
}
