package com.nadav.easybudget.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.nadav.easybudget.R;

public class mainhomepage extends AppCompatActivity {

    private static final int REQ_NOTIF = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mainhomepage);

        // כפתורים
        MaterialButton btnAddExpense = findViewById(R.id.btnAddExpense);
        MaterialButton btnAddIncome  = findViewById(R.id.btnAddIncome);
        MaterialButton btnMabat      = findViewById(R.id.btnMabatAl);
        MaterialButton btnBack       = findViewById(R.id.btnBackToMain);

        btnAddExpense.setOnClickListener(v ->
                startActivity(new Intent(this, add_expense.class)));

        btnAddIncome.setOnClickListener(v ->
                startActivity(new Intent(this, add_income.class)));

        btnMabat.setOnClickListener(v ->
                startActivity(new Intent(this, mabat_al
                        .class)));

        btnBack.setOnClickListener(v ->
                startActivity(new Intent(this, MainActivity.class)));

        // לבקש הרשאה רק אחרי שהמסך כבר מצויר (מונע תקיעות/מסך שחור באמולטור)
        new Handler(Looper.getMainLooper()).post(this::requestNotificationPermissionSafely);
    }

    private void requestNotificationPermissionSafely() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        this, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED) {

                    ActivityCompat.requestPermissions(
                            this,
                            new String[]{Manifest.permission.POST_NOTIFICATIONS},
                            REQ_NOTIF
                    );
                }
            }
        } catch (Exception ignored) {
            // אם האמולטור "משתגע" – לא מפילים את האפליקציה על זה
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}
