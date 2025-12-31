package com.nadav.easybudget.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import com.google.android.material.button.MaterialButton;
import com.nadav.easybudget.R;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class mainhomepage extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_mainhomepage);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        requestNotificationPermission();

        // כפתורים
        MaterialButton btnAddExpense = findViewById(R.id.btnAddExpense);
        MaterialButton btnAddIncome = findViewById(R.id.btnAddIncome);
        MaterialButton btnMabat = findViewById(R.id.btnMabatAl);
        MaterialButton btnBack = findViewById(R.id.btnBackToMain);

        btnAddExpense.setOnClickListener(v ->
                startActivity(new Intent(this, add_expense.class)));

        btnAddIncome.setOnClickListener(v ->
                startActivity(new Intent(this, add_income.class)));

        btnMabat.setOnClickListener(v ->
                startActivity(new Intent(mainhomepage.this, mabat_al.class))
        );


        btnBack.setOnClickListener(v ->
                startActivity(new Intent(this, MainActivity.class)));
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        101
                );
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}
