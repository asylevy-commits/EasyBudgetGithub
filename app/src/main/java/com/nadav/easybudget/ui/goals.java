package com.nadav.easybudget.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.DatePicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;

import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.GoalsAdapter;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Goal;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class goals extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private TextView tvGoalsSummary;
    private RecyclerView rvGoals;
    private ExtendedFloatingActionButton fabAddGoal;

    private GoalsAdapter adapter;
    private final List<Goal> goalList = new ArrayList<>();

    // סכומים מחושבים לפי goalId
    private final HashMap<String, Double> goalNetMap = new HashMap<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_goals);

        toolbar = findViewById(R.id.toolbar);
        tvGoalsSummary = findViewById(R.id.tvGoalsSummary);
        rvGoals = findViewById(R.id.rvGoals);
        fabAddGoal = findViewById(R.id.fabAddGoal);

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new GoalsAdapter(new GoalsAdapter.GoalActions() {
            @Override
            public void onToggleDone(Goal g, boolean done) {
                // ✅ נשאר ידני (לא נדרס ע"י חישוב)
                g.setDone(done);

                DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void object) { loadAllAndRender(); }
                    @Override public void onFailed(Exception e) {
                        Snackbar.make(rvGoals, "שגיאה בעדכון יעד: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onLongPressDelete(Goal g) {
                confirmDelete(g);
            }

            @Override
            public void onDeposit(Goal g) {
                showMoneyDialog(g, true);
            }

            @Override
            public void onWithdraw(Goal g) {
                showMoneyDialog(g, false);
            }
        });

        rvGoals.setLayoutManager(new LinearLayoutManager(this));
        rvGoals.setAdapter(adapter);
        rvGoals.setNestedScrollingEnabled(false);

        fabAddGoal.setOnClickListener(v -> showAddGoalDialog());

        loadAllAndRender();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAllAndRender();
    }

    private String getUid() {
        return FirebaseAuth.getInstance().getUid();
    }

    // =========================================
    // LOAD incomes+expenses -> build map -> load goals -> render
    // =========================================
    private void loadAllAndRender() {
        String uid = getUid();
        if (uid == null) {
            Snackbar.make(rvGoals, "שגיאה: משתמש לא מחובר", Snackbar.LENGTH_LONG).show();
            return;
        }

        // 1) טען הכנסות
        DatabaseService.getInstance().getIncomeList(uid, new DatabaseService.DatabaseCallback<List<Income>>() {
            @Override
            public void onCompleted(List<Income> incomes) {

                goalNetMap.clear();

                if (incomes != null) {
                    for (Income in : incomes) {
                        if (in == null) continue;
                        if (in.getGoalId() == null || in.getGoalId().trim().isEmpty()) continue;
                        double a = Math.abs(in.getAmount());
                        addToMap(in.getGoalId(), a); // הפקדה = +
                    }
                }

                // 2) טען הוצאות
                DatabaseService.getInstance().getExpenseList(uid, new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {

                        if (expenses != null) {
                            for (Expense ex : expenses) {
                                if (ex == null) continue;
                                if (ex.getGoalId() == null || ex.getGoalId().trim().isEmpty()) continue;
                                double a = Math.abs(ex.getAmount());
                                addToMap(ex.getGoalId(), -a); // משיכה = -
                            }
                        }

                        // 3) טען יעדים
                        DatabaseService.getInstance().getGoalList(uid, new DatabaseService.DatabaseCallback<List<Goal>>() {
                            @Override
                            public void onCompleted(List<Goal> goals) {
                                goalList.clear();
                                if (goals != null) goalList.addAll(goals);

                                // ✅ עדכן לכל יעד currentAmount לפי המפה
                                // ❌ לא נוגעים ב-done כאן! (כדי שה-checkbox יעבוד ידנית)
                                for (Goal g : goalList) {
                                    if (g == null) continue;
                                    String gid = g.getId();
                                    double net = 0;
                                    if (gid != null && goalNetMap.containsKey(gid)) net = goalNetMap.get(gid);
                                    g.setCurrentAmount(net);
                                }

                                adapter.setData(goalList);
                                updateSummary(goalList);
                            }

                            @Override
                            public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה בטעינת יעדים: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                            }
                        });
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Snackbar.make(rvGoals, "שגיאה בטעינת הוצאות: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onFailed(Exception e) {
                Snackbar.make(rvGoals, "שגיאה בטעינת הכנסות: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void addToMap(String goalId, double delta) {
        Double cur = goalNetMap.get(goalId);
        if (cur == null) cur = 0.0;
        goalNetMap.put(goalId, cur + delta);
    }

    private void updateSummary(List<Goal> list) {
        int total = list.size();
        int done = 0;
        for (Goal g : list) {
            if (g != null && g.isDone()) done++;
        }
        tvGoalsSummary.setText(total + " יעדים • " + done + " הושגו");
    }

    // =========================================
    // ADD GOAL
    // =========================================
    private void showAddGoalDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_goal, null);

        TextInputEditText etName = view.findViewById(R.id.etGoalName);
        TextInputEditText etTarget = view.findViewById(R.id.etTarget);
        TextInputEditText etCurrent = view.findViewById(R.id.etCurrent);
        TextInputEditText etDeadline = view.findViewById(R.id.etDeadline);

        final long[] deadlineMillis = {0L};

        etDeadline.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(
                    goals.this,
                    (DatePicker dp, int y, int m, int d) -> {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(y, m, d, 0, 0, 0);
                        chosen.set(Calendar.MILLISECOND, 0);
                        deadlineMillis[0] = chosen.getTimeInMillis();

                        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
                        etDeadline.setText(sdf.format(chosen.getTime()));
                    },
                    c.get(Calendar.YEAR),
                    c.get(Calendar.MONTH),
                    c.get(Calendar.DAY_OF_MONTH)
            );
            dialog.show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("הוספת יעד")
                .setView(view)
                .setPositiveButton("שמור", null)
                .setNegativeButton("ביטול", (d, w) -> d.dismiss())
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {

            String name = safe(etName);
            String targetStr = safe(etTarget);
            String currentStr = safe(etCurrent);

            if (name.isEmpty()) { etName.setError("נדרש שם יעד"); return; }
            if (targetStr.isEmpty()) { etTarget.setError("נדרש סכום יעד"); return; }

            double target;
            try { target = Double.parseDouble(targetStr); }
            catch (Exception e) { etTarget.setError("סכום לא תקין"); return; }

            double current = 0;
            if (!currentStr.isEmpty()) {
                try { current = Double.parseDouble(currentStr); }
                catch (Exception e) { etCurrent.setError("סכום לא תקין"); return; }
            }

            String uid = getUid();
            if (uid == null) { Toast.makeText(goals.this, "שגיאה: משתמש לא מחובר", Toast.LENGTH_LONG).show(); return; }

            Goal g = new Goal();
            g.setUserId(uid);
            g.setId(null); // DatabaseService ייצור pushId
            g.setName(name);
            g.setTargetAmount(target);
            g.setCurrentAmount(0); // ההתקדמות מחושבת מהעסקאות
            g.setDeadline(deadlineMillis[0]);
            g.setDone(false);

            DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
                @Override public void onCompleted(Void object) {
                    Toast.makeText(goals.this, "היעד נשמר!", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    loadAllAndRender();
                }
                @Override public void onFailed(Exception e) {
                    Toast.makeText(goals.this, "שגיאה: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });

        }));

        dialog.show();
    }

    private String safe(TextInputEditText et) {
        if (et == null || et.getText() == null) return "";
        return et.getText().toString().trim();
    }

    // =========================================
    // Deposit / Withdraw -> create Income/Expense with goalId
    // =========================================
    private void showMoneyDialog(Goal goal, boolean isDeposit) {
        if (goal == null || goal.getId() == null) return;

        View v = LayoutInflater.from(this).inflate(R.layout.dialog_money_amount, null);
        TextInputEditText etAmount = v.findViewById(R.id.etMoneyAmount);

        String title = isDeposit ? "הפקדה ליעד" : "משיכה מהיעד";

        new AlertDialog.Builder(this)
                .setTitle(title + ": " + goal.getName())
                .setView(v)
                .setPositiveButton("שמור", (d, w) -> {
                    String s = etAmount.getText() == null ? "" : etAmount.getText().toString().trim();
                    if (s.isEmpty()) { Toast.makeText(this, "הזן סכום", Toast.LENGTH_SHORT).show(); return; }

                    double amount;
                    try { amount = Double.parseDouble(s); }
                    catch (Exception e) { Toast.makeText(this, "סכום לא תקין", Toast.LENGTH_SHORT).show(); return; }

                    String uid = getUid();
                    if (uid == null) { Toast.makeText(this, "שגיאה: משתמש לא מחובר", Toast.LENGTH_SHORT).show(); return; }

                    long now = System.currentTimeMillis();

                    if (isDeposit) {
                        Income in = new Income();
                        in.setId(null);
                        in.setUserId(uid);
                        in.setSource("הפקדה ליעד: " + goal.getName());
                        in.setAmount(Math.abs(amount));
                        in.setDate(now);
                        in.setGoalId(goal.getId());

                        DatabaseService.getInstance().newIncome(in, new DatabaseService.DatabaseCallback<Void>() {
                            @Override public void onCompleted(Void object) { loadAllAndRender(); }
                            @Override public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה בהפקדה: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                            }
                        });

                    } else {
                        Expense ex = new Expense();
                        ex.setId(null);
                        ex.setUserId(uid);
                        ex.setTitle("משיכה מיעד: " + goal.getName());
                        ex.setCategory("יעדים");
                        ex.setAmount(Math.abs(amount));
                        ex.setDate(now);
                        ex.setGoalId(goal.getId());

                        DatabaseService.getInstance().newExpense(ex, new DatabaseService.DatabaseCallback<Void>() {
                            @Override public void onCompleted(Void object) { loadAllAndRender(); }
                            @Override public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה במשיכה: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                            }
                        });
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    // =========================================
    // DELETE GOAL
    // =========================================
    private void confirmDelete(Goal g) {
        String name = (g.getName() == null || g.getName().isEmpty()) ? "יעד" : g.getName();
        new AlertDialog.Builder(this)
                .setTitle("מחיקת יעד")
                .setMessage("למחוק את היעד \"" + name + "\"?\n(העסקאות הקשורות יישארו בהיסטוריה)")
                .setPositiveButton("מחק", (d, w) -> deleteGoal(g))
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void deleteGoal(Goal g) {
        String uid = getUid();
        if (uid == null || g == null || g.getId() == null) return;

        DatabaseService.getInstance().deleteGoal(uid, g.getId(), new DatabaseService.DatabaseCallback<Void>() {
            @Override public void onCompleted(Void object) { loadAllAndRender(); }
            @Override public void onFailed(Exception e) {
                Snackbar.make(rvGoals, "שגיאה במחיקה: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }
}
