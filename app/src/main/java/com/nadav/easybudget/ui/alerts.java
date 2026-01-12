package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.AlertsAdapter;
import com.nadav.easybudget.model.Alert;
import com.nadav.easybudget.services.DatabaseService;

import java.util.List;

public class alerts extends AppCompatActivity {

    private static final String TAG = "alerts";

    private MaterialToolbar toolbar;
    private RecyclerView rvAlerts;
    private TextView tvEmpty;
    private AlertsAdapter adapter;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alerts);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        toolbar = findViewById(R.id.toolbar);
        rvAlerts = findViewById(R.id.rvAlerts);
        tvEmpty = findViewById(R.id.tvEmpty);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new AlertsAdapter();
        rvAlerts.setLayoutManager(new LinearLayoutManager(this));
        rvAlerts.setAdapter(adapter);

        // ✅ בדיקה: לחיצה ארוכה על הכותרת יוצרת התראה אם אין לך עדיין נתונים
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
        String uid = prefs.getString("uid", null);
        if (uid != null) return uid;
        return FirebaseAuth.getInstance().getUid();
    }
}
