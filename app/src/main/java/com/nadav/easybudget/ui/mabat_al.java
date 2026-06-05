package com.nadav.easybudget.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.CategoryRingsAdapter;
import com.nadav.easybudget.adapters.CategoryTotalsAdapter;
import com.nadav.easybudget.model.Category;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.services.DatabaseService;
import com.nadav.easybudget.util.DemoDataSeeder;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class mabat_al extends AppCompatActivity {

    // ─── Period constants ────────────────────────────────────────────────────
    private static final int PERIOD_WEEK  = 0;
    private static final int PERIOD_MONTH = 1;
    private static final int PERIOD_ALL   = 2;

    private int currentPeriod = PERIOD_MONTH;

    // ─── Views ───────────────────────────────────────────────────────────────
    private BottomNavigationView bottomNav;

    private TextView tvBalance;          // big balance number (incomes − expenses)
    private TextView tvBalanceCurrency;  // the ₪ symbol next to the balance
    private TextView tvBalanceSubtitle;  // period label ("מתחילת החודש" etc.)
    private TextView tvTotalIncome;      // income sub-total in bottom row
    private TextView tvTotalExpense;     // expense sub-total in bottom row
    private TextView tvGreeting;
    private TextView tvAvatar;
    private TextView tvDate;

    private RecyclerView         rvCategories;
    private TextView             tvEmptyCategories;
    private CategoryRingsAdapter categoryAdapter;

    // ─── State ───────────────────────────────────────────────────────────────
    /** Expense categories loaded from Firebase — the single source of truth. */
    private final List<Category> expenseCategories = new ArrayList<>();

    /**
     * Guards against a double-load on the very first resume that fires
     * immediately after onCreate (data is already being loaded there).
     */
    private boolean firstResumeAfterCreate = true;

    // ─────────────────────────────────────────────────────────────────────────
    // Lifecycle
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_mabat_al);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        tvBalance         = findViewById(R.id.tvBalance);
        tvBalanceCurrency = findViewById(R.id.tvBalanceCurrency);
        tvBalanceSubtitle = findViewById(R.id.tvBalanceSubtitle);
        tvTotalIncome     = findViewById(R.id.tvTotalIncome);
        tvTotalExpense    = findViewById(R.id.tvTotalExpense);
        tvGreeting        = findViewById(R.id.tvGreeting);
        tvAvatar          = findViewById(R.id.tvAvatar);
        tvDate            = findViewById(R.id.tvDate);
        rvCategories      = findViewById(R.id.rvCategories);
        tvEmptyCategories = findViewById(R.id.tvEmptyCategories);

        setupHeaderDate();
        loadUserHeader();
        setupControls();
        setupQuickActions();
        setupBottomNav();
        setupCategoryList();

        // Kick off data loading.
        // For diana6@gmail.com: seed demo data if needed, then migrate category
        // budgets for old records, then load. For everyone else: load directly.
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null
                && "diana6@gmail.com".equalsIgnoreCase(currentUser.getEmail())) {
            DemoDataSeeder.seedDemoDataIfNeeded(
                    currentUser.getUid(),
                    () -> DemoDataSeeder.migrateCategoryBudgets(
                            currentUser.getUid(),
                            this::loadCategoriesThenRefresh));
        } else {
            loadCategoriesThenRefresh();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Always restore the home tab highlight (fixes back-navigation deselect bug)
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }

        // Skip the first onResume — onCreate already queued the initial load.
        // On every subsequent resume (returning from categories, settings, etc.)
        // reload so any changes to categories are reflected immediately.
        if (firstResumeAfterCreate) {
            firstResumeAfterCreate = false;
            return;
        }
        loadCategoriesThenRefresh();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Header
    // ─────────────────────────────────────────────────────────────────────────

    private void setupHeaderDate() {
        try {
            Calendar cal = Calendar.getInstance();
            int day   = cal.get(Calendar.DAY_OF_MONTH);
            int month = cal.get(Calendar.MONTH);        // 0-based
            int dow   = cal.get(Calendar.DAY_OF_WEEK);  // 1 = Sun … 7 = Sat

            String[] hebrewDays = {
                "ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת"
            };
            String[] hebrewMonths = {
                "ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני",
                "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"
            };

            tvDate.setText("יום " + hebrewDays[dow - 1]
                    + ", " + day + " ב" + hebrewMonths[month]);
        } catch (Exception e) {
            tvDate.setText("");
        }
    }

    private void loadUserHeader() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            tvGreeting.setText("היי 👋");
            tvAvatar.setText("");
            return;
        }

        DatabaseService.getInstance().getUser(uid, new DatabaseService.DatabaseCallback<User>() {
            @Override
            public void onCompleted(User user) {
                String name = "";
                try {
                    name = (user != null && user.getFullName() != null)
                            ? user.getFullName().trim() : "";
                } catch (Exception ignored) {}
                if (name.isEmpty()) name = "משתמש";
                tvGreeting.setText("היי 👋, " + name);
                tvAvatar.setText(name.substring(0, 1));
            }
            @Override
            public void onFailed(Exception e) {
                tvGreeting.setText("היי 👋");
                tvAvatar.setText("");
            }
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Period toggle + header buttons
    // ─────────────────────────────────────────────────────────────────────────

    private void setupControls() {
        MaterialButtonToggleGroup toggle = findViewById(R.id.togglePeriod);
        toggle.check(R.id.btnMonth);
        currentPeriod = PERIOD_MONTH;
        updateSubtitleForPeriod();

        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if      (checkedId == R.id.btnWeek)  currentPeriod = PERIOD_WEEK;
            else if (checkedId == R.id.btnMonth) currentPeriod = PERIOD_MONTH;
            else                                 currentPeriod = PERIOD_ALL;
            updateSubtitleForPeriod();
            refreshData();
        });

        MaterialButton btnAi = findViewById(R.id.btnAiChat);
        btnAi.setOnClickListener(v -> { /* coming soon */ });

        MaterialButton btnFamily = findViewById(R.id.btnFamily);
        btnFamily.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, FamilyHomeActivity.class)));
    }

    private void updateSubtitleForPeriod() {
        if      (currentPeriod == PERIOD_WEEK)  tvBalanceSubtitle.setText("השבוע");
        else if (currentPeriod == PERIOD_MONTH) tvBalanceSubtitle.setText("מתחילת החודש");
        else                                    tvBalanceSubtitle.setText("כל הזמן");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Quick actions
    // ─────────────────────────────────────────────────────────────────────────

    private void setupQuickActions() {
        MaterialButton btnAddExpense = findViewById(R.id.btnAddExpense);
        MaterialButton btnAddIncome  = findViewById(R.id.btnAddIncome);

        btnAddExpense.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, add_expense.class)));
        btnAddIncome.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, add_income.class)));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Bottom navigation
    // ─────────────────────────────────────────────────────────────────────────

    private void setupBottomNav() {
        bottomNav = findViewById(R.id.bottomNav);

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home)       return true; // already here
            if (id == R.id.nav_manage) {
                startActivity(new Intent(mabat_al.this, niol.class));
                return true;
            }
            if (id == R.id.nav_categories) {
                startActivity(new Intent(mabat_al.this, categories.class));
                return true;
            }
            if (id == R.id.nav_profile) {
                startActivity(new Intent(mabat_al.this, settings.class));
                return true;
            }
            return false;
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Category RecyclerView
    // ─────────────────────────────────────────────────────────────────────────

    private void setupCategoryList() {
        categoryAdapter = new CategoryRingsAdapter();
        rvCategories.setLayoutManager(new LinearLayoutManager(this));
        rvCategories.setAdapter(categoryAdapter);
        rvCategories.setNestedScrollingEnabled(false);

        // Empty-state tap → open categories screen so the user can add categories
        tvEmptyCategories.setOnClickListener(v ->
                startActivity(new Intent(mabat_al.this, categories.class)));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Data loading:  categories → expenses + incomes (parallel)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Step 1 — Load the user's expense categories from Firebase.
     * Step 2 — Once loaded, fetch expenses AND incomes for the current period.
     */
    private void loadCategoriesThenRefresh() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        DatabaseService.getInstance().getCategoryList(uid, "expense",
                new DatabaseService.DatabaseCallback<List<Category>>() {
                    @Override
                    public void onCompleted(List<Category> cats) {
                        expenseCategories.clear();
                        if (cats != null) {
                            for (Category c : cats) {
                                if (c != null
                                        && c.getName() != null
                                        && !c.getName().trim().isEmpty()) {
                                    expenseCategories.add(c);
                                }
                            }
                        }
                        refreshData();
                    }
                    @Override
                    public void onFailed(Exception e) {
                        expenseCategories.clear();
                        refreshData();
                    }
                });
    }

    /**
     * Step 2 — Fire expense + income loads in parallel for the selected period.
     * When both complete, {@link #onDataReady} merges the results and updates
     * the summary card + category adapter.
     */
    private void refreshData() {
        // Show / hide the category list empty state
        if (expenseCategories.isEmpty()) {
            rvCategories.setVisibility(View.GONE);
            tvEmptyCategories.setVisibility(View.VISIBLE);
        } else {
            rvCategories.setVisibility(View.VISIBLE);
            tvEmptyCategories.setVisibility(View.GONE);
        }

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            updateSummaryCard(0, 0, 0);
            return;
        }

        long fromMs = getPeriodFromMillis(currentPeriod);
        long toMs   = System.currentTimeMillis();

        // Parallel load: expenses + incomes — merge when both arrive.
        // Both Firebase callbacks fire on the main thread, so no threading concern.
        final List<Expense>[] expRef   = new List[]{ new ArrayList<>() };
        final double[]        incTotal = { 0 };
        final boolean[]       expDone  = { false };
        final boolean[]       incDone  = { false };

        final Runnable tryMerge = () -> {
            if (expDone[0] && incDone[0]) {
                onDataReady(expRef[0], incTotal[0]);
            }
        };

        DatabaseService db = DatabaseService.getInstance();

        // ── Load expenses ────────────────────────────────────────────────────
        db.getExpenseListBetweenNoIndex(uid, fromMs, toMs,
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> list) {
                        expRef[0] = (list != null) ? list : new ArrayList<>();
                        expDone[0] = true;
                        tryMerge.run();
                    }
                    @Override
                    public void onFailed(Exception e) {
                        expDone[0] = true;
                        tryMerge.run();
                    }
                });

        // ── Load incomes ─────────────────────────────────────────────────────
        db.getIncomeListBetweenNoIndex(uid, fromMs, toMs,
                new DatabaseService.DatabaseCallback<List<Income>>() {
                    @Override
                    public void onCompleted(List<Income> list) {
                        if (list != null) {
                            for (Income i : list) {
                                if (i != null) incTotal[0] += i.getAmount();
                            }
                        }
                        incDone[0] = true;
                        tryMerge.run();
                    }
                    @Override
                    public void onFailed(Exception e) {
                        incDone[0] = true;
                        tryMerge.run();
                    }
                });
    }

    /**
     * Called once both expense and income loads complete.
     * Updates the hero summary card and the per-category breakdown.
     */
    private void onDataReady(List<Expense> expenses, double totalIncome) {
        double totalExpense = 0;
        for (Expense ex : expenses) {
            if (ex != null) totalExpense += ex.getAmount();
        }

        double balance = totalIncome - totalExpense;
        updateSummaryCard(totalIncome, totalExpense, balance);

        // Category breakdown (only when user has categories defined)
        if (!expenseCategories.isEmpty()) {
            bindCategoryData(expenses, totalExpense);
        } else {
            categoryAdapter.setRows(new ArrayList<>());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Summary hero card
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Pushes the three financial values into the hero card TextViews.
     * Negative balance is displayed in a soft-red colour; otherwise white.
     */
    private void updateSummaryCard(double totalIncome, double totalExpense, double balance) {
        tvTotalIncome.setText("₪" + fmtRound(totalIncome));
        tvTotalExpense.setText("₪" + fmtRound(totalExpense));

        long roundedBalance = Math.round(balance);
        tvBalance.setText(String.valueOf(roundedBalance));

        if (roundedBalance < 0) {
            // Soft-red on the indigo gradient — clearly indicates deficit
            tvBalance.setTextColor(0xFFFCA5A5);
            tvBalanceCurrency.setTextColor(0xFFFCA5A5);
        } else {
            tvBalance.setTextColor(0xFFFFFFFF);
            tvBalanceCurrency.setTextColor(0xFFFFFFFF);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Category breakdown
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Computes per-category spend from the expense list and updates the adapter.
     *
     * @param expenses     full list of expenses for the current period
     * @param totalExpense pre-computed total (avoids double loop)
     */
    private void bindCategoryData(List<Expense> expenses, double totalExpense) {
        // Build a map: lowercase(category name) → total spent
        HashMap<String, Double> spentMap = new HashMap<>();

        for (Expense ex : expenses) {
            if (ex == null) continue;
            String cat = (ex.getCategory() == null ? "" : ex.getCategory().trim())
                    .toLowerCase(Locale.ROOT);
            double amt = ex.getAmount();
            Double prev = spentMap.get(cat);
            spentMap.put(cat, (prev == null ? 0.0 : prev) + amt);
        }

        // Build one row per user-defined expense category
        List<CategoryTotalsAdapter.CategoryRow> rows = new ArrayList<>();

        for (Category cat : expenseCategories) {
            String name   = cat.getName().trim();
            double spent  = spentMap.containsKey(name.toLowerCase(Locale.ROOT))
                    ? spentMap.get(name.toLowerCase(Locale.ROOT)) : 0.0;
            double budget = cat.getBudget();

            int percent;
            if (budget > 0) {
                // Show how much of the budget has been used (capped at 100 % visually)
                percent = (int) Math.min(100, Math.round((spent / budget) * 100.0));
            } else if (totalExpense > 0) {
                // No budget — show proportion of total spend
                percent = (int) Math.min(100, Math.round((spent / totalExpense) * 100.0));
            } else {
                percent = 0;
            }

            rows.add(new CategoryTotalsAdapter.CategoryRow(name, spent, budget, percent));
        }

        // Sort most-spent first
        rows.sort((a, b) -> Double.compare(b.spent, a.spent));
        categoryAdapter.setRows(rows);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Period helpers
    // ─────────────────────────────────────────────────────────────────────────

    private long getPeriodFromMillis(int period) {
        Calendar cal = Calendar.getInstance();

        if (period == PERIOD_WEEK) {
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            int daysFromSunday = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7;
            cal.add(Calendar.DAY_OF_MONTH, -daysFromSunday);
            return cal.getTimeInMillis();
        }

        if (period == PERIOD_MONTH) {
            cal.set(Calendar.DAY_OF_MONTH, 1);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        }

        return 0L; // PERIOD_ALL
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Formatting helpers
    // ─────────────────────────────────────────────────────────────────────────

    /** Rounds to integer and returns a plain string (e.g. "4250"). */
    private String fmtRound(double v) {
        return String.valueOf(Math.round(v));
    }
}
