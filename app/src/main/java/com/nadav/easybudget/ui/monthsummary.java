package com.nadav.easybudget.ui;

import android.os.Bundle;
import android.content.SharedPreferences;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.PieChart;
import android.content.Intent;

import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;

import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.CategoryTotalsAdapter;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class monthsummary extends AppCompatActivity {

    private enum Filter { MONTH, WEEK, ALL }

    private MaterialToolbar toolbar;

    private TextView tvPeriodTitle;
    private TextView tvIncomeTotal, tvExpenseTotal, tvNetTotal;

    private Chip chipMonth, chipWeek, chipAll;

    private PieChart pieIncomeVsExpense;

    private RecyclerView rvExpenseCategories, rvIncomeSources;
    private CategoryTotalsAdapter expenseAdapter, incomeAdapter;

    private SharedPreferences prefs;

    private Filter currentFilter = Filter.MONTH;

    private List<Expense> allExpenses = new ArrayList<>();
    private List<Income>  allIncomes  = new ArrayList<>();

    private boolean expensesLoaded = false;
    private boolean incomesLoaded  = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_monthsummary);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        bindViews();
        setupToolbar();
        setupRecyclers();
        setupPieBase();
        setupFilters();

        loadFromDb();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadFromDb();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);

        tvPeriodTitle = findViewById(R.id.tvPeriodTitle);
        tvIncomeTotal = findViewById(R.id.tvIncomeTotal);
        tvExpenseTotal = findViewById(R.id.tvExpenseTotal);
        tvNetTotal = findViewById(R.id.tvNetTotal);

        chipMonth = findViewById(R.id.chipMonth);
        chipWeek  = findViewById(R.id.chipWeek);
        chipAll   = findViewById(R.id.chipAll);

        pieIncomeVsExpense = findViewById(R.id.pieIncomeVsExpense);

        rvExpenseCategories = findViewById(R.id.rvExpenseCategories);
        rvIncomeSources = findViewById(R.id.rvIncomeSources);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> {
            Intent i = new Intent(monthsummary.this, mabat_al.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
    }


    private void setupRecyclers() {
        expenseAdapter = new CategoryTotalsAdapter();
        rvExpenseCategories.setLayoutManager(new LinearLayoutManager(this));
        rvExpenseCategories.setAdapter(expenseAdapter);
        rvExpenseCategories.setNestedScrollingEnabled(false);

        incomeAdapter = new CategoryTotalsAdapter();
        rvIncomeSources.setLayoutManager(new LinearLayoutManager(this));
        rvIncomeSources.setAdapter(incomeAdapter);
        rvIncomeSources.setNestedScrollingEnabled(false);
    }

    private void setupPieBase() {
        pieIncomeVsExpense.setUsePercentValues(true);
        pieIncomeVsExpense.getDescription().setEnabled(false);
        pieIncomeVsExpense.setDrawHoleEnabled(true);
        pieIncomeVsExpense.setHoleRadius(62f);
        pieIncomeVsExpense.setTransparentCircleRadius(68f);
        pieIncomeVsExpense.setEntryLabelTextSize(12f);
        pieIncomeVsExpense.setCenterText("סה״כ");
        pieIncomeVsExpense.setCenterTextSize(14f);

        Legend legend = pieIncomeVsExpense.getLegend();
        legend.setEnabled(true);
        legend.setWordWrapEnabled(true);
        legend.setDrawInside(false);
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        legend.setOrientation(Legend.LegendOrientation.HORIZONTAL);

        pieIncomeVsExpense.setExtraOffsets(12f, 12f, 12f, 28f);
    }

    private void setupFilters() {
        chipMonth.setOnClickListener(v -> {
            currentFilter = Filter.MONTH;
            renderIfReady();
        });

        chipWeek.setOnClickListener(v -> {
            currentFilter = Filter.WEEK;
            renderIfReady();
        });

        chipAll.setOnClickListener(v -> {
            currentFilter = Filter.ALL;
            renderIfReady();
        });
    }

    // ==========================================================
    // DB LOAD
    // ==========================================================
    private void loadFromDb() {
        String uid = getUid();
        if (uid == null) {
            Snackbar.make(pieIncomeVsExpense, "שגיאה: משתמש לא מחובר", Snackbar.LENGTH_LONG).show();
            return;
        }

        expensesLoaded = false;
        incomesLoaded  = false;

        DatabaseService.getInstance().getExpenseList(uid, new DatabaseService.DatabaseCallback<List<Expense>>() {
            @Override
            public void onCompleted(List<Expense> list) {
                allExpenses = (list == null) ? new ArrayList<>() : list;
                expensesLoaded = true;
                renderIfReady();
            }

            @Override
            public void onFailed(Exception e) {
                expensesLoaded = true;
                Snackbar.make(pieIncomeVsExpense, "שגיאה בטעינת הוצאות: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                renderIfReady();
            }
        });

        DatabaseService.getInstance().getIncomeList(uid, new DatabaseService.DatabaseCallback<List<Income>>() {
            @Override
            public void onCompleted(List<Income> list) {
                allIncomes = (list == null) ? new ArrayList<>() : list;
                incomesLoaded = true;
                renderIfReady();
            }

            @Override
            public void onFailed(Exception e) {
                incomesLoaded = true;
                Snackbar.make(pieIncomeVsExpense, "שגיאה בטעינת הכנסות: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                renderIfReady();
            }
        });
    }

    private String getUid() {
        String uid = prefs.getString("uid", null);
        if (uid != null) return uid;
        return FirebaseAuth.getInstance().getUid();
    }

    private void renderIfReady() {
        if (!expensesLoaded || !incomesLoaded) return;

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

        List<Expense> filteredExpenses = new ArrayList<>();
        for (Expense e : allExpenses) {
            if (e == null) continue;
            if (e.getDate() >= from) filteredExpenses.add(e);
        }

        List<Income> filteredIncomes = new ArrayList<>();
        for (Income i : allIncomes) {
            if (i == null) continue;
            if (i.getDate() >= from) filteredIncomes.add(i);
        }

        renderAll(filteredExpenses, filteredIncomes);
    }

    // ==========================================================
    // RENDER
    // ==========================================================
    private void renderAll(List<Expense> expenses, List<Income> incomes) {

        double totalExpense = sumExpenses(expenses);
        double totalIncome  = sumIncomes(incomes);
        double net          = totalIncome - totalExpense;

        tvIncomeTotal.setText("הכנסות: ₪" + trim2(totalIncome));
        tvExpenseTotal.setText("הוצאות: ₪" + trim2(totalExpense));
        tvNetTotal.setText("יתרה: ₪" + trim2(net));

        renderPieIncomeVsExpense(totalIncome, totalExpense);

        renderExpenseCategories(expenses);
        renderIncomeSources(incomes);
    }

    private double sumExpenses(List<Expense> expenses) {
        double t = 0;
        for (Expense e : expenses) {
            if (e == null) continue;
            double a = e.getAmount();
            if (a < 0) a = Math.abs(a);
            t += a;
        }
        return t;
    }

    private double sumIncomes(List<Income> incomes) {
        double t = 0;
        for (Income i : incomes) {
            if (i == null) continue;
            double a = i.getAmount();
            if (a < 0) a = Math.abs(a);
            t += a;
        }
        return t;
    }

    private void renderPieIncomeVsExpense(double income, double expense) {
        List<PieEntry> entries = new ArrayList<>();
        if (income > 0)  entries.add(new PieEntry((float) income, "הכנסות"));
        if (expense > 0) entries.add(new PieEntry((float) expense, "הוצאות"));

        PieDataSet set = new PieDataSet(entries, "");
        set.setSliceSpace(2f);
        set.setSelectionShift(8f);
        set.setColors(ColorTemplate.MATERIAL_COLORS);

        PieData data = new PieData(set);
        data.setValueFormatter(new PercentFormatter(pieIncomeVsExpense));
        data.setValueTextSize(12f);

        pieIncomeVsExpense.setData(data);
        pieIncomeVsExpense.invalidate();
        pieIncomeVsExpense.animateY(650);
    }

    private void renderExpenseCategories(List<Expense> expenses) {
        HashMap<String, Double> byCat = new HashMap<>();
        double total = 0;

        for (Expense e : expenses) {
            String cat = e.getCategory();
            if (cat == null || cat.trim().isEmpty()) cat = "אחר";

            double amount = e.getAmount();
            if (amount < 0) amount = Math.abs(amount);

            total += amount;
            byCat.put(cat, byCat.getOrDefault(cat, 0.0) + amount);
        }

        List<CategoryTotalsAdapter.CategoryRow> rows = new ArrayList<>();
        for (String cat : byCat.keySet()) {
            double sum = byCat.get(cat);
            int percent = total == 0 ? 0 : (int) Math.round((sum / total) * 100);
            rows.add(new CategoryTotalsAdapter.CategoryRow(cat, sum, percent));
        }

        Collections.sort(rows, (a, b) -> Double.compare(b.amount, a.amount));
        expenseAdapter.setRows(rows);
    }

    private void renderIncomeSources(List<Income> incomes) {
        HashMap<String, Double> bySource = new HashMap<>();
        double total = 0;

        for (Income i : incomes) {
            String src = i.getSource();
            if (src == null || src.trim().isEmpty()) src = "אחר";

            double amount = i.getAmount();
            if (amount < 0) amount = Math.abs(amount);

            total += amount;
            bySource.put(src, bySource.getOrDefault(src, 0.0) + amount);
        }

        List<CategoryTotalsAdapter.CategoryRow> rows = new ArrayList<>();
        for (String src : bySource.keySet()) {
            double sum = bySource.get(src);
            int percent = total == 0 ? 0 : (int) Math.round((sum / total) * 100);
            rows.add(new CategoryTotalsAdapter.CategoryRow(src, sum, percent));
        }

        Collections.sort(rows, (a, b) -> Double.compare(b.amount, a.amount));
        incomeAdapter.setRows(rows);
    }

    private String trim2(double v) {
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }
}
