package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.model.FamilyMember;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Family Summary screen — shows aggregate financial data for the whole family:
 *  - Total expenses / incomes / balance
 *  - Per-member spending breakdown
 *  - Top spending categories
 *  - Period toggle (week / month / all)
 *
 * Family membership is verified against the live families node before any data is loaded.
 * Member display names come from the family members map, not from users/{uid}.
 */
public class FamilySummaryActivity extends AppCompatActivity {

    private static final int PERIOD_WEEK  = 0;
    private static final int PERIOD_MONTH = 1;
    private static final int PERIOD_ALL   = 2;

    private int currentPeriod = PERIOD_MONTH;

    private TextView tvTotalExpenses, tvTotalIncomes, tvBalance;
    private LinearLayout llMemberBreakdown, llTopCategories;
    private CircularProgressIndicator progressBar;
    private MaterialButtonToggleGroup togglePeriod;
    private MaterialButton btnBack;

    private DatabaseService db;
    private String familyId;

    // Populated when family is loaded — used for display names to avoid cross-user DB reads
    private Map<String, FamilyMember> familyMembersMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_family_summary);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();
        familyId = getIntent().getStringExtra("familyId");

        if (familyId == null || familyId.isEmpty()) {
            finish();
            return;
        }

        bindViews();

        // Verify family membership before loading any data
        verifyMembershipThenLoad();
    }

    private void bindViews() {
        btnBack          = findViewById(R.id.btnSummaryBack);
        tvTotalExpenses  = findViewById(R.id.tvSumTotalExpenses);
        tvTotalIncomes   = findViewById(R.id.tvSumTotalIncomes);
        tvBalance        = findViewById(R.id.tvSumBalance);
        llMemberBreakdown = findViewById(R.id.llSumMemberBreakdown);
        llTopCategories  = findViewById(R.id.llSumTopCategories);
        progressBar      = findViewById(R.id.progressBarSummary);
        togglePeriod     = findViewById(R.id.toggleSummaryPeriod);

        btnBack.setOnClickListener(v -> finish());

        togglePeriod.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btnSumWeek)       currentPeriod = PERIOD_WEEK;
            else if (checkedId == R.id.btnSumMonth)  currentPeriod = PERIOD_MONTH;
            else if (checkedId == R.id.btnSumAll)    currentPeriod = PERIOD_ALL;
            loadData();
        });
    }

    /**
     * Loads the family node to verify the current user is a member.
     * Also populates familyMembersMap for display-name resolution.
     * Only proceeds to data load on success.
     */
    private void verifyMembershipThenLoad() {
        progressBar.setVisibility(View.VISIBLE);

        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        String currentUid = prefs.getString("uid", "");
        if (currentUid.isEmpty()) {
            finish();
            return;
        }

        db.getFamilyById(familyId, new DatabaseService.DatabaseCallback<Family>() {
            @Override
            public void onCompleted(Family family) {
                if (family == null || family.getMembers() == null
                        || !family.getMembers().containsKey(currentUid)) {
                    progressBar.setVisibility(View.GONE);
                    android.widget.Toast.makeText(FamilySummaryActivity.this,
                            "אינך חבר במשפחה זו", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                familyMembersMap = family.getMembers();
                togglePeriod.check(R.id.btnSumMonth);
                loadData();
            }

            @Override
            public void onFailed(Exception e) {
                progressBar.setVisibility(View.GONE);
                android.widget.Toast.makeText(FamilySummaryActivity.this,
                        "שגיאה בטעינת נתוני המשפחה", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadData() {
        progressBar.setVisibility(View.VISIBLE);
        long[] range = getPeriodRange(currentPeriod);

        final double[] totalExpense = {0};
        final double[] totalIncome  = {0};
        final List<Expense>[] expensesHolder = new List[]{null};
        final int[] done = {0};

        db.getAllFamilyExpenses(familyId, range[0], range[1],
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {
                        expensesHolder[0] = expenses;
                        if (expenses != null) {
                            for (Expense e : expenses) totalExpense[0] += e.getAmount();
                        }
                        synchronized (done) {
                            done[0]++;
                            if (done[0] == 2) displayResults(totalExpense[0], totalIncome[0], expensesHolder[0]);
                        }
                    }
                    @Override
                    public void onFailed(Exception e) {
                        synchronized (done) {
                            done[0]++;
                            if (done[0] == 2) displayResults(totalExpense[0], totalIncome[0], expensesHolder[0]);
                        }
                    }
                });

        db.getAllFamilyIncomes(familyId, range[0], range[1],
                new DatabaseService.DatabaseCallback<List<Income>>() {
                    @Override
                    public void onCompleted(List<Income> incomes) {
                        if (incomes != null) {
                            for (Income i : incomes) totalIncome[0] += i.getAmount();
                        }
                        synchronized (done) {
                            done[0]++;
                            if (done[0] == 2) displayResults(totalExpense[0], totalIncome[0], expensesHolder[0]);
                        }
                    }
                    @Override
                    public void onFailed(Exception e) {
                        synchronized (done) {
                            done[0]++;
                            if (done[0] == 2) displayResults(totalExpense[0], totalIncome[0], expensesHolder[0]);
                        }
                    }
                });
    }

    private void displayResults(double totalExpenses, double totalIncomes, List<Expense> expenses) {
        runOnUiThread(() -> {
            progressBar.setVisibility(View.GONE);

            tvTotalExpenses.setText(String.format("₪%.0f", totalExpenses));
            tvTotalIncomes.setText(String.format("₪%.0f", totalIncomes));

            double balance = totalIncomes - totalExpenses;
            tvBalance.setText(String.format("₪%.0f", balance));
            tvBalance.setTextColor(balance >= 0
                    ? Color.parseColor("#22C55E")
                    : Color.parseColor("#EF4444"));

            buildMemberBreakdown(expenses);
            buildTopCategories(expenses);
        });
    }

    /**
     * Builds per-member spending rows using the pre-loaded family members map.
     * This avoids calling getUsersForFamily() which would require cross-user reads
     * of users/{uid} — blocked by Firebase security rules.
     */
    private void buildMemberBreakdown(List<Expense> expenses) {
        llMemberBreakdown.removeAllViews();
        if (expenses == null || expenses.isEmpty()) {
            addTextRow(llMemberBreakdown, "אין נתונים לתקופה זו", "#9CA3AF", false);
            return;
        }

        Map<String, Double> byUser = new HashMap<>();
        for (Expense e : expenses) {
            String uid = e.getUserId();
            if (uid == null) continue;
            byUser.put(uid, byUser.getOrDefault(uid, 0.0) + e.getAmount());
        }

        if (byUser.isEmpty()) {
            addTextRow(llMemberBreakdown, "אין נתונים לתקופה זו", "#9CA3AF", false);
            return;
        }

        for (Map.Entry<String, Double> entry : byUser.entrySet()) {
            String uid = entry.getKey();
            FamilyMember member = familyMembersMap.get(uid);
            String name = (member != null && member.getDisplayName() != null
                    && !member.getDisplayName().isEmpty())
                    ? member.getDisplayName()
                    : "משתמש";
            addAmountRow(llMemberBreakdown, name, entry.getValue());
        }
    }

    private void buildTopCategories(List<Expense> expenses) {
        llTopCategories.removeAllViews();
        if (expenses == null || expenses.isEmpty()) {
            addTextRow(llTopCategories, "אין נתונים לתקופה זו", "#9CA3AF", false);
            return;
        }

        Map<String, Double> byCategory = new HashMap<>();
        for (Expense e : expenses) {
            String cat = e.getCategory();
            if (cat == null || cat.isEmpty()) cat = "אחר";
            byCategory.put(cat, byCategory.getOrDefault(cat, 0.0) + e.getAmount());
        }

        List<Map.Entry<String, Double>> sorted = new ArrayList<>(byCategory.entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        int limit = Math.min(sorted.size(), 5);
        for (int i = 0; i < limit; i++) {
            Map.Entry<String, Double> entry = sorted.get(i);
            addAmountRow(llTopCategories, entry.getKey(), entry.getValue());
        }
    }

    private void addAmountRow(LinearLayout parent, String label, double amount) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 12, 0, 12);

        TextView tvLabel = new TextView(this);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        tvLabel.setText(label);
        tvLabel.setTextSize(14);
        tvLabel.setTextColor(Color.parseColor("#1E293B"));

        TextView tvAmount = new TextView(this);
        tvAmount.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        tvAmount.setText(String.format("₪%.0f", amount));
        tvAmount.setTextSize(14);
        tvAmount.setTypeface(tvAmount.getTypeface(), Typeface.BOLD);
        tvAmount.setTextColor(Color.parseColor("#EF4444"));

        row.addView(tvLabel);
        row.addView(tvAmount);
        parent.addView(row);
    }

    private void addTextRow(LinearLayout parent, String text, String color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTextColor(Color.parseColor(color));
        if (bold) tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        tv.setPadding(0, 8, 0, 8);
        parent.addView(tv);
    }

    private long[] getPeriodRange(int period) {
        Calendar cal = Calendar.getInstance();
        long to = cal.getTimeInMillis();
        long from;
        switch (period) {
            case PERIOD_WEEK:
                cal.add(Calendar.DAY_OF_YEAR, -7);
                from = cal.getTimeInMillis();
                break;
            case PERIOD_MONTH:
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                from = cal.getTimeInMillis();
                break;
            default:
                from = 0;
                break;
        }
        return new long[]{from, to};
    }
}
