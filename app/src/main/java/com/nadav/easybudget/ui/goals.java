package com.nadav.easybudget.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.GoalsAdapter;
import com.nadav.easybudget.model.Category;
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
    private RecyclerView rvGoals;
    private ExtendedFloatingActionButton fabAddGoal;
    private android.widget.TextView tvGoalsSummary;

    private GoalsAdapter adapter;
    private final List<Goal> goalList = new ArrayList<>();

    // savings: goalId -> net
    private final HashMap<String, Double> savingsNetMap = new HashMap<>();

    // budget: goalId -> spent
    private final HashMap<String, Double> budgetSpentMap = new HashMap<>();

    // קטגוריות הוצאה לבחירה בדיאלוג budget
    private final List<String> expenseCategories = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_goals);

        toolbar = findViewById(R.id.toolbar);
        tvGoalsSummary = findViewById(R.id.tvGoalsSummary);
        rvGoals = findViewById(R.id.rvGoals);
        fabAddGoal = findViewById(R.id.fabAddGoal);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new GoalsAdapter(new GoalsAdapter.GoalActions() {

            @Override
            public void onConfigureBudget(Goal g) {
                showConfigureBudgetDialog(g);
            }

            @Override
            public void onToggleDone(Goal g, boolean done) {
                if (g == null) return;
                g.setDone(done);

                DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void object) { loadAllAndRender(); }
                    @Override public void onFailed(Exception e) {
                        Snackbar.make(rvGoals, "שגיאה בעדכון יעד: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onLongPressDelete(Goal g) {
                confirmDelete(g);
            }

            @Override
            public void onDeposit(Goal g) {
                if (g != null && Goal.TYPE_SAVINGS.equals(safeType(g.getType()))) {
                    showMoneyDialog(g, true);
                }
            }

            @Override
            public void onWithdraw(Goal g) {
                if (g != null && Goal.TYPE_SAVINGS.equals(safeType(g.getType()))) {
                    showMoneyDialog(g, false);
                }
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

    // ============================================================
    // LOAD: incomes+expenses+goals -> compute both types -> render
    // ============================================================
    private void loadAllAndRender() {
        String uid = getUid();
        if (uid == null) {
            Snackbar.make(rvGoals, "שגיאה: משתמש לא מחובר", Snackbar.LENGTH_LONG).show();
            return;
        }

        // טען קטגוריות הוצאה (בשביל דיאלוג budget)
        preloadExpenseCategories(uid);

        DatabaseService.getInstance().getIncomeList(uid, new DatabaseService.DatabaseCallback<List<Income>>() {
            @Override
            public void onCompleted(List<Income> incomes) {

                savingsNetMap.clear();

                if (incomes != null) {
                    for (Income in : incomes) {
                        if (in == null) continue;
                        if (isEmpty(in.getGoalId())) continue;
                        addToMap(savingsNetMap, in.getGoalId(), Math.abs(in.getAmount())); // deposit +
                    }
                }

                DatabaseService.getInstance().getExpenseList(uid, new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {

                        // 1) savings: אם יש goalId, הוצאה מורידה (-)
                        if (expenses != null) {
                            for (Expense ex : expenses) {
                                if (ex == null) continue;
                                if (!isEmpty(ex.getGoalId())) {
                                    addToMap(savingsNetMap, ex.getGoalId(), -Math.abs(ex.getAmount()));
                                }
                            }
                        }

                        // 2) טען יעדים + חשב budget לפי קטגוריה וטווח
                        DatabaseService.getInstance().getGoalList(uid, new DatabaseService.DatabaseCallback<List<Goal>>() {
                            @Override
                            public void onCompleted(List<Goal> goals) {

                                goalList.clear();
                                if (goals != null) goalList.addAll(goals);

                                budgetSpentMap.clear();

                                // budget: עבור כל יעד budget -> sum expenses באותה קטגוריה בטווח
                                if (expenses != null) {
                                    for (Goal g : goalList) {
                                        if (g == null || g.getId() == null) continue;

                                        String type = safeType(g.getType());
                                        if (!Goal.TYPE_BUDGET.equals(type)) continue;

                                        String cat = safeStr(g.getCategoryName(), "");
                                        if (cat.isEmpty()) continue;

                                        long from = (g.getStartDate() > 0) ? g.getStartDate() : 0L;
                                        long to   = (g.getDeadline() > 0) ? g.getDeadline() : Long.MAX_VALUE;

                                        double spent = 0;
                                        for (Expense ex : expenses) {
                                            if (ex == null) continue;
                                            if (ex.getCategory() == null) continue;

                                            if (!ex.getCategory().trim().equalsIgnoreCase(cat)) continue;

                                            long d = ex.getDate();
                                            if (d < from || d > to) continue;

                                            spent += Math.abs(ex.getAmount());
                                        }

                                        budgetSpentMap.put(g.getId(), spent);
                                    }
                                }

                                // עדכון currentAmount לכל יעד לפי סוג
                                for (Goal g : goalList) {
                                    if (g == null || g.getId() == null) continue;

                                    String type = safeType(g.getType());

                                    if (Goal.TYPE_SAVINGS.equals(type)) {
                                        double net = savingsNetMap.containsKey(g.getId()) ? savingsNetMap.get(g.getId()) : 0.0;
                                        g.setCurrentAmount(net + Math.max(0, g.getBaseAmount()));
                                    } else if (Goal.TYPE_BUDGET.equals(type)) {
                                        double spent = budgetSpentMap.containsKey(g.getId()) ? budgetSpentMap.get(g.getId()) : 0.0;
                                        g.setCurrentAmount(spent);
                                    } else {
                                        // fallback ליעדים ישנים
                                        double net = savingsNetMap.containsKey(g.getId()) ? savingsNetMap.get(g.getId()) : 0.0;
                                        g.setType(Goal.TYPE_SAVINGS);
                                        g.setCurrentAmount(net + Math.max(0, g.getBaseAmount()));
                                    }
                                }

                                adapter.setData(goalList);
                                updateSummary(goalList);
                            }

                            @Override
                            public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה בטעינת יעדים: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                            }
                        });
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Snackbar.make(rvGoals, "שגיאה בטעינת הוצאות: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onFailed(Exception e) {
                Snackbar.make(rvGoals, "שגיאה בטעינת הכנסות: " + safeErr(e), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void addToMap(HashMap<String, Double> map, String key, double delta) {
        Double cur = map.get(key);
        if (cur == null) cur = 0.0;
        map.put(key, cur + delta);
    }

    private void updateSummary(List<Goal> list) {
        int total = (list == null) ? 0 : list.size();
        int done = 0;
        if (list != null) {
            for (Goal g : list) {
                if (g != null && g.isDone()) done++;
            }
        }
        tvGoalsSummary.setText(total + " יעדים • " + done + " הושגו");
    }

    private String safeType(String type) {
        if (type == null || type.trim().isEmpty()) return Goal.TYPE_SAVINGS;
        return type.trim();
    }

    // ============================================================
    // ADD GOAL DIALOG
    // ============================================================
    private void showAddGoalDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_goal, null);

        TextInputEditText etName = view.findViewById(R.id.etGoalName);
        TextInputEditText etTarget = view.findViewById(R.id.etTarget);
        TextInputEditText etDeadline = view.findViewById(R.id.etDeadline);

        TextInputLayout inputBudgetCategory = view.findViewById(R.id.inputBudgetCategory);
        MaterialAutoCompleteTextView actBudgetCategory = view.findViewById(R.id.actBudgetCategory);

        TextInputLayout inputBaseAmount = view.findViewById(R.id.inputBaseAmount);
        TextInputEditText etBaseAmount = view.findViewById(R.id.etBaseAmount);

        com.google.android.material.button.MaterialButtonToggleGroup toggle =
                view.findViewById(R.id.toggleGoalType);

        // ---- default = savings
        toggle.check(R.id.btnTypeSavings);
        inputBaseAmount.setVisibility(View.VISIBLE);
        inputBudgetCategory.setVisibility(View.GONE);
        etDeadline.setText("");
        etDeadline.setError(null);

        // ---- Budget category dropdown: בחירה בלבד (ללא הקלדה)
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                expenseCategories
        );
        actBudgetCategory.setAdapter(catAdapter);
        actBudgetCategory.setKeyListener(null);                 // אין הקלדה
        actBudgetCategory.setOnClickListener(v -> actBudgetCategory.showDropDown()); // תמיד דרופדאון

        // ---- DatePicker: רק לחיסכון
        final long[] deadlineMillis = {0L};
        etDeadline.setFocusable(false);
        etDeadline.setOnClickListener(v -> {
            if (toggle.getCheckedButtonId() != R.id.btnTypeSavings) return;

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

        // ---- toggle UI
        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;

            if (checkedId == R.id.btnTypeSavings) {
                inputBaseAmount.setVisibility(View.VISIBLE);
                inputBudgetCategory.setVisibility(View.GONE);
                etDeadline.setHint("תאריך יעד");
                etDeadline.setError(null);
                etDeadline.setText("");
                deadlineMillis[0] = 0L;

            } else if (checkedId == R.id.btnTypeBudget) {
                inputBaseAmount.setVisibility(View.GONE);
                inputBudgetCategory.setVisibility(View.VISIBLE);

                // ב-budget: לא בוחרים תאריך כאן (המשתמש יבחר חודש/טווח בתפריט מסודר)
                etDeadline.setHint("לא חובה (הטווח ייבחר בהמשך)");
                etDeadline.setError(null);
                etDeadline.setText("");
                deadlineMillis[0] = 0L;
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("הוספת יעד")
                .setView(view)
                .setPositiveButton("שמור", null)
                .setNegativeButton("ביטול", (d, w) -> d.dismiss())
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {

            String uid = getUid();
            if (uid == null) {
                Toast.makeText(goals.this, "שגיאה: משתמש לא מחובר", Toast.LENGTH_LONG).show();
                return;
            }

            String name = safe(etName);
            String targetStr = safe(etTarget);

            if (name.isEmpty()) { etName.setError("נדרש שם יעד"); return; }
            if (targetStr.isEmpty()) { etTarget.setError("נדרש סכום"); return; }

            double target;
            try { target = Double.parseDouble(targetStr); }
            catch (Exception e) { etTarget.setError("סכום לא תקין"); return; }

            boolean isSavings = (toggle.getCheckedButtonId() == R.id.btnTypeSavings);
            boolean isBudget  = (toggle.getCheckedButtonId() == R.id.btnTypeBudget);

            if (isSavings) {
                // חיסכון: חייב deadline
                if (deadlineMillis[0] == 0L) {
                    etDeadline.setError("בחר תאריך יעד");
                    return;
                }

                Goal g = new Goal();
                g.setUserId(uid);
                g.setId(null);
                g.setName(name);
                g.setType(Goal.TYPE_SAVINGS);
                g.setTargetAmount(target);
                g.setDeadline(deadlineMillis[0]);
                g.setStartDate(0L);
                g.setCategoryName(null);
                g.setDone(false);

                double base = 0;
                String baseStr = safe(etBaseAmount);
                if (!baseStr.isEmpty()) {
                    try { base = Double.parseDouble(baseStr); }
                    catch (Exception e) { etBaseAmount.setError("סכום לא תקין"); return; }
                }
                g.setBaseAmount(Math.max(0, base));
                g.setCurrentAmount(0);

                DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void object) {
                        Toast.makeText(goals.this, "היעד נשמר!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        loadAllAndRender();
                    }
                    @Override public void onFailed(Exception e) {
                        Toast.makeText(goals.this, "שגיאה: " + safeErr(e), Toast.LENGTH_LONG).show();
                    }
                });

            } else if (isBudget) {
                // budget: חייב קטגוריה מהדרופדאון
                String cat = actBudgetCategory.getText() == null ? "" : actBudgetCategory.getText().toString().trim();
                if (cat.isEmpty()) {
                    actBudgetCategory.setError("בחר קטגוריה");
                    return;
                }

                // בחירת חודש/טווח ואז יצירה ושמירה
                showBudgetModePicker(uid, name, target, cat, dialog);
            }
        }));

        dialog.show();
    }

    // ============================================================
    // Budget mode picker (Monthly / Range)
    // ============================================================
    private void showBudgetModePicker(String uid, String name, double target, String category, AlertDialog parentDialog) {
        String[] options = {"חודשי", "טווח תאריכים"};

        new AlertDialog.Builder(this)
                .setTitle("יעד מגבלת הוצאה - בחירת מצב")
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        long[] range = getCurrentMonthRange();
                        createAndSaveBudgetGoal(uid, name, target, category, range[0], range[1], parentDialog);
                    } else {
                        pickBudgetRange((startMillis, endMillis) ->
                                createAndSaveBudgetGoal(uid, name, target, category, startMillis, endMillis, parentDialog)
                        );
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void createAndSaveBudgetGoal(String uid,
                                         String name,
                                         double target,
                                         String category,
                                         long startMillis,
                                         long endMillis,
                                         AlertDialog parentDialog) {

        Goal g = new Goal();
        g.setUserId(uid);
        g.setId(null);
        g.setName(name);
        g.setType(Goal.TYPE_BUDGET);
        g.setTargetAmount(target);
        g.setCategoryName(category);
        g.setBaseAmount(0);
        g.setStartDate(startMillis);
        g.setDeadline(endMillis);
        g.setDone(false);
        g.setCurrentAmount(0);

        DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
            @Override public void onCompleted(Void object) {
                Toast.makeText(goals.this, "היעד נשמר!", Toast.LENGTH_SHORT).show();
                if (parentDialog != null && parentDialog.isShowing()) parentDialog.dismiss();
                loadAllAndRender();
            }

            @Override public void onFailed(Exception e) {
                Toast.makeText(goals.this, "שגיאה: " + safeErr(e), Toast.LENGTH_LONG).show();
            }
        });
    }

    private long[] getCurrentMonthRange() {
        Calendar cal = Calendar.getInstance();

        Calendar start = Calendar.getInstance();
        start.set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), 1, 0, 0, 0);
        start.set(Calendar.MILLISECOND, 0);

        Calendar end = Calendar.getInstance();
        end.set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                cal.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59);
        end.set(Calendar.MILLISECOND, 999);

        return new long[]{start.getTimeInMillis(), end.getTimeInMillis()};
    }

    // ============================================================
    // Configure Budget (כפתור "הגדר" בכרטיס)
    // ============================================================
    private void showConfigureBudgetDialog(Goal g) {
        if (g == null || g.getId() == null) return;

        String[] options = {"חודשי", "טווח תאריכים"};

        new AlertDialog.Builder(this)
                .setTitle("הגדרת טווח ליעד: " + safeStr(g.getName(), "יעד"))
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        long[] range = getCurrentMonthRange();
                        g.setStartDate(range[0]);
                        g.setDeadline(range[1]);

                        DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
                            @Override public void onCompleted(Void object) { loadAllAndRender(); }
                            @Override public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה בשמירה: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                            }
                        });

                    } else {
                        pickBudgetRange((startMillis, endMillis) -> {
                            g.setStartDate(startMillis);
                            g.setDeadline(endMillis);

                            DatabaseService.getInstance().createNewGoal(g, new DatabaseService.DatabaseCallback<Void>() {
                                @Override public void onCompleted(Void object) { loadAllAndRender(); }
                                @Override public void onFailed(Exception e) {
                                    Snackbar.make(rvGoals, "שגיאה בשמירה: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                                }
                            });
                        });
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private interface RangeCallback {
        void onPicked(long startMillis, long endMillis);
    }

    private void pickBudgetRange(@NonNull RangeCallback cb) {
        Calendar now = Calendar.getInstance();
        final long[] startMillis = {0L};

        DatePickerDialog startDialog = new DatePickerDialog(
                this,
                (dp, y, m, day) -> {
                    Calendar start = Calendar.getInstance();
                    start.set(y, m, day, 0, 0, 0);
                    start.set(Calendar.MILLISECOND, 0);
                    startMillis[0] = start.getTimeInMillis();

                    DatePickerDialog endDialog = new DatePickerDialog(
                            this,
                            (dp2, y2, m2, day2) -> {
                                Calendar end = Calendar.getInstance();
                                end.set(y2, m2, day2, 23, 59, 59);
                                end.set(Calendar.MILLISECOND, 999);
                                long endMillis = end.getTimeInMillis();

                                if (endMillis < startMillis[0]) {
                                    Toast.makeText(this, "תאריך סיום חייב להיות אחרי תאריך התחלה", Toast.LENGTH_LONG).show();
                                    return;
                                }

                                cb.onPicked(startMillis[0], endMillis);
                            },
                            now.get(Calendar.YEAR),
                            now.get(Calendar.MONTH),
                            now.get(Calendar.DAY_OF_MONTH)
                    );

                    endDialog.show();
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
        );

        startDialog.show();
    }

    // ============================================================
    // preload categories for budget (base 10 + user categories)
    // ============================================================
    private void preloadExpenseCategories(String uid) {
        expenseCategories.clear();

        // סט בסיס מצומצם עד 10
        expenseCategories.add("מזון");
        expenseCategories.add("רכב");
        expenseCategories.add("בילויים");
        expenseCategories.add("בריאות");
        expenseCategories.add("לימודים");
        expenseCategories.add("דיור");
        expenseCategories.add("חשבונות");
        expenseCategories.add("ביגוד");
        expenseCategories.add("נסיעות");
        expenseCategories.add("אחר");

        DatabaseService.getInstance().getCategoryList(uid, "expense", new DatabaseService.DatabaseCallback<List<Category>>() {
            @Override
            public void onCompleted(List<Category> list) {
                if (list != null) {
                    for (Category c : list) {
                        if (c == null || c.getName() == null) continue;
                        String n = c.getName().trim();
                        if (n.isEmpty()) continue;
                        if (!expenseCategories.contains(n)) expenseCategories.add(0, n);
                    }
                }
            }

            @Override
            public void onFailed(Exception e) {
                // נשאר עם הבסיס
            }
        });
    }

    // ============================================================
    // deposit/withdraw for savings only
    // ============================================================
    private void showMoneyDialog(Goal goal, boolean isDeposit) {
        if (goal == null || goal.getId() == null) return;

        View v = LayoutInflater.from(this).inflate(R.layout.dialog_money_amount, null);
        TextInputEditText etAmount = v.findViewById(R.id.etMoneyAmount);

        String title = isDeposit ? "הפקדה ליעד" : "משיכה מהיעד";

        new AlertDialog.Builder(this)
                .setTitle(title + ": " + safeStr(goal.getName(), "יעד"))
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
                        in.setSource("הפקדה ליעד: " + safeStr(goal.getName(), "יעד"));
                        in.setAmount(Math.abs(amount));
                        in.setDate(now);
                        in.setGoalId(goal.getId());

                        DatabaseService.getInstance().newIncome(in, new DatabaseService.DatabaseCallback<Void>() {
                            @Override public void onCompleted(Void object) { loadAllAndRender(); }
                            @Override public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה בהפקדה: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                            }
                        });

                    } else {
                        Expense ex = new Expense();
                        ex.setId(null);
                        ex.setUserId(uid);
                        ex.setTitle("משיכה מיעד: " + safeStr(goal.getName(), "יעד"));
                        ex.setCategory("יעדים");
                        ex.setAmount(Math.abs(amount));
                        ex.setDate(now);
                        ex.setGoalId(goal.getId());

                        DatabaseService.getInstance().newExpense(ex, new DatabaseService.DatabaseCallback<Void>() {
                            @Override public void onCompleted(Void object) { loadAllAndRender(); }
                            @Override public void onFailed(Exception e) {
                                Snackbar.make(rvGoals, "שגיאה במשיכה: " + safeErr(e), Snackbar.LENGTH_LONG).show();
                            }
                        });
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    // ============================================================
    // delete goal
    // ============================================================
    private void confirmDelete(Goal g) {
        if (g == null) return;

        String name = safeStr(g.getName(), "יעד");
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
                Snackbar.make(rvGoals, "שגיאה במחיקה: " + safeErr(e), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    // ============================================================
    // small helpers
    // ============================================================
    private String safe(TextInputEditText et) {
        if (et == null || et.getText() == null) return "";
        return et.getText().toString().trim();
    }

    private String safeStr(String s, String fallback) {
        if (s == null) return fallback;
        s = s.trim();
        return s.isEmpty() ? fallback : s;
    }

    private boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String safeErr(Exception e) {
        if (e == null) return "";
        String m = e.getMessage();
        return (m == null) ? "" : m;
    }
}
