package com.nadav.easybudget.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;

import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.CategoryTotalsAdapter;
import com.nadav.easybudget.ui.viewmodel.ExpensesViewModel;

import java.util.ArrayList;
import java.util.List;

public class viewexpenses extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private TextView tvPeriodTitle, tvTotalExpenses;

    private Chip chipMonth, chipWeek, chipAll;

    private PieChart pieChart;
    private View cardChart;

    private RecyclerView rvCategories;
    private CategoryTotalsAdapter adapter;

    private ExtendedFloatingActionButton fabAddExpense;

    private LinearProgressIndicator progressTop;
    private LinearLayout skeleton;
    private LinearLayout emptyState;
    private MaterialButton btnEmptyAdd;

    private SharedPreferences prefs;

    private ExpensesViewModel vm;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_viewexpenses);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        bindViews();
        setupToolbar();
        setupRecycler();
        setupChartBase();
        setupFilters();

        vm = new ViewModelProvider(this).get(ExpensesViewModel.class);

        fabAddExpense.setOnClickListener(v ->
                startActivity(new Intent(viewexpenses.this, add_expense.class))
        );

        btnEmptyAdd.setOnClickListener(v ->
                startActivity(new Intent(viewexpenses.this, add_expense.class))
        );

        observeVm();

        String uid = getUid();
        if (uid == null) {
            Snackbar.make(pieChart, "שגיאה: משתמש לא מחובר", Snackbar.LENGTH_LONG).show();
            return;
        }

        vm.init(uid);
        vm.refresh(); // טעינה ראשונית
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (vm != null) vm.refresh(); // רענון אחרי הוספה/מחיקה
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);
        tvPeriodTitle = findViewById(R.id.tvPeriodTitle);
        tvTotalExpenses = findViewById(R.id.tvTotalExpenses);

        chipMonth = findViewById(R.id.chipMonth);
        chipWeek = findViewById(R.id.chipWeek);
        chipAll = findViewById(R.id.chipAll);

        pieChart = findViewById(R.id.pieChart);
        cardChart = findViewById(R.id.cardChart);

        rvCategories = findViewById(R.id.rvCategories);
        fabAddExpense = findViewById(R.id.fabAddExpense);

        progressTop = findViewById(R.id.progressTop);
        skeleton = findViewById(R.id.skeleton);
        emptyState = findViewById(R.id.emptyState);
        btnEmptyAdd = findViewById(R.id.btnEmptyAdd);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> onBackPressed());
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
        pieChart.setCenterText("הוצאות");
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
        chipMonth.setOnClickListener(v -> vm.setFilter(ExpensesViewModel.Filter.MONTH));
        chipWeek.setOnClickListener(v -> vm.setFilter(ExpensesViewModel.Filter.WEEK));
        chipAll.setOnClickListener(v -> vm.setFilter(ExpensesViewModel.Filter.ALL));
    }

    private void observeVm() {
        vm.getUiState().observe(this, state -> {
            if (state == null) return;

            // Loading UI
            progressTop.setVisibility(state.loading ? View.VISIBLE : View.GONE);
            skeleton.setVisibility(state.loading ? View.VISIBLE : View.GONE);

            // Titles + total
            tvPeriodTitle.setText(state.periodTitle);
            tvTotalExpenses.setText("₪" + trim2(state.total));

            // Empty state
            boolean isEmpty = !state.loading && (state.rows == null || state.rows.isEmpty());
            emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);

            // Chart + list visibility
            rvCategories.setVisibility(isEmpty || state.loading ? View.GONE : View.VISIBLE);
            cardChart.setVisibility(isEmpty || state.loading ? View.GONE : View.VISIBLE);

            // Data
            if (!state.loading && !isEmpty) {
                adapter.setRows(state.rows);
                renderPieFromRows(state.rows);
            } else {
                pieChart.clear();
                pieChart.invalidate();
                adapter.setRows(new ArrayList<>());
            }

            // Error
            if (state.errorMessage != null && !state.errorMessage.trim().isEmpty()) {
                Snackbar.make(pieChart, state.errorMessage, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void renderPieFromRows(List<CategoryTotalsAdapter.CategoryRow> rows) {
        List<PieEntry> entries = new ArrayList<>();
        for (CategoryTotalsAdapter.CategoryRow r : rows) {
            if (r.amount > 0) entries.add(new PieEntry((float) r.amount, r.category));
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

    private String getUid() {
        String uid = prefs.getString("uid", null);
        if (uid != null) return uid;
        return FirebaseAuth.getInstance().getUid();
    }

    private String trim2(double v) {
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }
}
