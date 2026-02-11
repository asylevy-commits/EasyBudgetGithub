package com.nadav.easybudget.work;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Alert;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.services.DatabaseService;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class SmartAlertWorker extends Worker {

    private static final String CHANNEL_ID = "smart_alerts_channel";

    private static final String PREFS = "easybudget_settings";
    private static final String KEY_MONTHLY_BUDGET = "monthly_budget";
    private static final String KEY_SMART_ENABLED = "smart_enabled";
    private static final String KEY_SMART_THRESHOLD_PERCENT = "smart_threshold_percent";

    private static final String KEY_LAST_BUDGET_WARN_AT = "smart_last_budget_warn_at";
    private static final String KEY_LAST_BUDGET_WARN_BUCKET = "smart_last_budget_warn_bucket";

    private static final String KEY_LAST_UNUSUAL_AT = "smart_last_unusual_at";
    private static final String KEY_LAST_UNUSUAL_EXPENSE_ID = "smart_last_unusual_expense_id";

    private static final String KEY_LAST_CATEGORY_WARN_AT = "smart_last_category_warn_at";
    private static final String KEY_LAST_CATEGORY_WARN_CAT = "smart_last_category_warn_cat";

    private static final String KEY_LAST_BURN_WARN_AT = "smart_last_burn_warn_at";
    private static final String KEY_LAST_BURN_WARN_BUCKET = "smart_last_burn_warn_bucket";

    private static final long COOLDOWN_BUDGET_WARN_MS = 6L * 60L * 60L * 1000L;
    private static final long COOLDOWN_UNUSUAL_MS     = 12L * 60L * 60L * 1000L;
    private static final long COOLDOWN_CATEGORY_MS    = 12L * 60L * 60L * 1000L;
    private static final long COOLDOWN_BURN_MS        = 12L * 60L * 60L * 1000L;

    public SmartAlertWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {

        String userId = getInputData().getString("userId");
        if (userId == null) userId = getInputData().getString("uid");
        if (userId == null || userId.trim().isEmpty()) return Result.success();

        final Context ctx = getApplicationContext();
        final SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (!prefs.getBoolean(KEY_SMART_ENABLED, true)) return Result.success();

        float monthlyBudget = prefs.getFloat(KEY_MONTHLY_BUDGET, 2000f);
        int thresholdPercent = prefs.getInt(KEY_SMART_THRESHOLD_PERCENT, 80);

        long[] range = currentMonthRange();
        long monthStart = range[0];
        long monthEndInclusive = range[1];

        List<Expense> monthExpenses = fetchMonthExpensesWithFallback(userId, monthStart, monthEndInclusive);
        if (monthExpenses == null) return Result.retry();

        double totalMonth = 0;
        for (Expense e : monthExpenses) totalMonth += Math.abs(e.getAmount());

        // 0) Burn rate
        if (monthlyBudget > 0 && totalMonth > 0) {
            BurnInfo burn = computeBurnInfo(totalMonth);
            if (burn.daysElapsed >= 2) {
                double projected = burn.projectedEndOfMonth;
                int projectedPercent = (int) Math.round((projected / monthlyBudget) * 100.0);
                int bucket = (projectedPercent / 5) * 5;

                boolean shouldWarn = projectedPercent >= Math.max(thresholdPercent, 90) || projected > monthlyBudget;
                if (shouldWarn) {
                    long now = System.currentTimeMillis();
                    long lastAt = prefs.getLong(KEY_LAST_BURN_WARN_AT, 0L);
                    int lastBucket = prefs.getInt(KEY_LAST_BURN_WARN_BUCKET, -1);

                    boolean cooldownPassed = (now - lastAt) >= COOLDOWN_BURN_MS;
                    boolean newBucket = bucket > lastBucket;

                    if (cooldownPassed || newBucket) {
                        String msg = String.format(Locale.getDefault(),
                                "קצב שריפה גבוה: עד עכשיו הוצאת %.0f₪ ב-%d ימים. בקצב הזה תגיע לכ-%.0f₪ בסוף החודש (%d%% מהתקציב).",
                                totalMonth, burn.daysElapsed, projected, projectedPercent
                        );
                        createAlert(userId, "BURN_RATE", msg);

                        prefs.edit()
                                .putLong(KEY_LAST_BURN_WARN_AT, now)
                                .putInt(KEY_LAST_BURN_WARN_BUCKET, bucket)
                                .apply();
                    }
                }
            }
        }

        // 1) Budget warning
        if (monthlyBudget > 0) {
            int percent = (int) Math.round((totalMonth / monthlyBudget) * 100.0);
            int bucket = (percent / 5) * 5;

            if (percent >= thresholdPercent) {
                long now = System.currentTimeMillis();
                long lastAt = prefs.getLong(KEY_LAST_BUDGET_WARN_AT, 0L);
                int lastBucket = prefs.getInt(KEY_LAST_BUDGET_WARN_BUCKET, -1);

                boolean cooldownPassed = (now - lastAt) >= COOLDOWN_BUDGET_WARN_MS;
                boolean newBucket = bucket > lastBucket;

                if (cooldownPassed || newBucket) {
                    String msg = "הגעת ל־" + percent + "% מהתקציב החודשי (" + (int) totalMonth + "₪ מתוך " + (int) monthlyBudget + "₪)";
                    createAlert(userId, "BUDGET_WARNING", msg);

                    prefs.edit()
                            .putLong(KEY_LAST_BUDGET_WARN_AT, now)
                            .putInt(KEY_LAST_BUDGET_WARN_BUCKET, bucket)
                            .apply();
                }
            }
        }

        // 2) Unusual expense
        if (!monthExpenses.isEmpty() && totalMonth > 0) {
            double avg = totalMonth / monthExpenses.size();

            Expense mostUnusual = null;
            double mostUnusualRatio = 0;

            if (avg > 0) {
                for (Expense e : monthExpenses) {
                    double amount = Math.abs(e.getAmount());
                    double r = amount / avg;
                    if (r >= 3.0 && r > mostUnusualRatio) {
                        mostUnusualRatio = r;
                        mostUnusual = e;
                    }
                }
            }

            if (mostUnusual != null) {
                long now = System.currentTimeMillis();
                long lastAt = prefs.getLong(KEY_LAST_UNUSUAL_AT, 0L);
                String lastId = prefs.getString(KEY_LAST_UNUSUAL_EXPENSE_ID, "");

                String currentId = safeId(mostUnusual);

                boolean cooldownPassed = (now - lastAt) >= COOLDOWN_UNUSUAL_MS;
                boolean newExpense = currentId != null && !currentId.equals(lastId);

                if (cooldownPassed || newExpense) {
                    String title = (mostUnusual.getTitle() != null && !mostUnusual.getTitle().trim().isEmpty())
                            ? mostUnusual.getTitle().trim()
                            : "ללא כותרת";

                    String msg = String.format(Locale.getDefault(),
                            "הוצאה חריגה: %s (%.0f₪) — פי %.1f מהממוצע החודשי",
                            title, Math.abs(mostUnusual.getAmount()), mostUnusualRatio
                    );

                    createAlert(userId, "UNUSUAL_EXPENSE", msg);

                    prefs.edit()
                            .putLong(KEY_LAST_UNUSUAL_AT, now)
                            .putString(KEY_LAST_UNUSUAL_EXPENSE_ID, currentId == null ? "" : currentId)
                            .apply();
                }
            }
        }

        // 3) Category spike
        if (monthExpenses.size() >= 6) {
            CategorySpike spike = computeCategorySpike(monthExpenses);

            if (spike != null && spike.isSpike) {
                long now = System.currentTimeMillis();
                long lastAt = prefs.getLong(KEY_LAST_CATEGORY_WARN_AT, 0L);
                String lastCat = prefs.getString(KEY_LAST_CATEGORY_WARN_CAT, "");

                boolean cooldownPassed = (now - lastAt) >= COOLDOWN_CATEGORY_MS;
                boolean newCategory = spike.categoryKey != null && !spike.categoryKey.equals(lastCat);

                boolean meaningful = spike.last7Sum >= 150;

                if (meaningful && (cooldownPassed || newCategory)) {
                    String msg = String.format(Locale.getDefault(),
                            "קפיצה בקטגוריה \"%s\": בשבוע האחרון %.0f₪ (%.0f₪/יום) לעומת מוקדם יותר החודש (%.0f₪/יום).",
                            spike.categoryLabel, spike.last7Sum, spike.last7PerDay, spike.beforePerDay
                    );

                    createAlert(userId, "CATEGORY_SPIKE", msg);

                    prefs.edit()
                            .putLong(KEY_LAST_CATEGORY_WARN_AT, now)
                            .putString(KEY_LAST_CATEGORY_WARN_CAT, spike.categoryKey == null ? "" : spike.categoryKey)
                            .apply();
                }
            }
        }

        return Result.success();
    }

    // ============================
    // ✅ FETCH WITH FALLBACK (index -> noIndex)
    // ============================

    private List<Expense> fetchMonthExpensesWithFallback(String uid, long from, long to) {
        DatabaseService db = DatabaseService.getInstance();

        // 1) try indexed query
        List<Expense> first = blockingFetchExpenses(db, true, uid, from, to);
        if (first != null) return first;

        // 2) fallback noIndex
        return blockingFetchExpenses(db, false, uid, from, to);
    }

    private List<Expense> blockingFetchExpenses(DatabaseService db, boolean indexed,
                                                String uid, long from, long to) {

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<List<Expense>> ref = new AtomicReference<>(null);
        AtomicReference<Exception> err = new AtomicReference<>(null);

        DatabaseService.DatabaseCallback<List<Expense>> cb = new DatabaseService.DatabaseCallback<List<Expense>>() {
            @Override public void onCompleted(List<Expense> object) { ref.set(object); latch.countDown(); }
            @Override public void onFailed(Exception e) { err.set(e); latch.countDown(); }
        };

        if (indexed) db.getExpenseListBetween(uid, from, to, cb);
        else db.getExpenseListBetweenNoIndex(uid, from, to, cb);

        try {
            boolean ok = latch.await(25, TimeUnit.SECONDS);
            if (!ok) return null;
            if (err.get() != null) return null;
            return ref.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    // =======================
    // Alerts + Notification
    // =======================

    private void createAlert(String userId, String type, String message) {
        DatabaseService db = DatabaseService.getInstance();

        Alert alert = new Alert(
                String.valueOf(System.currentTimeMillis()),
                userId,
                message,
                type,
                System.currentTimeMillis(),
                false
        );

        db.writeAlert(alert, null);
        sendNotification(message);
    }

    private void sendNotification(String message) {
        NotificationManager nm =
                (NotificationManager) getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);

        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Smart Alerts",
                    NotificationManager.IMPORTANCE_HIGH
            );
            nm.createNotificationChannel(ch);
        }

        NotificationCompat.Builder b = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("התראה חכמה")
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        nm.notify((int) System.currentTimeMillis(), b.build());
    }

    // =======================
    // Burn rate
    // =======================

    private BurnInfo computeBurnInfo(double totalMonthSpend) {
        Calendar now = Calendar.getInstance();
        int dayOfMonth = Math.max(1, now.get(Calendar.DAY_OF_MONTH));
        int daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH);

        double perDay = totalMonthSpend / dayOfMonth;
        double projected = perDay * daysInMonth;

        BurnInfo b = new BurnInfo();
        b.daysElapsed = dayOfMonth;
        b.daysInMonth = daysInMonth;
        b.perDay = perDay;
        b.projectedEndOfMonth = projected;
        return b;
    }

    private static class BurnInfo {
        int daysElapsed;
        int daysInMonth;
        double perDay;
        double projectedEndOfMonth;
    }

    // =======================
    // Category spike (Expense.getCategory())
    // =======================

    private CategorySpike computeCategorySpike(List<Expense> monthExpenses) {
        long now = System.currentTimeMillis();
        long last7Start = now - (7L * 24L * 60L * 60L * 1000L);

        Map<String, CatAgg> map = new HashMap<>();

        for (Expense e : monthExpenses) {
            String key = safeCategoryKey(e);
            String label = safeCategoryLabel(e);

            CatAgg agg = map.get(key);
            if (agg == null) {
                agg = new CatAgg();
                agg.key = key;
                agg.label = label;
                map.put(key, agg);
            }

            double amount = Math.abs(e.getAmount());
            long date = safeDate(e);

            if (date >= last7Start) agg.last7 += amount;
            else agg.before += amount;
        }

        Calendar cal = Calendar.getInstance();
        int dayOfMonth = Math.max(1, cal.get(Calendar.DAY_OF_MONTH));
        int daysBeforeWindow = Math.max(1, dayOfMonth - 7);

        CategorySpike best = null;

        for (CatAgg agg : map.values()) {
            double last7PerDay = agg.last7 / 7.0;
            double beforePerDay = agg.before / (double) daysBeforeWindow;

            boolean spike = beforePerDay > 0
                    ? (last7PerDay >= (beforePerDay * 2.0))
                    : (agg.last7 >= 300);

            if (!spike) continue;

            double ratio = beforePerDay > 0 ? (last7PerDay / beforePerDay) : 999;

            if (best == null || ratio > best.ratio) {
                best = new CategorySpike();
                best.categoryKey = agg.key;
                best.categoryLabel = agg.label;
                best.last7Sum = agg.last7;
                best.last7PerDay = last7PerDay;
                best.beforePerDay = beforePerDay;
                best.ratio = ratio;
                best.isSpike = true;
            }
        }

        return best;
    }

    private static class CatAgg {
        String key;
        String label;
        double last7;
        double before;
    }

    private static class CategorySpike {
        String categoryKey;
        String categoryLabel;
        double last7Sum;
        double last7PerDay;
        double beforePerDay;
        double ratio;
        boolean isSpike;
    }

    // =======================
    // Ranges
    // =======================

    private long[] currentMonthRange() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long start = cal.getTimeInMillis();

        cal.add(Calendar.MONTH, 1);
        long endExclusive = cal.getTimeInMillis();
        long endInclusive = endExclusive - 1;

        return new long[]{start, endInclusive};
    }

    // =======================
    // Safe getters (לפי Expense שלך)
    // =======================

    private long safeDate(@NonNull Expense e) {
        try { return e.getDate(); } catch (Exception ex) { return 0L; }
    }

    private String safeId(@NonNull Expense e) {
        try {
            String id = e.getId();
            if (id != null && !id.trim().isEmpty()) return id.trim();
            return safeDate(e) + "_" + Math.round(Math.abs(e.getAmount()));
        } catch (Exception ex) {
            return null;
        }
    }

    private String safeCategoryKey(@NonNull Expense e) {
        try {
            String c = e.getCategory();
            if (c != null && !c.trim().isEmpty()) return c.trim();
        } catch (Throwable ignored) {}
        return "uncategorized";
    }

    private String safeCategoryLabel(@NonNull Expense e) {
        try {
            String c = e.getCategory();
            if (c != null && !c.trim().isEmpty()) return c.trim();
        } catch (Throwable ignored) {}
        return "לא מסווג";
    }
}
