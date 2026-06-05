package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.graphics.Color;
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
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.model.FamilyMember;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Family Budget screen — parent sets a monthly budget, and the screen shows:
 *  - Total spending vs budget (progress bar)
 *  - Per-member spending breakdown
 *
 * Auth is re-verified from the live family node on every load, so the Intent
 * boolean extra is only a UI hint and cannot grant write access on its own.
 */
public class FamilyBudgetActivity extends AppCompatActivity {

    private TextInputEditText etBudgetAmount;
    private MaterialButton btnSaveBudget;
    private MaterialButton btnBack;

    private View cardBudgetSetting;
    private View cardBudgetProgress;
    private View cardMemberBreakdown;

    private TextView tvBudgetAmount;
    private TextView tvBudgetSpent;
    private TextView tvBudgetRemaining;
    private TextView tvBudgetPercent;
    private LinearProgressIndicator progressBudget;
    private LinearLayout llMemberBreakdown;
    private CircularProgressIndicator progressBar;

    private DatabaseService db;
    private String familyId;
    private boolean isParent;   // re-verified from DB in loadFamilyThenBudget()

    // Family members map used for display names — avoids cross-user reads of users/{uid}
    private Map<String, FamilyMember> familyMembersMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_family_budget);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();
        familyId = getIntent().getStringExtra("familyId");
        // isParent from Intent is used only for initial UI hint; will be overridden by DB value
        isParent = getIntent().getBooleanExtra("isParent", false);

        if (familyId == null || familyId.isEmpty()) {
            finish();
            return;
        }

        bindViews();
        loadFamilyThenBudget();
    }

    private void bindViews() {
        btnBack            = findViewById(R.id.btnBudgetBack);
        etBudgetAmount     = findViewById(R.id.etBudgetAmount);
        btnSaveBudget      = findViewById(R.id.btnSaveBudget);
        cardBudgetSetting  = findViewById(R.id.cardBudgetSetting);
        cardBudgetProgress = findViewById(R.id.cardBudgetProgress);
        cardMemberBreakdown = findViewById(R.id.cardMemberBreakdown);
        tvBudgetAmount     = findViewById(R.id.tvBudgetAmount);
        tvBudgetSpent      = findViewById(R.id.tvBudgetSpent);
        tvBudgetRemaining  = findViewById(R.id.tvBudgetRemaining);
        tvBudgetPercent    = findViewById(R.id.tvBudgetPercent);
        progressBudget     = findViewById(R.id.progressBudget);
        llMemberBreakdown  = findViewById(R.id.llMemberBreakdown);
        progressBar        = findViewById(R.id.progressBarBudget);

        btnBack.setOnClickListener(v -> finish());

        // Show/hide based on Intent hint; definitive value applied after DB load
        if (!isParent) {
            cardBudgetSetting.setVisibility(View.GONE);
        }

        btnSaveBudget.setOnClickListener(v -> saveBudget());
    }

    /**
     * Loads the family node first to (a) verify the current user is actually a member,
     * (b) re-derive the true isParent flag from live data, and
     * (c) populate the members map for display names (avoids reading users/{uid}).
     */
    private void loadFamilyThenBudget() {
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
                    android.widget.Toast.makeText(FamilyBudgetActivity.this,
                            "אינך חבר במשפחה זו", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                familyMembersMap = family.getMembers();

                // Re-derive isParent from the live family node — ignores the Intent extra
                FamilyMember me = family.getMembers().get(currentUid);
                isParent = me != null && Family.ROLE_PARENT.equals(me.getRole());

                // Apply definitive UI state
                cardBudgetSetting.setVisibility(isParent ? View.VISIBLE : View.GONE);

                loadBudgetData();
            }

            @Override
            public void onFailed(Exception e) {
                progressBar.setVisibility(View.GONE);
                android.widget.Toast.makeText(FamilyBudgetActivity.this,
                        "שגיאה בטעינת נתוני המשפחה", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveBudget() {
        String amountStr = etBudgetAmount.getText() != null
                ? etBudgetAmount.getText().toString().trim() : "";
        if (amountStr.isEmpty()) {
            etBudgetAmount.setError("נא להזין סכום");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException e) {
            etBudgetAmount.setError("סכום לא תקין");
            return;
        }
        if (amount <= 0) {
            etBudgetAmount.setError("הסכום חייב להיות חיובי");
            return;
        }

        btnSaveBudget.setEnabled(false);
        db.setFamilyBudget(familyId, amount, new DatabaseService.DatabaseCallback<Void>() {
            @Override
            public void onCompleted(Void o) {
                btnSaveBudget.setEnabled(true);
                android.widget.Toast.makeText(FamilyBudgetActivity.this,
                        "התקציב נשמר!", android.widget.Toast.LENGTH_SHORT).show();
                loadBudgetData();
            }

            @Override
            public void onFailed(Exception e) {
                btnSaveBudget.setEnabled(true);
                android.widget.Toast.makeText(FamilyBudgetActivity.this,
                        "שגיאה בשמירת התקציב", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadBudgetData() {
        progressBar.setVisibility(View.VISIBLE);

        db.getFamilyBudget(familyId, new DatabaseService.DatabaseCallback<Double>() {
            @Override
            public void onCompleted(Double budget) {
                if (budget <= 0) {
                    progressBar.setVisibility(View.GONE);
                    cardBudgetProgress.setVisibility(View.GONE);
                    cardMemberBreakdown.setVisibility(View.GONE);
                    return;
                }

                etBudgetAmount.setText(String.valueOf(budget.intValue()));
                loadFamilySpending(budget);
            }

            @Override
            public void onFailed(Exception e) {
                progressBar.setVisibility(View.GONE);
            }
        });
    }

    private void loadFamilySpending(double budget) {
        long[] range = getMonthRange();

        db.getAllFamilyExpenses(familyId, range[0], range[1],
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {
                        progressBar.setVisibility(View.GONE);
                        double totalSpent = 0;
                        if (expenses != null) {
                            for (Expense e : expenses) totalSpent += e.getAmount();
                        }
                        displayBudgetProgress(budget, totalSpent);
                        buildMemberBreakdown(expenses, budget);
                    }

                    @Override
                    public void onFailed(Exception e) {
                        progressBar.setVisibility(View.GONE);
                    }
                });
    }

    private void displayBudgetProgress(double budget, double spent) {
        cardBudgetProgress.setVisibility(View.VISIBLE);

        tvBudgetAmount.setText(String.format("₪%.0f", budget));
        tvBudgetSpent.setText(String.format("₪%.0f", spent));

        double remaining = budget - spent;
        tvBudgetRemaining.setText(String.format("₪%.0f", remaining));
        tvBudgetRemaining.setTextColor(remaining >= 0
                ? Color.parseColor("#22C55E")
                : Color.parseColor("#EF4444"));

        int percent = budget > 0 ? (int) Math.min((spent / budget) * 100, 100) : 0;
        progressBudget.setProgress(percent);
        tvBudgetPercent.setText(percent + "% מהתקציב נוצל");

        if (percent >= 90) {
            progressBudget.setIndicatorColor(Color.parseColor("#EF4444"));
        } else if (percent >= 70) {
            progressBudget.setIndicatorColor(Color.parseColor("#F59E0B"));
        } else {
            progressBudget.setIndicatorColor(Color.parseColor("#22C55E"));
        }
    }

    /**
     * Builds per-member spending rows using the family members map (loaded from families node)
     * instead of reading individual user records — which is not permitted by Firebase rules
     * for cross-user lookups.
     */
    private void buildMemberBreakdown(List<Expense> expenses, double budget) {
        if (expenses == null || expenses.isEmpty()) {
            cardMemberBreakdown.setVisibility(View.GONE);
            return;
        }

        // Group spending by userId
        Map<String, Double> spendingByUser = new HashMap<>();
        for (Expense e : expenses) {
            String uid = e.getUserId();
            if (uid == null) continue;
            spendingByUser.put(uid, spendingByUser.getOrDefault(uid, 0.0) + e.getAmount());
        }

        if (spendingByUser.isEmpty()) {
            cardMemberBreakdown.setVisibility(View.GONE);
            return;
        }

        cardMemberBreakdown.setVisibility(View.VISIBLE);
        llMemberBreakdown.removeAllViews();

        // Resolve display names from the already-loaded family members map.
        // This avoids reading users/{uid} which Firebase rules restrict to self-reads.
        for (Map.Entry<String, Double> entry : spendingByUser.entrySet()) {
            String uid = entry.getKey();
            FamilyMember member = familyMembersMap.get(uid);
            String name = (member != null && member.getDisplayName() != null
                    && !member.getDisplayName().isEmpty())
                    ? member.getDisplayName()
                    : "משתמש";
            addMemberRow(name, entry.getValue(), budget);
        }
    }

    private void addMemberRow(String name, double spent, double budget) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 8, 0, 8);

        TextView tvName = new TextView(this);
        tvName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        tvName.setText(name);
        tvName.setTextSize(14);
        tvName.setTextColor(Color.parseColor("#1E293B"));

        TextView tvAmount = new TextView(this);
        tvAmount.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        tvAmount.setText(String.format("₪%.0f", spent));
        tvAmount.setTextSize(14);
        tvAmount.setTypeface(tvAmount.getTypeface(), android.graphics.Typeface.BOLD);
        tvAmount.setTextColor(Color.parseColor("#EF4444"));

        row.addView(tvName);
        row.addView(tvAmount);
        llMemberBreakdown.addView(row);
    }

    private long[] getMonthRange() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long from = cal.getTimeInMillis();
        long to = System.currentTimeMillis();
        return new long[]{from, to};
    }
}
