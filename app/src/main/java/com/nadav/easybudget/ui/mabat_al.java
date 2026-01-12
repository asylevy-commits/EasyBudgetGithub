package com.nadav.easybudget.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.nadav.easybudget.R;

public class mabat_al extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_mabat_al);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        View btnExpenses = findViewById(R.id.btnExpenses);
        View btnIncomes  = findViewById(R.id.btnIncomes);
        View btnAlerts   = findViewById(R.id.btnAlerts);
        View btnMonthly  = findViewById(R.id.btnMonthly);
        View btnGoals    = findViewById(R.id.btnGoals);

        btnExpenses.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, viewexpenses.class))
        );

        btnIncomes.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, viewincomes.class))
        );

        btnMonthly.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, monthsummary.class))
        );

        btnGoals.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, goals.class))
        );

        // ✅ זה המעבר להתראות
        btnAlerts.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, alerts.class))
        );
    }
}
