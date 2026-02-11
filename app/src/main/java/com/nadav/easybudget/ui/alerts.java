package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Data;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.AlertsAdapter;
import com.nadav.easybudget.model.Alert;
import com.nadav.easybudget.services.DatabaseService;
import com.nadav.easybudget.work.SmartAlertWorker;

import java.util.List;
import java.util.concurrent.TimeUnit;

public class alerts extends AppCompatActivity {

    private static final String TAG = "alerts";

    // SharedPreferences (ההגדרות האמיתיות)
    private static final String PREFS = "easybudget_settings";
    private static final String KEY_SMART_ENABLED = "smart_enabled";
    private static final String KEY_SMART_FREQ_HOURS = "smart_freq_hours";

    private static final String WORK_NAME = "SMART_ALERTS_WORK";

    private MaterialToolbar toolbar;
    private RecyclerView rvAlerts;
    private TextView tvEmpty;
    private AlertsAdapter adapter;

    private SwitchMaterial swSmartAlerts;

    // נשאר כדי שלא תישבר לך שיטת uid שלך
    private SharedPreferences legacyPrefs;
    private SharedPreferences settingsPrefs;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alerts);

        legacyPrefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        settingsPrefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        toolbar = findViewById(R.id.toolbar);
        rvAlerts = findViewById(R.id.rvAlerts);
        tvEmpty = findViewById(R.id.tvEmpty);
        swSmartAlerts = findViewById(R.id.swSmartAlerts);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new AlertsAdapter();
        rvAlerts.setLayoutManager(new LinearLayoutManager(this));
        rvAlerts.setAdapter(adapter);

        // מצב התחלתי של הכיבוי/הפעלה
        boolean enabled = settingsPrefs.getBoolean(KEY_SMART_ENABLED, true);
        swSmartAlerts.setChecked(enabled);

        swSmartAlerts.setOnCheckedChangeListener((buttonView, isChecked) -> {
            settingsPrefs.edit().putBoolean(KEY_SMART_ENABLED, isChecked).apply();

            if (isChecked) {
                int hours = settingsPrefs.getInt(KEY_SMART_FREQ_HOURS, 6);
                scheduleSmartAlertsWorker(hours);
                Toast.makeText(this, "התראות הופעלו ✅", Toast.LENGTH_SHORT).show();
            } else {
                cancelSmartAlertsWorker();
                Toast.makeText(this, "התראות כובו ✅", Toast.LENGTH_SHORT).show();
            }
        });

        // ✅ בדיקה: לחיצה ארוכה על הכותרת יוצרת התראה אם אין נתונים
        toolbar.setOnLongClickListener(v -> {
            String uid = getUid();
            if (uid == null) return true;

            Alert a = new Alert(
                    String.valueOf(System.currentTimeMillis()),
                    uid,
                    "בדיקה: התראה ראשונה ✅",
                    "TEST",
                    System.currentTimeMillis(),
                    false
            );

            DatabaseService.getInstance().writeAlert(a, null);
            loadAlerts();
            return true;
        });

        loadAlerts();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAlerts();

        // אם שינו בהגדרות – נסנכרן את הסוויץ'
        boolean enabled = settingsPrefs.getBoolean(KEY_SMART_ENABLED, true);
        if (swSmartAlerts.isChecked() != enabled) {
            swSmartAlerts.setChecked(enabled);
        }
    }

    private void loadAlerts() {
        String uid = getUid();
        Log.d(TAG, "loadAlerts uid=" + uid);

        if (uid == null) {
            showEmpty(true);
            return;
        }

        DatabaseService.getInstance().getAlertsForUser(uid, new DatabaseService.DatabaseCallback<List<Alert>>() {
            @Override
            public void onCompleted(List<Alert> list) {
                Log.d(TAG, "alerts count=" + (list == null ? 0 : list.size()));
                adapter.submit(list);
                showEmpty(list == null || list.isEmpty());
            }

            @Override
            public void onFailed(Exception e) {
                Log.e(TAG, "getAlertsForUser failed", e);
                adapter.submit(null);
                showEmpty(true);
            }
        });
    }

    private void showEmpty(boolean empty) {
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rvAlerts.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private String getUid() {
        String uid = legacyPrefs.getString("uid", null);
        if (uid != null) return uid;
        return FirebaseAuth.getInstance().getUid();
    }

    private void scheduleSmartAlertsWorker(int hours) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        Data input = new Data.Builder()
                .putString("userId", uid)
                .build();

        PeriodicWorkRequest req =
                new PeriodicWorkRequest.Builder(SmartAlertWorker.class, hours, TimeUnit.HOURS)
                        .setInputData(input)
                        .build();

        WorkManager.getInstance(this)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req);
    }

    private void cancelSmartAlertsWorker() {
        WorkManager.getInstance(this).cancelUniqueWork(WORK_NAME);
    }
}
