package com.nadav.easybudget.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.HomeButtonsAdapter;

import java.util.ArrayList;
import java.util.List;

public class niol extends AppCompatActivity {

    private MaterialButton gotomabatalbtn;

    private static final String KEY_ALERTS      = "alerts";
    private static final String KEY_MONTHLY     = "monthly";
    private static final String KEY_INCOMES     = "incomes";
    private static final String KEY_EXPENSES    = "expenses";
    private static final String KEY_HISTORY     = "history";
    private static final String KEY_GOALS       = "goals";
    private static final String KEY_EXPORT_PDF  = "export_pdf";
    private static final String KEY_CATEGORIES  = "categories";
    private static final String KEY_SETTINGS    = "settings";
    private static final String KEY_FAMILY      = "family";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_niol);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // ✅ כפתור חזרה למבט על
        gotomabatalbtn = findViewById(R.id.btnBackToMabat);
        gotomabatalbtn.setOnClickListener(v -> {
            Intent intent = new Intent(niol.this, mabat_al.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        RecyclerView rvHome = findViewById(R.id.rvHome);

        GridLayoutManager gm = new GridLayoutManager(this, 2);
        rvHome.setLayoutManager(gm);
        rvHome.setHasFixedSize(true);

        HomeButtonsAdapter adapter = new HomeButtonsAdapter(item -> handleHomeClick(item.key));
        rvHome.setAdapter(adapter);

        adapter.setItems(buildHomeButtons());
    }

    private List<HomeButtonsAdapter.HomeButton> buildHomeButtons() {
        List<HomeButtonsAdapter.HomeButton> list = new ArrayList<>();

        // אותם צבעים בדיוק כמו במבט על שלך
        int green  = Color.parseColor("#34C759");
        int blue   = Color.parseColor("#3B82F6");
        int pink   = Color.parseColor("#EC4899");
        int orange = Color.parseColor("#F59E0B");
        int red    = Color.parseColor("#EF4444");
        int purple = Color.parseColor("#6366F1");
        int teal   = Color.parseColor("#14B8A6");
        int gray   = Color.parseColor("#9CA3AF");

        list.add(new HomeButtonsAdapter.HomeButton(KEY_ALERTS,     "התראות",       R.drawable.ic_notifications, green));
        list.add(new HomeButtonsAdapter.HomeButton(KEY_MONTHLY,    "סיכום תקופתי", R.drawable.ic_bar_chart,    blue));

        list.add(new HomeButtonsAdapter.HomeButton(KEY_INCOMES,    "הכנסות",       R.drawable.ic_payments,     orange));
        list.add(new HomeButtonsAdapter.HomeButton(KEY_EXPENSES,   "הוצאות",       R.drawable.ic_wallet,       pink));

        list.add(new HomeButtonsAdapter.HomeButton(KEY_HISTORY,    "היסטוריה",     R.drawable.ic_history,      orange));
        list.add(new HomeButtonsAdapter.HomeButton(KEY_GOALS,      "יעדים",        R.drawable.ic_target,       red));

        list.add(new HomeButtonsAdapter.HomeButton(KEY_EXPORT_PDF, "יצוא לקובץ",   R.drawable.ic_download,     teal));
        list.add(new HomeButtonsAdapter.HomeButton(KEY_CATEGORIES, "קטגוריות",     R.drawable.ic_category,     purple));

        list.add(new HomeButtonsAdapter.HomeButton(KEY_SETTINGS,   "הגדרות",       R.drawable.ic_settings,     gray));

        int familyColor = Color.parseColor("#4F46E5");
        list.add(new HomeButtonsAdapter.HomeButton(KEY_FAMILY,     "מצב משפחה",    R.drawable.ic_user,         familyColor));

        return list;
    }

    private void handleHomeClick(String key) {
        Intent i;

        switch (key) {
            case KEY_EXPENSES:
                i = new Intent(this, viewexpenses.class);
                break;

            case KEY_INCOMES:
                i = new Intent(this, viewincomes.class);
                break;

            case KEY_MONTHLY:
                i = new Intent(this, periodsummary.class);
                break;

            case KEY_GOALS:
                i = new Intent(this, goals.class);
                break;

            case KEY_ALERTS:
                i = new Intent(this, alerts.class);
                break;

            case KEY_HISTORY:
                i = new Intent(this, transactions.class);
                break;

            case KEY_CATEGORIES:
                i = new Intent(this, categories.class);
                break;

            case KEY_EXPORT_PDF:
                i = new Intent(this, pdf.class);
                break;

            case KEY_SETTINGS:
                i = new Intent(this, settings.class);
                break;

            case KEY_FAMILY:
                i = new Intent(this, FamilyHomeActivity.class);
                break;

            default:
                return;
        }

        startActivity(i);
    }
}