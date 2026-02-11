package com.nadav.easybudget.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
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
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.CategoryTotalsAdapter;
import com.nadav.easybudget.adapters.TransactionAdapter;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.model.TransactionItem;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public class periodsummary extends AppCompatActivity {

    // UI
    private MaterialToolbar toolbar;
    private TextView tvPeriodTitle, tvIncomeTotal, tvExpenseTotal, tvNetTotal, tvEmptyState;

    private Slider sliderMonth;
    private MaterialButton btnPickRange;

    private PieChart pieIncomeVsExpense;
    private View cardPie;

    private RecyclerView rvExpenseCategories, rvIncomeSources, rvTransactions;
    private CategoryTotalsAdapter expenseAdapter, incomeAdapter;
    private TransactionAdapter transactionAdapter;

    // Sections
    private View sectionExpenseSummary, sectionIncomeSummary, sectionTransactions;

    // Filters
    private ChipGroup chipModeGroup;
    private Chip chipModeText, chipModeCategory;

    private MaterialButtonToggleGroup toggleScope;
    private MaterialButton btnScopeAll, btnScopeExpenses, btnScopeIncomes;

    private TextInputLayout tilSearch;
    private TextInputEditText etSearch;
    private MaterialButton btnSearch;

    private HorizontalScrollView scrollCategory;
    private ChipGroup chipCategories;

    private SharedPreferences prefs;

    // Data
    private final List<Expense> periodExpenses = new ArrayList<>();
    private final List<Income> periodIncomes = new ArrayList<>();

    private boolean expensesLoaded = false;
    private boolean incomesLoaded = false;

    private int selectedMonthIndex = 0;
    private int currentYear;

    private Long customFrom = null;
    private Long customTo = null;

    private enum SearchMode { TEXT, CATEGORY }
    private enum Scope { ALL, EXPENSES, INCOMES }

    private SearchMode searchMode = SearchMode.TEXT;
    private Scope scope = Scope.ALL;

    private String searchQuery = "";
    private String selectedCategory = "הכל";

    // קטגוריות ברירת מחדל (כמו בעמוד add_expense שלך)
    private static final List<String> DEFAULT_EXPENSE_CATEGORIES = Arrays.asList(
            "מזון", "סופרמרקט", "מסעדות", "קפה",
            "דלק", "רכב", "ביטוח", "תחבורה ציבורית",
            "ביגוד", "הנעלה", "קוסמטיקה",
            "שכירות", "חשמל", "מים", "ארנונה",
            "אינטרנט", "טלפון",
            "חיות מחמד", "בילויים", "מתנות",
            "כושר", "בריאות", "תרופות",
            "לימודים", "נסיעות", "טיסה", "מלון",
            "ריהוט", "תיקונים", "ילדים", "אחר"
    );

    private static final String[] HEB_MONTHS = new String[]{
            "ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני",
            "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.periodsummary);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        currentYear = Calendar.getInstance().get(Calendar.YEAR);
        selectedMonthIndex = Calendar.getInstance().get(Calendar.MONTH);

        bindViews();
        setupToolbar();
        setupRecyclers();
        setupPieBase();
        setupMonthSlider();
        setupRangePicker();
        setupFiltersAndSearch();

        updatePeriodTitle();
        loadForSelectedPeriod();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadForSelectedPeriod();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);

        tvPeriodTitle = findViewById(R.id.tvPeriodTitle);
        tvIncomeTotal = findViewById(R.id.tvIncomeTotal);
        tvExpenseTotal = findViewById(R.id.tvExpenseTotal);
        tvNetTotal = findViewById(R.id.tvNetTotal);
        tvEmptyState = findViewById(R.id.tvEmptyState);

        sliderMonth = findViewById(R.id.sliderMonth);
        btnPickRange = findViewById(R.id.btnPickRange);

        cardPie = findViewById(R.id.cardPie);
        pieIncomeVsExpense = findViewById(R.id.pieIncomeVsExpense);

        rvExpenseCategories = findViewById(R.id.rvExpenseCategories);
        rvIncomeSources = findViewById(R.id.rvIncomeSources);
        rvTransactions = findViewById(R.id.rvTransactions);

        sectionExpenseSummary = findViewById(R.id.sectionExpenseSummary);
        sectionIncomeSummary = findViewById(R.id.sectionIncomeSummary);
        sectionTransactions = findViewById(R.id.sectionTransactions);

        chipModeGroup = findViewById(R.id.chipModeGroup);
        chipModeText = findViewById(R.id.chipModeText);
        chipModeCategory = findViewById(R.id.chipModeCategory);

        toggleScope = findViewById(R.id.toggleScope);
        btnScopeAll = findViewById(R.id.btnScopeAll);
        btnScopeExpenses = findViewById(R.id.btnScopeExpenses);
        btnScopeIncomes = findViewById(R.id.btnScopeIncomes);

        tilSearch = findViewById(R.id.tilSearch);
        etSearch = findViewById(R.id.etSearch);
        btnSearch = findViewById(R.id.btnSearch);

        scrollCategory = findViewById(R.id.scrollCategory);
        chipCategories = findViewById(R.id.chipCategories);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> {
            Intent i = new Intent(periodsummary.this, mabat_al.class);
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

        transactionAdapter = new TransactionAdapter(); // משתמש ב-itemtransaction אצלך
        rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        rvTransactions.setAdapter(transactionAdapter);
        rvTransactions.setNestedScrollingEnabled(false);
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

    private void setupMonthSlider() {
        sliderMonth.setValue(selectedMonthIndex);
        sliderMonth.setLabelFormatter(value -> {
            int idx = (int) value;
            return (idx >= 0 && idx <= 11) ? HEB_MONTHS[idx] : "";
        });

        sliderMonth.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            selectedMonthIndex = (int) value;
            customFrom = null;
            customTo = null;
            updatePeriodTitle();
            loadForSelectedPeriod();
        });
    }

    private void setupRangePicker() {
        btnPickRange.setOnClickListener(v -> {
            MaterialDatePicker.Builder<androidx.core.util.Pair<Long, Long>> builder =
                    MaterialDatePicker.Builder.dateRangePicker();

            builder.setTitleText("בחר טווח תאריכים");
            MaterialDatePicker<androidx.core.util.Pair<Long, Long>> picker = builder.build();

            picker.addOnPositiveButtonClickListener(selection -> {
                if (selection == null) return;
                customFrom = selection.first;
                customTo = selection.second;
                if (customTo != null) customTo = customTo + (24L * 60 * 60 * 1000 - 1);

                updatePeriodTitle();
                loadForSelectedPeriod();
            });

            picker.show(getSupportFragmentManager(), "rangePicker");
        });
    }

    private void setupFiltersAndSearch() {

        chipModeGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            searchMode = (id == R.id.chipModeCategory) ? SearchMode.CATEGORY : SearchMode.TEXT;
            applyModeVisibility();
            rebuildCategoryChips(); // כדי שייראה נכון ישר
            renderFromCurrentData();
        });

        toggleScope.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;

            if (checkedId == R.id.btnScopeAll) scope = Scope.ALL;
            else if (checkedId == R.id.btnScopeExpenses) scope = Scope.EXPENSES;
            else if (checkedId == R.id.btnScopeIncomes) scope = Scope.INCOMES;

            rebuildCategoryChips();
            renderFromCurrentData();
        });

        // הכפתור "חפש" מפעיל חיפוש אמיתי
        btnSearch.setOnClickListener(v -> {
            searchQuery = (etSearch.getText() == null) ? "" : etSearch.getText().toString().trim();
            renderFromCurrentData();
        });

        // אם מוחקים את הטקסט -> מאפס חיפוש ומציג הכל
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (s == null || s.toString().trim().isEmpty()) {
                    searchQuery = "";
                    renderFromCurrentData();
                }
            }
        });

        // Enter/Search במקלדת = חפש
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                searchQuery = (etSearch.getText() == null) ? "" : etSearch.getText().toString().trim();
                renderFromCurrentData();
                return true;
            }
            return false;
        });

        applyModeVisibility();
        rebuildCategoryChips();
    }

    private void applyModeVisibility() {
        if (searchMode == SearchMode.TEXT) {
            tilSearch.setVisibility(View.VISIBLE);
            btnSearch.setVisibility(View.VISIBLE);
            scrollCategory.setVisibility(View.GONE);
        } else {
            tilSearch.setVisibility(View.GONE);
            btnSearch.setVisibility(View.GONE);
            scrollCategory.setVisibility(View.VISIBLE);
        }
    }

    private void updatePeriodTitle() {
        if (customFrom != null && customTo != null) {
            tvPeriodTitle.setText("סיכום לפי טווח תאריכים");
        } else {
            tvPeriodTitle.setText(HEB_MONTHS[selectedMonthIndex] + " " + currentYear);
        }
    }

    // =========================
    // LOAD (NO INDEX)
    // =========================
    private void loadForSelectedPeriod() {
        String uid = getUid();
        if (uid == null) {
            showSnack("שגיאה: משתמש לא מחובר");
            return;
        }

        expensesLoaded = false;
        incomesLoaded = false;
        periodExpenses.clear();
        periodIncomes.clear();

        long from;
        long to;

        if (customFrom != null && customTo != null) {
            from = customFrom;
            to = customTo;
        } else {
            long[] range = getMonthRangeMillis(currentYear, selectedMonthIndex);
            from = range[0];
            to = range[1];
        }

        DatabaseService.getInstance().getExpenseListBetweenNoIndex(uid, from, to,
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> list) {
                        if (list != null) periodExpenses.addAll(list);
                        expensesLoaded = true;
                        afterLoadMaybeRender();
                    }
                    @Override
                    public void onFailed(Exception e) {
                        expensesLoaded = true;
                        showSnack("שגיאה בטעינת הוצאות: " + (e != null ? e.getMessage() : ""));
                        afterLoadMaybeRender();
                    }
                });

        DatabaseService.getInstance().getIncomeListBetweenNoIndex(uid, from, to,
                new DatabaseService.DatabaseCallback<List<Income>>() {
                    @Override
                    public void onCompleted(List<Income> list) {
                        if (list != null) periodIncomes.addAll(list);
                        incomesLoaded = true;
                        afterLoadMaybeRender();
                    }
                    @Override
                    public void onFailed(Exception e) {
                        incomesLoaded = true;
                        showSnack("שגיאה בטעינת הכנסות: " + (e != null ? e.getMessage() : ""));
                        afterLoadMaybeRender();
                    }
                });
    }

    private void afterLoadMaybeRender() {
        if (!expensesLoaded || !incomesLoaded) return;

        rebuildCategoryChips();
        renderFromCurrentData();
    }

    private String getUid() {
        String uid = prefs.getString("uid", null);
        if (uid != null) return uid;
        return FirebaseAuth.getInstance().getUid();
    }

    // =========================
    // CHIPS (BY SCOPE)
    // =========================
    private void rebuildCategoryChips() {
        if (chipCategories == null) return;

        // בונים סט לפי scope:
        HashSet<String> set = new HashSet<>();
        set.add("הכל");

        if (scope == Scope.ALL || scope == Scope.EXPENSES) {
            // ברירת מחדל מלאה להוצאות + מהדאטה בפועל
            set.addAll(DEFAULT_EXPENSE_CATEGORIES);
            for (Expense e : periodExpenses) {
                if (e == null) continue;
                set.add(safe(e.getCategory(), "אחר"));
            }
        }

        if (scope == Scope.ALL || scope == Scope.INCOMES) {
            // להכנסות אין “קטגוריות קבועות” אצלך, אז נבנה ממקורות בפועל
            for (Income i : periodIncomes) {
                if (i == null) continue;
                set.add(safe(i.getSource(), "אחר"));
            }
        }

        List<String> sorted = new ArrayList<>(set);
        Collections.sort(sorted, (a, b) -> a.compareToIgnoreCase(b));

        // "הכל" תמיד ראשון
        sorted.remove("הכל");
        sorted.add(0, "הכל");

        chipCategories.removeAllViews();

        boolean foundSelected = false;
        for (String label : sorted) {
            Chip chip = new Chip(this);
            chip.setText(label);
            chip.setCheckable(true);

            if (label.equals(selectedCategory)) {
                chip.setChecked(true);
                foundSelected = true;
            }

            chip.setOnClickListener(v -> {
                selectedCategory = label;
                renderFromCurrentData();
            });

            chipCategories.addView(chip);
        }

        if (!foundSelected) {
            selectedCategory = "הכל";
            if (chipCategories.getChildCount() > 0) {
                ((Chip) chipCategories.getChildAt(0)).setChecked(true);
            }
        }
    }

    // =========================
    // RENDER
    // =========================
    private void renderFromCurrentData() {

        String q = (searchQuery == null) ? "" : searchQuery.toLowerCase(Locale.ROOT);
        String catPick = safe(selectedCategory, "הכל");

        List<Expense> filteredExpenses = new ArrayList<>();
        List<Income> filteredIncomes = new ArrayList<>();
        List<TransactionItem> transactions = new ArrayList<>();

        // EXPENSES
        if (scope == Scope.ALL || scope == Scope.EXPENSES) {
            for (Expense e : periodExpenses) {
                if (e == null) continue;

                String title = safe(e.getTitle(), "");
                String cat = safe(e.getCategory(), "אחר");

                boolean ok;
                if (searchMode == SearchMode.TEXT) {
                    ok = q.isEmpty()
                            || title.toLowerCase(Locale.ROOT).contains(q)
                            || cat.toLowerCase(Locale.ROOT).contains(q);
                } else {
                    ok = catPick.equals("הכל") || cat.equals(catPick);
                }

                if (ok) {
                    filteredExpenses.add(e);

                    TransactionItem t = new TransactionItem();
                    t.id = e.getId();
                    t.type = TransactionItem.TYPE_EXPENSE;
                    t.title = title.isEmpty() ? "הוצאה" : title;
                    t.category = cat;
                    t.amount = Math.abs(e.getAmount());
                    t.date = e.getDate();
                    transactions.add(t);
                }
            }
        }

        // INCOMES
        if (scope == Scope.ALL || scope == Scope.INCOMES) {
            for (Income i : periodIncomes) {
                if (i == null) continue;

                String src = safe(i.getSource(), "אחר");

                boolean ok;
                if (searchMode == SearchMode.TEXT) {
                    ok = q.isEmpty() || src.toLowerCase(Locale.ROOT).contains(q);
                } else {
                    ok = catPick.equals("הכל") || src.equals(catPick);
                }

                if (ok) {
                    filteredIncomes.add(i);

                    TransactionItem t = new TransactionItem();
                    t.id = i.getId();
                    t.type = TransactionItem.TYPE_INCOME;
                    t.title = src;
                    t.category = src;
                    t.amount = Math.abs(i.getAmount());
                    t.date = i.getDate();
                    transactions.add(t);
                }
            }
        }

        // sort tx by date desc
        transactions.sort((a, b) -> Long.compare(b.date, a.date));
        transactionAdapter.setItemsFromModel(transactions);

        // totals
        double totalExpense = sumExpenses(filteredExpenses);
        double totalIncome = sumIncomes(filteredIncomes);
        double net = totalIncome - totalExpense;

        tvIncomeTotal.setText("הכנסות: ₪" + trim2(totalIncome));
        tvExpenseTotal.setText("הוצאות: ₪" + trim2(totalExpense));
        tvNetTotal.setText("יתרה: ₪" + trim2(net));

        boolean hasAny = !transactions.isEmpty();

        tvEmptyState.setVisibility(hasAny ? View.GONE : View.VISIBLE);
        if (!hasAny) tvEmptyState.setText("אין נתונים לתקופה/פילטר שבחרת.");

        // Pie רק אם יש משהו
        cardPie.setVisibility(hasAny ? View.VISIBLE : View.GONE);
        if (hasAny) renderPieIncomeVsExpense(totalIncome, totalExpense);

        // סיכום הוצאות לפי קטגוריות רק אם יש הוצאות
        if (!filteredExpenses.isEmpty()) {
            sectionExpenseSummary.setVisibility(View.VISIBLE);
            renderExpenseCategories(filteredExpenses);
        } else {
            sectionExpenseSummary.setVisibility(View.GONE);
            expenseAdapter.setRows(new ArrayList<>());
        }

        // סיכום הכנסות לפי מקור רק אם יש הכנסות
        if (!filteredIncomes.isEmpty()) {
            sectionIncomeSummary.setVisibility(View.VISIBLE);
            renderIncomeSources(filteredIncomes);
        } else {
            sectionIncomeSummary.setVisibility(View.GONE);
            incomeAdapter.setRows(new ArrayList<>());
        }

        // פעולות רק אם יש
        sectionTransactions.setVisibility(hasAny ? View.VISIBLE : View.GONE);
    }

    private double sumExpenses(List<Expense> expenses) {
        double t = 0;
        for (Expense e : expenses) t += Math.abs(e.getAmount());
        return t;
    }

    private double sumIncomes(List<Income> incomes) {
        double t = 0;
        for (Income i : incomes) t += Math.abs(i.getAmount());
        return t;
    }

    private void renderPieIncomeVsExpense(double income, double expense) {
        if (income <= 0 && expense <= 0) {
            pieIncomeVsExpense.clear();
            pieIncomeVsExpense.setCenterText("אין נתונים");
            pieIncomeVsExpense.invalidate();
            return;
        }

        List<PieEntry> entries = new ArrayList<>();
        if (income > 0) entries.add(new PieEntry((float) income, "הכנסות"));
        if (expense > 0) entries.add(new PieEntry((float) expense, "הוצאות"));

        PieDataSet set = new PieDataSet(entries, "");
        set.setSliceSpace(2f);
        set.setSelectionShift(8f);
        set.setColors(ColorTemplate.MATERIAL_COLORS);

        PieData data = new PieData(set);
        data.setValueFormatter(new PercentFormatter(pieIncomeVsExpense));
        data.setValueTextSize(12f);

        pieIncomeVsExpense.setData(data);
        pieIncomeVsExpense.setCenterText("סה״כ");
        pieIncomeVsExpense.invalidate();
        pieIncomeVsExpense.animateY(650);
    }

    private void renderExpenseCategories(List<Expense> expenses) {
        HashMap<String, Double> byCat = new HashMap<>();
        double total = 0;

        for (Expense e : expenses) {
            String cat = safe(e.getCategory(), "אחר");
            double amount = Math.abs(e.getAmount());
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
            String src = safe(i.getSource(), "אחר");
            double amount = Math.abs(i.getAmount());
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

    private String safe(String s, String fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        return t.isEmpty() ? fallback : t;
    }

    private String trim2(double v) {
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }

    private long[] getMonthRangeMillis(int year, int monthIndex0) {
        Calendar c1 = Calendar.getInstance();
        c1.set(Calendar.YEAR, year);
        c1.set(Calendar.MONTH, monthIndex0);
        c1.set(Calendar.DAY_OF_MONTH, 1);
        c1.set(Calendar.HOUR_OF_DAY, 0);
        c1.set(Calendar.MINUTE, 0);
        c1.set(Calendar.SECOND, 0);
        c1.set(Calendar.MILLISECOND, 0);

        Calendar c2 = (Calendar) c1.clone();
        c2.add(Calendar.MONTH, 1);
        c2.add(Calendar.MILLISECOND, -1);

        return new long[]{c1.getTimeInMillis(), c2.getTimeInMillis()};
    }

    private void showSnack(String msg) {
        View anchor = (pieIncomeVsExpense != null) ? pieIncomeVsExpense : findViewById(android.R.id.content);
        Snackbar.make(anchor, msg, Snackbar.LENGTH_LONG).show();
    }
}
