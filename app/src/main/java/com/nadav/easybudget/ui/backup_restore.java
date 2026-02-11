package com.nadav.easybudget.ui;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.nadav.easybudget.R;
import com.nadav.easybudget.services.BackupService;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class backup_restore extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private MaterialButton btnExport;
    private MaterialButton btnImport;
    private View progress;
    private TextView tvStatus;

    private final ActivityResultLauncher<String> createBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"),
                    this::onBackupUriCreated);

    private final ActivityResultLauncher<String[]> openBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                    this::onBackupUriSelected);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_backup_restore);

        toolbar = findViewById(R.id.toolbar);
        btnExport = findViewById(R.id.btnExportBackup);
        btnImport = findViewById(R.id.btnImportBackup);
        progress = findViewById(R.id.progressOverlay);
        tvStatus = findViewById(R.id.tvStatus);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        btnExport.setOnClickListener(v -> startExport());
        btnImport.setOnClickListener(v -> confirmImport());
    }

    private void startExport() {
        String name = "easybudget-backup-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".json";
        createBackupLauncher.launch(name);
    }

    private void onBackupUriCreated(@Nullable Uri uri) {
        if (uri == null) return;

        setLoading(true, "מייצא גיבוי…");

        BackupService.exportToUri(this, uri, new BackupService.Callback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    setLoading(false, "הגיבוי נשמר בהצלחה ✅");
                    Toast.makeText(backup_restore.this, "הגיבוי נשמר בהצלחה", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> {
                    setLoading(false, "שגיאה ביצוא: " + e.getMessage());
                    Toast.makeText(backup_restore.this, "שגיאה: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void confirmImport() {
        new AlertDialog.Builder(this)
                .setTitle("שחזור נתונים")
                .setMessage("שחזור ידרוס את הנתונים הקיימים (הוצאות/הכנסות/מטרות/קטגוריות/התראות/הגדרות) עבור המשתמש הנוכחי. להמשיך?")
                .setPositiveButton("המשך", (d, w) -> startImport())
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void startImport() {
        openBackupLauncher.launch(new String[]{"application/json", "text/*"});
    }

    private void onBackupUriSelected(@Nullable Uri uri) {
        if (uri == null) return;

        setLoading(true, "משחזר נתונים…");

        BackupService.restoreFromUri(this, uri, new BackupService.Callback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    setLoading(false, "השחזור הסתיים בהצלחה ✅");
                    Toast.makeText(backup_restore.this, "השחזור הסתיים בהצלחה", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> {
                    setLoading(false, "שגיאה בשחזור: " + e.getMessage());
                    Toast.makeText(backup_restore.this, "שגיאה: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void setLoading(boolean loading, String status) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnExport.setEnabled(!loading);
        btnImport.setEnabled(!loading);
        tvStatus.setText(status == null ? "" : status);
    }
}
