package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.ExpenseAdapter;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.model.FamilyMember;
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.services.DatabaseService;

import java.util.Calendar;
import java.util.List;

/**
 * Shown when a parent taps a family member in FamilyHomeActivity.
 * Displays the selected member's expenses for the chosen period.
 * Children cannot access this screen — only parents navigate to it.
 */
public class FamilyMemberDetailActivity extends AppCompatActivity {

    private static final int PERIOD_WEEK = 0;
    private static final int PERIOD_MONTH = 1;
    private static final int PERIOD_ALL = 2;

    private int currentPeriod = PERIOD_MONTH;

    private TextView tvMemberNameHeader;
    private TextView tvMemberRoleHeader;
    private TextView tvTotalExpenses;
    private TextView tvTotalIncome;
    private TextView tvNoData;
    private RecyclerView rvMemberExpenses;
    private MaterialButtonToggleGroup togglePeriod;
    private CircularProgressIndicator progressBar;
    private MaterialButton btnBack;

    private DatabaseService db;

    private String memberUid;
    private String memberName;
    private String memberRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_family_member_detail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();

        memberUid = getIntent().getStringExtra("memberUid");
        memberName = getIntent().getStringExtra("memberName");
        memberRole = getIntent().getStringExtra("memberRole");

        if (memberUid == null || memberUid.isEmpty()) {
            finish();
            return;
        }

        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        String currentUid = prefs.getString("uid", "");
        if (currentUid.isEmpty()) {
            finish();
            return;
        }

        bindViews();
        showLoading(true);

        db.getUser(currentUid, new DatabaseService.DatabaseCallback<User>() {
            @Override
            public void onCompleted(User user) {
                if (user == null || !user.isFamilyParent()) {
                    android.widget.Toast.makeText(
                            FamilyMemberDetailActivity.this,
                            "גישה מוגבלת להורים בלבד",
                            android.widget.Toast.LENGTH_SHORT
                    ).show();
                    finish();
                    return;
                }

                String myFamilyId = user.getFamilyId();
                if (myFamilyId == null || myFamilyId.isEmpty()) {
                    finish();
                    return;
                }

                db.getFamilyById(myFamilyId, new DatabaseService.DatabaseCallback<Family>() {
                    @Override
                    public void onCompleted(Family family) {
                        if (family == null || family.getMembers() == null
                                || !family.getMembers().containsKey(memberUid)) {
                            android.widget.Toast.makeText(
                                    FamilyMemberDetailActivity.this,
                                    "החבר אינו שייך למשפחה שלך",
                                    android.widget.Toast.LENGTH_SHORT
                            ).show();
                            finish();
                            return;
                        }

                        FamilyMember liveMember = family.getMembers().get(memberUid);
                        if (liveMember != null) {
                            boolean isMemberParent = Family.ROLE_PARENT.equals(liveMember.getRole());
                            tvMemberRoleHeader.setText(isMemberParent ? "הורה" : "ילד");
                        }

                        showLoading(false);
                        loadPeriod(currentPeriod);
                    }

                    @Override
                    public void onFailed(Exception e) {
                        finish();
                    }
                });
            }

            @Override
            public void onFailed(Exception e) {
                finish();
            }
        });
    }

    private void bindViews() {
        tvMemberNameHeader = findViewById(R.id.tvDetailMemberName);
        tvMemberRoleHeader = findViewById(R.id.tvDetailMemberRole);
        tvTotalExpenses = findViewById(R.id.tvDetailTotalExpenses);
        tvTotalIncome = findViewById(R.id.tvDetailTotalIncome);
        tvNoData = findViewById(R.id.tvDetailNoData);
        rvMemberExpenses = findViewById(R.id.rvDetailExpenses);
        togglePeriod = findViewById(R.id.toggleDetailPeriod);
        progressBar = findViewById(R.id.progressBarDetail);
        btnBack = findViewById(R.id.btnDetailBack);

        tvMemberNameHeader.setText(memberName != null ? memberName : "");
        boolean isParent = Family.ROLE_PARENT.equals(memberRole);
        tvMemberRoleHeader.setText(isParent ? "הורה" : "ילד");

        rvMemberExpenses.setLayoutManager(new LinearLayoutManager(this));
        btnBack.setOnClickListener(v -> finish());

        togglePeriod.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }

            if (checkedId == R.id.btnDetailWeek) {
                currentPeriod = PERIOD_WEEK;
            } else if (checkedId == R.id.btnDetailMonth) {
                currentPeriod = PERIOD_MONTH;
            } else if (checkedId == R.id.btnDetailAll) {
                currentPeriod = PERIOD_ALL;
            }

            loadPeriod(currentPeriod);
        });

        togglePeriod.check(R.id.btnDetailMonth);
    }

    private void loadPeriod(int period) {
        long[] range = getPeriodRange(period);
        showLoading(true);

        db.getExpenseListForMember(memberUid, range[0], range[1],
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {
                        showLoading(false);
                        updateExpenseUI(expenses);
                        loadIncomeTotals(range[0], range[1]);
                    }

                    @Override
                    public void onFailed(Exception e) {
                        showLoading(false);
                        tvNoData.setVisibility(View.VISIBLE);
                        rvMemberExpenses.setVisibility(View.GONE);
                    }
                });
    }

    private void loadIncomeTotals(long from, long to) {
        db.getIncomeListForMember(memberUid, from, to,
                new DatabaseService.DatabaseCallback<List<com.nadav.easybudget.model.Income>>() {
                    @Override
                    public void onCompleted(List<com.nadav.easybudget.model.Income> incomes) {
                        double total = 0;
                        if (incomes != null) {
                            for (com.nadav.easybudget.model.Income income : incomes) {
                                total += income.getAmount();
                            }
                        }
                        tvTotalIncome.setText(String.format("סה\"כ הכנסות: ₪%.0f", total));
                    }

                    @Override
                    public void onFailed(Exception e) {
                        tvTotalIncome.setText("סה\"כ הכנסות: —");
                    }
                });
    }

    private void updateExpenseUI(List<Expense> expenses) {
        if (expenses == null || expenses.isEmpty()) {
            tvNoData.setVisibility(View.VISIBLE);
            rvMemberExpenses.setVisibility(View.GONE);
            tvTotalExpenses.setText("סה\"כ הוצאות: ₪0");
            return;
        }

        tvNoData.setVisibility(View.GONE);
        rvMemberExpenses.setVisibility(View.VISIBLE);

        double total = 0;
        for (Expense expense : expenses) {
            total += expense.getAmount();
        }

        tvTotalExpenses.setText(String.format("סה\"כ הוצאות: ₪%.0f", total));
        rvMemberExpenses.setAdapter(new ExpenseAdapter(expenses));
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

    private void showLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}