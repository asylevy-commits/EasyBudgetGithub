package com.nadav.easybudget.widget;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class WidgetSummaryStore {

    private static final String PREFS = "easybudget_widget";

    private static final String KEY_EXPENSES = "month_expenses";
    private static final String KEY_INCOMES = "month_incomes";
    private static final String KEY_BUDGET = "month_budget";
    private static final String KEY_UPDATED_AT = "updated_at";

    private WidgetSummaryStore() {}

    public static void save(@NonNull Context context,
                            double monthExpenses,
                            double monthIncomes,
                            double monthBudget,
                            long updatedAt) {

        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putFloat(KEY_EXPENSES, (float) monthExpenses)
                .putFloat(KEY_INCOMES, (float) monthIncomes)
                .putFloat(KEY_BUDGET, (float) monthBudget)
                .putLong(KEY_UPDATED_AT, updatedAt)
                .apply();
    }

    @NonNull
    public static Summary read(@NonNull Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Summary s = new Summary();
        s.monthExpenses = sp.getFloat(KEY_EXPENSES, 0f);
        s.monthIncomes = sp.getFloat(KEY_INCOMES, 0f);
        s.monthBudget = sp.getFloat(KEY_BUDGET, 0f);
        s.updatedAt = sp.getLong(KEY_UPDATED_AT, 0L);
        return s;
    }

    public static final class Summary {
        public double monthExpenses;
        public double monthIncomes;
        public double monthBudget;
        public long updatedAt;

        public double remainingBudget() {
            return monthBudget - monthExpenses;
        }

        public String updatedAtLabel() {
            if (updatedAt <= 0) return "";
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", new Locale("he", "IL"));
            return sdf.format(new Date(updatedAt));
        }
    }
}
