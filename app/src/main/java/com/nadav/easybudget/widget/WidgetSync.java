package com.nadav.easybudget.widget;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Income;

import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WidgetSync {

    private static final String SETTINGS_PREFS = "easybudget_settings";
    private static final String KEY_MONTHLY_BUDGET = "monthly_budget";

    private static WidgetSync instance;

    private final ExecutorService bg = Executors.newSingleThreadExecutor();

    private ValueEventListener expListener;
    private ValueEventListener incListener;

    private Query expQuery;
    private Query incQuery;

    private volatile double monthExpenses = 0;
    private volatile double monthIncomes = 0;
    private volatile boolean started = false;

    private WidgetSync() {}

    @NonNull
    public static synchronized WidgetSync getInstance() {
        if (instance == null) instance = new WidgetSync();
        return instance;
    }

    public synchronized void start(@NonNull Context context) {
        if (started) return;
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        long[] range = monthRange();
        long from = range[0];
        long to = range[1]; // inclusive

        expQuery = FirebaseDatabase.getInstance()
                .getReference("expenses")
                .child(uid)
                .orderByChild("date")
                .startAt(from)
                .endAt(to);

        incQuery = FirebaseDatabase.getInstance()
                .getReference("incomes")
                .child(uid)
                .orderByChild("date")
                .startAt(from)
                .endAt(to);

        try { expQuery.keepSynced(true); } catch (Throwable ignored) {}
        try { incQuery.keepSynced(true); } catch (Throwable ignored) {}

        expListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                bg.execute(() -> {
                    double sum = 0;
                    for (DataSnapshot child : snapshot.getChildren()) {
                        Expense e = child.getValue(Expense.class);
                        if (e == null) continue;
                        sum += Math.abs(e.getAmount());
                    }
                    monthExpenses = sum;
                    persistAndUpdateWidget(context);
                });
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };

        incListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                bg.execute(() -> {
                    double sum = 0;
                    for (DataSnapshot child : snapshot.getChildren()) {
                        Income i = child.getValue(Income.class);
                        if (i == null) continue;
                        sum += Math.abs(i.getAmount());
                    }
                    monthIncomes = sum;
                    persistAndUpdateWidget(context);
                });
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };

        expQuery.addValueEventListener(expListener);
        incQuery.addValueEventListener(incListener);

        started = true;
        persistAndUpdateWidget(context);
    }

    public synchronized void stop() {
        started = false;
        if (expQuery != null && expListener != null) expQuery.removeEventListener(expListener);
        if (incQuery != null && incListener != null) incQuery.removeEventListener(incListener);
        expQuery = null;
        incQuery = null;
        expListener = null;
        incListener = null;
    }

    private void persistAndUpdateWidget(@NonNull Context context) {
        double budget = readMonthlyBudget(context);
        WidgetSummaryStore.save(context, monthExpenses, monthIncomes, budget, System.currentTimeMillis());
        BudgetWidgetProvider.requestUpdate(context);
    }

    private double readMonthlyBudget(@NonNull Context context) {
        SharedPreferences prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE);
        return prefs.getFloat(KEY_MONTHLY_BUDGET, 0f);
    }

    private long[] monthRange() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long from = cal.getTimeInMillis();

        cal.add(Calendar.MONTH, 1);
        long toExclusive = cal.getTimeInMillis();
        long toInclusive = toExclusive - 1;

        return new long[]{from, toInclusive};
    }
}
