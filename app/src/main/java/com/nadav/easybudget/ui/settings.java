package com.nadav.easybudget.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;
import com.nadav.easybudget.R;
import com.nadav.easybudget.work.SmartAlertWorker;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class settings extends AppCompatActivity {

    private static final String WORK_NAME = "SMART_ALERTS_WORK";

    private static final String PREFS = "easybudget_settings";
    private static final String KEY_MONTHLY_BUDGET = "monthly_budget";
    private static final String KEY_SMART_ENABLED = "smart_enabled";
    private static final String KEY_SMART_FREQ_HOURS = "smart_freq_hours";
    private static final String KEY_SMART_THRESHOLD_PERCENT = "smart_threshold_percent";
    private static final String KEY_THEME_MODE = "theme_mode"; // 0=system, 1=light, 2=dark

    private MaterialToolbar toolbar;
    private TextView tvEmail;
    private MaterialButton btnLogout;

    private TextInputEditText etMonthlyBudget;
    private MaterialButton btnSaveBudget;

    private MaterialButton btnToggleSmartAlerts;
    private MaterialButton btnPickFrequency;
    private Slider sliderThreshold;
    private TextView tvThresholdValue;
    private MaterialButton btnApplyAlerts;

    private MaterialButton btnExportPdf;
    private MaterialButton btnBackupRestore;
    private MaterialButton btnPickTheme;

    private SharedPreferences prefs;

    private static final String FREQ_6  = "כל 6 שעות";
    private static final String FREQ_12 = "כל 12 שעות";
    private static final String FREQ_24 = "כל 24 שעות";

    private static final String THEME_SYSTEM = "לפי המערכת";
    private static final String THEME_LIGHT  = "בהיר";
    private static final String THEME_DARK   = "כהה";

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        // ✅ חשוב: Theme לפני setContentView כדי שיעבוד תמיד
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        applyThemeMode(prefs.getInt(KEY_THEME_MODE, 0));

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();
        setupToolbar();
        setupListeners();

        loadFromPrefsToUI();
        loadFromFirebaseToPrefsAndUI();
        showUserEmail();
        refreshSmartAlertsUI();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);
        tvEmail = findViewById(R.id.tvEmail);
        btnLogout = findViewById(R.id.btnLogout);

        etMonthlyBudget = findViewById(R.id.etMonthlyBudget);
        btnSaveBudget = findViewById(R.id.btnSaveBudget);

        btnToggleSmartAlerts = findViewById(R.id.btnToggleSmartAlerts);
        btnPickFrequency = findViewById(R.id.btnPickFrequency);

        sliderThreshold = findViewById(R.id.sliderThreshold);
        tvThresholdValue = findViewById(R.id.tvThresholdValue);
        btnApplyAlerts = findViewById(R.id.btnApplyAlerts);

        btnExportPdf = findViewById(R.id.btnExportPdf);
        btnBackupRestore = findViewById(R.id.btnBackupRestore);
        btnPickTheme = findViewById(R.id.btnPickTheme);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> onBackPressed());
    }

    private void setupListeners() {

        sliderThreshold.addOnChangeListener((slider, value, fromUser) -> {
            tvThresholdValue.setText(((int) value) + "%");
        });

        btnSaveBudget.setOnClickListener(v -> saveMonthlyBudget());
        btnApplyAlerts.setOnClickListener(v -> saveAlertsConfigOnly());

        btnToggleSmartAlerts.setOnClickListener(v -> toggleSmartAlerts());

        btnPickFrequency.setOnClickListener(v -> openFrequencyDialog());
        btnPickTheme.setOnClickListener(v -> openThemeDialog());

        btnExportPdf.setOnClickListener(v ->
                startActivity(new Intent(settings.this, pdf.class))
        );

        btnBackupRestore.setOnClickListener(v ->
                startActivity(new Intent(settings.this, backup_restore.class))
        );

        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    private void showUserEmail() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && !TextUtils.isEmpty(user.getEmail())) {
            tvEmail.setText(user.getEmail());
        } else {
            SharedPreferences loginPrefs = getSharedPreferences(login.MyPREFERENCES, MODE_PRIVATE);
            String email = loginPrefs.getString("email", "—");
            tvEmail.setText(TextUtils.isEmpty(email) ? "—" : email);
        }
    }

    private void loadFromPrefsToUI() {
        float monthly = prefs.getFloat(KEY_MONTHLY_BUDGET, 2000f);
        int freqHours = prefs.getInt(KEY_SMART_FREQ_HOURS, 6);
        int thresholdPercent = prefs.getInt(KEY_SMART_THRESHOLD_PERCENT, 80);
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0);

        etMonthlyBudget.setText(removeTrailingZeros(monthly));

        btnPickFrequency.setText("תדירות בדיקה: " + freqHoursToLabel(freqHours));

        sliderThreshold.setValue(thresholdPercent);
        tvThresholdValue.setText(thresholdPercent + "%");

        btnPickTheme.setText("מצב תצוגה: " + themeModeToLabel(themeMode));
    }

    private void refreshSmartAlertsUI() {
        boolean enabled = prefs.getBoolean(KEY_SMART_ENABLED, true);

        btnToggleSmartAlerts.setText(enabled ? "כבה התראות חכמות" : "הפעל התראות חכמות");

        btnPickFrequency.setEnabled(enabled);
        sliderThreshold.setEnabled(enabled);
        btnApplyAlerts.setEnabled(enabled);

        float alpha = enabled ? 1f : 0.5f;
        btnPickFrequency.setAlpha(alpha);
        sliderThreshold.setAlpha(alpha);
        btnApplyAlerts.setAlpha(alpha);
    }

    private void loadFromFirebaseToPrefsAndUI() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseDatabase.getInstance()
                .getReference("user_settings")
                .child(uid)
                .get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) return;

                    try {
                        Object mb = task.getResult().child("monthlyBudget").getValue();
                        Object en = task.getResult().child("smartAlertsEnabled").getValue();
                        Object fh = task.getResult().child("frequencyHours").getValue();
                        Object th = task.getResult().child("thresholdPercent").getValue();
                        Object tm = task.getResult().child("themeMode").getValue();

                        SharedPreferences.Editor ed = prefs.edit();

                        if (mb != null) ed.putFloat(KEY_MONTHLY_BUDGET, toFloat(mb, 2000f));
                        if (en != null) ed.putBoolean(KEY_SMART_ENABLED, toBoolean(en, true));
                        if (fh != null) ed.putInt(KEY_SMART_FREQ_HOURS, toInt(fh, 6));
                        if (th != null) ed.putInt(KEY_SMART_THRESHOLD_PERCENT, toInt(th, 80));
                        if (tm != null) ed.putInt(KEY_THEME_MODE, toInt(tm, 0));

                        ed.apply();

                        loadFromPrefsToUI();
                        refreshSmartAlertsUI();
                    } catch (Exception ignored) { }
                });
    }

    private void saveMonthlyBudget() {
        String s = etMonthlyBudget.getText() != null ? etMonthlyBudget.getText().toString().trim() : "";
        if (TextUtils.isEmpty(s)) {
            etMonthlyBudget.setError("הכנס תקציב");
            return;
        }

        float val;
        try {
            val = Float.parseFloat(s);
        } catch (Exception e) {
            etMonthlyBudget.setError("מספר לא תקין");
            return;
        }

        prefs.edit().putFloat(KEY_MONTHLY_BUDGET, val).apply();
        writeUserSettingsToFirebase();

        Toast.makeText(this, "התקציב נשמר ✅", Toast.LENGTH_SHORT).show();
    }

    private void saveAlertsConfigOnly() {
        int freqHours = labelToFreqHours(btnPickFrequency.getText() != null ? btnPickFrequency.getText().toString() : "");
        int threshold = (int) sliderThreshold.getValue();

        prefs.edit()
                .putInt(KEY_SMART_FREQ_HOURS, freqHours)
                .putInt(KEY_SMART_THRESHOLD_PERCENT, threshold)
                .apply();

        writeUserSettingsToFirebase();

        if (prefs.getBoolean(KEY_SMART_ENABLED, true)) {
            scheduleSmartAlertsWork();
        }

        Toast.makeText(this, "הגדרות התראות נשמרו ✅", Toast.LENGTH_SHORT).show();
    }

    private void toggleSmartAlerts() {
        boolean current = prefs.getBoolean(KEY_SMART_ENABLED, true);
        boolean next = !current;
        prefs.edit().putBoolean(KEY_SMART_ENABLED, next).apply();
        writeUserSettingsToFirebase();

        if (next) {
            scheduleSmartAlertsWork();
        } else {
            WorkManager.getInstance(this).cancelUniqueWork(WORK_NAME);
        }

        refreshSmartAlertsUI();
    }

    private void openFrequencyDialog() {
        String[] items = new String[]{FREQ_6, FREQ_12, FREQ_24};

        new MaterialAlertDialogBuilder(this)
                .setTitle("בחר תדירות בדיקה")
                .setItems(items, (d, which) -> {
                    String chosen = items[which];
                    btnPickFrequency.setText("תדירות בדיקה: " + chosen);
                })
                .show();
    }

    private void openThemeDialog() {
        String[] items = new String[]{THEME_SYSTEM, THEME_LIGHT, THEME_DARK};

        new MaterialAlertDialogBuilder(this)
                .setTitle("מצב תצוגה")
                .setItems(items, (d, which) -> {
                    int mode = which; // 0/1/2
                    prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
                    writeUserSettingsToFirebase();

                    applyThemeMode(mode);
                    recreate();
                })
                .show();
    }

    private void applyThemeMode(int mode) {
        if (mode == 1) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        else if (mode == 2) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    private void scheduleSmartAlertsWork() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        int freqHours = prefs.getInt(KEY_SMART_FREQ_HOURS, 6);
        int threshold = prefs.getInt(KEY_SMART_THRESHOLD_PERCENT, 80);

        Data input = new Data.Builder()
                .putString("uid", uid)
                .putInt("thresholdPercent", threshold)
                .build();

        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(
                SmartAlertWorker.class,
                Math.max(6, freqHours),
                TimeUnit.HOURS
        ).setInputData(input).build();

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
        );
    }

    private void writeUserSettingsToFirebase() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        float monthlyBudget = prefs.getFloat(KEY_MONTHLY_BUDGET, 2000f);
        boolean smartEnabled = prefs.getBoolean(KEY_SMART_ENABLED, true);
        int freqHours = prefs.getInt(KEY_SMART_FREQ_HOURS, 6);
        int threshold = prefs.getInt(KEY_SMART_THRESHOLD_PERCENT, 80);
        int themeMode = prefs.getInt(KEY_THEME_MODE, 0);

        Map<String, Object> map = new HashMap<>();
        map.put("monthlyBudget", monthlyBudget);
        map.put("smartAlertsEnabled", smartEnabled);
        map.put("frequencyHours", freqHours);
        map.put("thresholdPercent", threshold);
        map.put("themeMode", themeMode);

        FirebaseDatabase.getInstance()
                .getReference("user_settings")
                .child(uid)
                .setValue(map);
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("התנתקות")
                .setMessage("אתה בטוח שברצונך להתנתק?")
                .setPositiveButton("התנתק", (d, w) -> doLogout())
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void doLogout() {
        FirebaseAuth.getInstance().signOut();

        // נקה prefs של login (אם יש)
        try {
            getSharedPreferences(login.MyPREFERENCES, MODE_PRIVATE).edit().clear().apply();
        } catch (Exception ignored) {}

        Intent i = new Intent(this, login.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }

    // -------------------------
    // helpers
    // -------------------------

    private String removeTrailingZeros(float v) {
        if (v == (long) v) return String.valueOf((long) v);
        return String.valueOf(v);
    }

    private String freqHoursToLabel(int hours) {
        if (hours <= 6) return FREQ_6;
        if (hours <= 12) return FREQ_12;
        return FREQ_24;
    }

    private int labelToFreqHours(@NonNull String labelText) {
        if (labelText.contains(FREQ_12)) return 12;
        if (labelText.contains(FREQ_24)) return 24;
        return 6;
    }

    private String themeModeToLabel(int mode) {
        if (mode == 1) return THEME_LIGHT;
        if (mode == 2) return THEME_DARK;
        return THEME_SYSTEM;
    }

    private int toInt(Object o, int def) {
        try {
            if (o instanceof Long) return ((Long) o).intValue();
            if (o instanceof Integer) return (Integer) o;
            if (o instanceof Double) return ((Double) o).intValue();
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return def;
        }
    }

    private float toFloat(Object o, float def) {
        try {
            if (o instanceof Double) return ((Double) o).floatValue();
            if (o instanceof Long) return ((Long) o).floatValue();
            if (o instanceof Integer) return ((Integer) o).floatValue();
            return Float.parseFloat(String.valueOf(o));
        } catch (Exception e) {
            return def;
        }
    }

    private boolean toBoolean(Object o, boolean def) {
        try {
            if (o instanceof Boolean) return (Boolean) o;
            return Boolean.parseBoolean(String.valueOf(o));
        } catch (Exception e) {
            return def;
        }
    }
}
