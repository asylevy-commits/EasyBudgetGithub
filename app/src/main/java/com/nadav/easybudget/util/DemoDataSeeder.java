package com.nadav.easybudget.util;

import android.util.Log;

import com.nadav.easybudget.model.Category;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Goal;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * One-time demo data seeder for diana6@gmail.com.
 *
 * Entry point: {@link #seedDemoDataIfNeeded(String, Runnable)}
 * Migration:   {@link #migrateCategoryBudgets(String, Runnable)}
 *
 * Call from mabat_al ONLY after verifying the current user's email is diana6@gmail.com.
 */
public class DemoDataSeeder {

    private static final String TAG = "DemoDataSeeder";

    // ─────────────────────────────────────────────────────────────────────────
    // Public entry points
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Seeds demo data if and only if the user has fewer than 20 existing expenses.
     * Safe to call repeatedly — idempotent once fully seeded.
     */
    public static void seedDemoDataIfNeeded(String uid, Runnable onComplete) {
        if (uid == null || uid.isEmpty()) {
            Log.w(TAG, "uid is null — skipping seed");
            runCallback(onComplete);
            return;
        }

        DatabaseService.getInstance().getExpenseList(uid,
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {
                        int count = (expenses == null) ? 0 : expenses.size();

                        if (count >= 20) {
                            Log.d(TAG, "Full data already exists (" + count
                                    + " expenses). Skipping seed.");
                            runCallback(onComplete);
                            return;
                        }
                        if (count > 0) {
                            Log.d(TAG, "Partial data found (" + count
                                    + " expenses < 20). Re-seeding.");
                        } else {
                            Log.d(TAG, "No expenses found. Seeding demo data for " + uid);
                        }
                        performSeeding(uid, onComplete);
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Log.w(TAG, "Could not read expense list (" + e.getMessage()
                                + "). Skipping seed to avoid duplicates.");
                        runCallback(onComplete);
                    }
                });
    }

    /**
     * Migrates existing expense categories to add budget amounts when budget == 0.
     * Idempotent: only writes a category if its budget is currently 0 and a
     * default is known for its name. Safe to call on every app launch for diana6.
     */
    public static void migrateCategoryBudgets(String uid, Runnable onComplete) {
        if (uid == null || uid.isEmpty()) { runCallback(onComplete); return; }

        DatabaseService.getInstance().getCategoryList(uid, "expense",
                new DatabaseService.DatabaseCallback<List<Category>>() {
                    @Override
                    public void onCompleted(List<Category> cats) {
                        if (cats == null || cats.isEmpty()) {
                            runCallback(onComplete);
                            return;
                        }

                        List<Category> toUpdate = new ArrayList<>();
                        for (Category c : cats) {
                            if (c == null) continue;
                            // Skip if id is missing (can't write back safely)
                            if (c.getId() == null || c.getId().trim().isEmpty()) continue;
                            // Only update if budget is not yet set
                            if (c.getBudget() <= 0 && c.getName() != null) {
                                double b = defaultBudget(c.getName());
                                if (b > 0) {
                                    c.setBudget(b);
                                    toUpdate.add(c);
                                }
                            }
                        }

                        if (toUpdate.isEmpty()) {
                            Log.d(TAG, "Category budgets already migrated.");
                            runCallback(onComplete);
                            return;
                        }

                        Log.d(TAG, "Migrating " + toUpdate.size()
                                + " categories to add budgets.");
                        processCategoriesSequentially(uid, toUpdate, 0, onComplete);
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Log.w(TAG, "migrateCategoryBudgets failed: " + e.getMessage());
                        runCallback(onComplete);
                    }
                });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Seeding orchestration
    // ─────────────────────────────────────────────────────────────────────────

    private static void performSeeding(String uid, Runnable onComplete) {
        seedCategories(uid, () ->
                seedExpenses(uid, () ->
                        seedIncomes(uid, () ->
                                seedGoals(uid, () -> {
                                    Log.d(TAG, "Demo data seeding complete.");
                                    runCallback(onComplete);
                                }))));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Categories
    // ─────────────────────────────────────────────────────────────────────────

    private static void seedCategories(String uid, Runnable onNext) {
        List<Category> list = new ArrayList<>();

        // Expense categories — each has a monthly budget
        list.add(category("אוכל",     "expense", 1200));
        list.add(category("סופר",     "expense",  800));
        list.add(category("תחבורה",   "expense",  500));
        list.add(category("בגדים",    "expense",  400));
        list.add(category("משחקים",   "expense",  300));
        list.add(category("תשלומים",  "expense",  250));
        list.add(category("הזמנות",   "expense",  400));
        list.add(category("לימודים",  "expense",  200));
        list.add(category("קבוע",     "expense",  600));
        list.add(category("בריאות",   "expense",  250));

        // Income categories — no budget concept
        list.add(category("משכורת",        "income", 0));
        list.add(category("טיפים",         "income", 0));
        list.add(category("החזר",          "income", 0));
        list.add(category("מתנה",          "income", 0));
        list.add(category("בונוס",         "income", 0));
        list.add(category("עבודה צדדית",   "income", 0));

        processCategoriesSequentially(uid, list, 0, onNext);
    }

    private static void processCategoriesSequentially(String uid, List<Category> cats,
                                                       int idx, Runnable onDone) {
        if (idx >= cats.size()) { onDone.run(); return; }

        Category cat = cats.get(idx);
        DatabaseService.getInstance().createOrUpdateCategory(uid, cat,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void v) {
                        processCategoriesSequentially(uid, cats, idx + 1, onDone);
                    }
                    @Override public void onFailed(Exception e) {
                        Log.w(TAG, "category failed: " + cat.getName()
                                + " — " + e.getMessage());
                        processCategoriesSequentially(uid, cats, idx + 1, onDone);
                    }
                });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Expenses
    // ─────────────────────────────────────────────────────────────────────────

    private static void seedExpenses(String uid, Runnable onNext) {
        long now     = System.currentTimeMillis();
        long oneHour = 3_600_000L;
        long oneDay  = 86_400_000L;

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long mStart = cal.getTimeInMillis();

        List<Expense> expenses = new ArrayList<>();

        // ── This week (also within current month) ───────────────────────────
        expenses.add(expense(uid, "קפה בצהריים",    "אוכל",     45,  clamp(now - 1 * oneHour, mStart, now)));
        expenses.add(expense(uid, "נסיעה באוטובוס", "תחבורה",   8.5, clamp(now - 3 * oneHour, mStart, now)));
        expenses.add(expense(uid, "עמלה בנק",       "תשלומים",  15,  clamp(now - 5 * oneHour, mStart, now)));

        // ── This month — all 10 categories covered ───────────────────────────
        expenses.add(expense(uid, "קפה בוקר",              "אוכל",      17,  clamp(mStart +  4 * oneHour, mStart, now)));
        expenses.add(expense(uid, "קניות שבועיות",         "סופר",     186,  clamp(mStart +  8 * oneHour, mStart, now)));
        expenses.add(expense(uid, "אוטובוס + תחבורה",      "תחבורה",    18,  clamp(mStart + 12 * oneHour, mStart, now)));
        expenses.add(expense(uid, "עמלת בנק חודשי",       "תשלומים",   25,  clamp(mStart + 16 * oneHour, mStart, now)));
        expenses.add(expense(uid, "קניית משחק PS5",        "משחקים",   199,  clamp(mStart + 20 * oneHour, mStart, now)));
        expenses.add(expense(uid, "ספרי לימוד",            "לימודים",   85,  clamp(mStart + 26 * oneHour, mStart, now)));
        expenses.add(expense(uid, "Netflix חודשי",         "הזמנות",    55,  clamp(mStart + 32 * oneHour, mStart, now)));
        expenses.add(expense(uid, "חשמל חודש",             "קבוע",     320,  clamp(mStart + 38 * oneHour, mStart, now)));
        expenses.add(expense(uid, "חולצה חדשה",            "בגדים",    149,  clamp(mStart + 44 * oneHour, mStart, now)));
        expenses.add(expense(uid, "תרופות מבית מרקחת",     "בריאות",    63,  clamp(mStart + 50 * oneHour, mStart, now)));
        expenses.add(expense(uid, "ארוחת ערב במסעדה",      "אוכל",      95,  clamp(mStart + 56 * oneHour, mStart, now)));
        expenses.add(expense(uid, "דלק",                   "תחבורה",   220,  clamp(mStart + 62 * oneHour, mStart, now)));
        expenses.add(expense(uid, "פיצה להביא",            "הזמנות",    45,  clamp(mStart + 68 * oneHour, mStart, now)));
        expenses.add(expense(uid, "אינטרנט חודשי",         "קבוע",      80,  clamp(mStart + 74 * oneHour, mStart, now)));
        expenses.add(expense(uid, "ירקות ופירות",          "סופר",      65,  clamp(mStart + 80 * oneHour, mStart, now)));
        expenses.add(expense(uid, "ארוחת בוקר",           "אוכל",      35,  clamp(mStart + 86 * oneHour, mStart, now)));
        expenses.add(expense(uid, "דמי ספורט חודשי",      "בריאות",   120,  clamp(mStart + 92 * oneHour, mStart, now)));
        expenses.add(expense(uid, "קורס אונליין",          "לימודים",  150,  clamp(mStart + 98 * oneHour, mStart, now)));
        expenses.add(expense(uid, "משחק אונליין",          "משחקים",    50,  clamp(mStart + 104 * oneHour, mStart, now)));

        // ── Historical (previous month and earlier — visible in "הכל") ───────
        expenses.add(expense(uid, "נעליים ספורט",          "בגדים",    299,  now - 14 * oneDay));
        expenses.add(expense(uid, "ביטוח רכב",             "תשלומים",  180,  now - 18 * oneDay));
        expenses.add(expense(uid, "DLC למשחק",             "משחקים",    35,  now - 22 * oneDay));
        expenses.add(expense(uid, "טיקט קולנוע",           "הזמנות",    42,  now - 25 * oneDay));
        expenses.add(expense(uid, "נסיעה ברכבת",           "תחבורה",    60,  now - 28 * oneDay));
        expenses.add(expense(uid, "ארוחת שישי",            "אוכל",     180,  now - 32 * oneDay));
        expenses.add(expense(uid, "ארנונה",                "קבוע",     280,  now - 36 * oneDay));
        expenses.add(expense(uid, "ג'ינס חדש",             "בגדים",    249,  now - 40 * oneDay));
        expenses.add(expense(uid, "קניות חודשיות",         "סופר",     240,  now - 45 * oneDay));
        expenses.add(expense(uid, "ביקור רופא שיניים",     "בריאות",   350,  now - 50 * oneDay));
        expenses.add(expense(uid, "ספרי לימוד סמסטר",     "לימודים",   95,  now - 55 * oneDay));

        createExpensesSequentially(uid, expenses, 0, onNext);
    }

    /** Clamps {@code t} to [mStart+1h, now-1min] — keeps expense in current month. */
    private static long clamp(long t, long mStart, long now) {
        if (t < mStart) t = mStart + 3_600_000L;
        if (t >= now)   t = now   - 60_000L;
        return t;
    }

    private static void createExpensesSequentially(String uid, List<Expense> exps,
                                                    int idx, Runnable onDone) {
        if (idx >= exps.size()) { onDone.run(); return; }

        Expense exp = exps.get(idx);
        DatabaseService.getInstance().newExpense(exp,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void v) {
                        createExpensesSequentially(uid, exps, idx + 1, onDone);
                    }
                    @Override public void onFailed(Exception e) {
                        Log.w(TAG, "expense failed: " + exp.getTitle()
                                + " — " + e.getMessage());
                        createExpensesSequentially(uid, exps, idx + 1, onDone);
                    }
                });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Incomes
    // ─────────────────────────────────────────────────────────────────────────

    private static void seedIncomes(String uid, Runnable onNext) {
        long now    = System.currentTimeMillis();
        long oneDay = 86_400_000L;

        List<Income> incomes = new ArrayList<>();
        incomes.add(income(uid, "משכורת",      3500, now -  5 * oneDay));
        incomes.add(income(uid, "עבודה צדדית",  450, now - 12 * oneDay));
        incomes.add(income(uid, "מתנה",         200, now - 18 * oneDay));
        incomes.add(income(uid, "החזר",          85, now - 22 * oneDay));
        incomes.add(income(uid, "בונוס",        800, now - 35 * oneDay));
        incomes.add(income(uid, "עבודה צדדית",  200, now - 50 * oneDay));

        createIncomesSequentially(uid, incomes, 0, onNext);
    }

    private static void createIncomesSequentially(String uid, List<Income> incs,
                                                   int idx, Runnable onDone) {
        if (idx >= incs.size()) { onDone.run(); return; }

        Income inc = incs.get(idx);
        DatabaseService.getInstance().newIncome(inc,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void v) {
                        createIncomesSequentially(uid, incs, idx + 1, onDone);
                    }
                    @Override public void onFailed(Exception e) {
                        Log.w(TAG, "income failed: " + inc.getSource()
                                + " — " + e.getMessage());
                        createIncomesSequentially(uid, incs, idx + 1, onDone);
                    }
                });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Goals  (savings only — category budgets are now on the Category model)
    // ─────────────────────────────────────────────────────────────────────────

    private static void seedGoals(String uid, Runnable onNext) {
        long now      = System.currentTimeMillis();
        long oneMonth = 30L * 86_400_000L;

        List<Goal> goals = new ArrayList<>();

        Goal phone = new Goal();
        phone.setName("טלפון חדש");
        phone.setType("savings");
        phone.setTargetAmount(3500);
        phone.setCurrentAmount(1200);
        phone.setBaseAmount(0);
        phone.setStartDate(now - oneMonth);
        phone.setDeadline(now + oneMonth * 2);
        phone.setDone(false);
        goals.add(phone);

        Goal vacation = new Goal();
        vacation.setName("חופשה בחול");
        vacation.setType("savings");
        vacation.setTargetAmount(2500);
        vacation.setCurrentAmount(800);
        vacation.setBaseAmount(0);
        vacation.setStartDate(now - oneMonth);
        vacation.setDeadline(now + oneMonth * 2);
        vacation.setDone(false);
        goals.add(vacation);

        createGoalsSequentially(uid, goals, 0, onNext);
    }

    private static void createGoalsSequentially(String uid, List<Goal> goals,
                                                 int idx, Runnable onDone) {
        if (idx >= goals.size()) { onDone.run(); return; }

        Goal goal = goals.get(idx);
        goal.setUserId(uid);
        DatabaseService.getInstance().createNewGoal(goal,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override public void onCompleted(Void v) {
                        createGoalsSequentially(uid, goals, idx + 1, onDone);
                    }
                    @Override public void onFailed(Exception e) {
                        Log.w(TAG, "goal failed: " + goal.getName()
                                + " — " + e.getMessage());
                        createGoalsSequentially(uid, goals, idx + 1, onDone);
                    }
                });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Builder helpers
    // ─────────────────────────────────────────────────────────────────────────

    private static Expense expense(String uid, String title, String category,
                                   double amount, long date) {
        Expense e = new Expense();
        e.setUserId(uid);
        e.setTitle(title);
        e.setCategory(category);
        e.setAmount(amount);
        e.setDate(date);
        return e;
    }

    private static Income income(String uid, String source, double amount, long date) {
        Income i = new Income();
        i.setUserId(uid);
        i.setSource(source);
        i.setAmount(amount);
        i.setDate(date);
        return i;
    }

    private static Category category(String name, String type, double budget) {
        Category c = new Category();
        c.setName(name);
        c.setIcon("ic_category");
        c.setType(type);
        c.setBudget(budget);
        return c;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Default budgets for migration
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns the canonical default monthly budget for well-known category names.
     * Returns 0 for unknown names — those are left without a budget.
     */
    private static double defaultBudget(String name) {
        if (name == null) return 0;
        switch (name.trim()) {
            case "אוכל":     return 1200;
            case "סופר":     return  800;
            case "תחבורה":   return  500;
            case "בגדים":    return  400;
            case "משחקים":   return  300;
            case "תשלומים":  return  250;
            case "הזמנות":   return  400;
            case "לימודים":  return  200;
            case "קבוע":     return  600;
            case "בריאות":   return  250;
            default:          return    0;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utilities
    // ─────────────────────────────────────────────────────────────────────────

    private static void runCallback(Runnable r) {
        if (r != null) r.run();
    }
}
