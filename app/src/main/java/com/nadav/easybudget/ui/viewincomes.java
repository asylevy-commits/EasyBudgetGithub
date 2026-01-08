package com.nadav.easybudget.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import android.content.Intent;

import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;

import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.CategoryTotalsAdapter;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class viewincomes extends AppCompatActivity {

    private enum Filter { MONTH, WEEK, ALL }

    private MaterialToolbar toolbar;
    private TextView tvPeriodTitle, tvTotalExpenses;
    private Chip chipMonth, chipWeek, chipAll;
    private PieChart pieChart;
    private RecyclerView rvCategories;
    private ExtendedFloatingActionButton fabAddIncome;

    private CategoryTotalsAdapter adapter;

    private SharedPreferences prefs;
    private Filter currentFilter = Filter.MONTH;

    private List<Income> allIncomes = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {


        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_viewincomes);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        bindViews();
        setupToolbar();
        setupRecycler();
        setupChartBase();
        setupFilters();

        fabAddIncome.setOnClickListener(v ->
                startActivity(new Intent(viewincomes.this, add_income.class))
        );

        loadIncomesFromDb();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadIncomesFromDb();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);
        tvPeriodTitle = findViewById(R.id.tvPeriodTitle);
        tvTotalExpenses = findViewById(R.id.tvTotalExpenses);

        chipMonth = findViewById(R.id.chipMonth);
        chipWeek = findViewById(R.id.chipWeek);
        chipAll = findViewById(R.id.chipAll);

        pieChart = findViewById(R.id.pieChart);
        rvCategories = findViewById(R.id.rvCategories);
        fabAddIncome = findViewById(R.id.fabAddIncome);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> {
            Intent i = new Intent(viewincomes.this, mabat_al.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
    }


    private void setupRecycler() {
        adapter = new CategoryTotalsAdapter();
        rvCategories.setLayoutManager(new LinearLayoutManager(this));
        rvCategories.setAdapter(adapter);
        rvCategories.setNestedScrollingEnabled(false);
    }

    private void setupChartBase() {
        pieChart.setUsePercentValues(true);
        pieChart.getDescription().setEnabled(false);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleRadius(62f);
        pieChart.setTransparentCircleRadius(68f);
        pieChart.setEntryLabelTextSize(12f);
        pieChart.setCenterText("הכנסות");
        pieChart.setCenterTextSize(14f);

        Legend legend = pieChart.getLegend();
        legend.setEnabled(true);
        legend.setWordWrapEnabled(true);
        legend.setDrawInside(false);
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        legend.setOrientation(Legend.LegendOrientation.HORIZONTAL);

        pieChart.setExtraOffsets(12f, 12f, 12f, 28f);
    }

    private void setupFilters() {
        chipMonth.setOnClickListener(v -> {
            currentFilter = Filter.MONTH;
            renderByFilter();
        });

        chipWeek.setOnClickListener(v -> {
            currentFilter = Filter.WEEK;
            renderByFilter();
        });

        chipAll.setOnClickListener(v -> {
            currentFilter = Filter.ALL;
            renderByFilter();
        });
    }

    // ==========================================================
    // DB LOAD
    // ==========================================================
    private void loadIncomesFromDb() {
        String uid = getUid();
        if (uid == null) {
            Snackbar.make(pieChart, "שגיאה: משתמש לא מחובר", Snackbar.LENGTH_LONG).show();
            return;
        }

        DatabaseService.getInstance().getIncomeList(uid, new DatabaseService.DatabaseCallback<List<Income>>() {
            @Override
            public void onCompleted(List<Income> list) {
                allIncomes = (list == null) ? new ArrayList<>() : list;
                renderByFilter();
            }

            @Override
            public void onFailed(Exception e) {
                Snackbar.make(pieChart, "שגיאה בטעינת הכנסות: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private String getUid() {
        String uid = prefs.getString("uid", null);
        if (uid != null) return uid;
        return FirebaseAuth.getInstance().getUid();
    }

    // ==========================================================
    // RENDER LOGIC
    // ==========================================================
    private void renderByFilter() {
        long now = System.currentTimeMillis();

        long from;
        if (currentFilter == Filter.WEEK) {
            from = now - (7L * 24 * 60 * 60 * 1000);
            tvPeriodTitle.setText("סיכום השבוע");
        } else if (currentFilter == Filter.MONTH) {
            from = now - (30L * 24 * 60 * 60 * 1000);
            tvPeriodTitle.setText("סיכום החודש");
        } else {
            from = 0L;
            tvPeriodTitle.setText("סיכום כל הזמנים");
        }

        List<Income> filtered = new ArrayList<>();
        for (Income i : allIncomes) {
            if (i == null) continue;
            if (i.getDate() >= from) filtered.add(i);
        }

        renderCategoryTotals(filtered);
    }

    private void renderCategoryTotals(List<Income> incomes) {
        HashMap<String, Double> byCategory = new HashMap<>();
        double total = 0;

        for (Income i : incomes) {
            if (i == null) continue;

            String cat = i.getSource();
            if (cat == null || cat.trim().isEmpty()) cat = "אחר";

            double amount = i.getAmount();
            if (amount < 0) amount = Math.abs(amount);

            total += amount;
            byCategory.put(cat, byCategory.getOrDefault(cat, 0.0) + amount);
        }

        List<CategoryTotalsAdapter.CategoryRow> rows = new ArrayList<>();
        for (String cat : byCategory.keySet()) {
            double sum = byCategory.get(cat);
            int percent = total == 0 ? 0 : (int) Math.round((sum / total) * 100);
            rows.add(new CategoryTotalsAdapter.CategoryRow(cat, sum, percent));
        }

        Collections.sort(rows, (a, b) -> Double.compare(b.amount, a.amount));

        adapter.setRows(rows);
        tvTotalExpenses.setText("₪" + trim2(total));

        List<PieEntry> entries = new ArrayList<>();
        for (CategoryTotalsAdapter.CategoryRow r : rows) {
            if (r.amount > 0)
                entries.add(new PieEntry((float) r.amount, r.category));
        }

        PieDataSet set = new PieDataSet(entries, "");
        set.setSliceSpace(2f);
        set.setSelectionShift(8f);
        set.setColors(ColorTemplate.MATERIAL_COLORS);

        PieData data = new PieData(set);
        data.setValueFormatter(new PercentFormatter(pieChart));
        data.setValueTextSize(12f);

        pieChart.setData(data);
        pieChart.invalidate();
        pieChart.animateY(650);
    }


    private String trim2(double v) {
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }
}
