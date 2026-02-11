package com.nadav.easybudget.ui.viewmodel;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.nadav.easybudget.adapters.CategoryTotalsAdapter;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.repositories.ExpensesRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class ExpensesViewModel extends ViewModel {

    public enum Filter { MONTH, WEEK, ALL }

    public static class UiState {
        public boolean loading;
        public String periodTitle;
        public double total;
        public List<CategoryTotalsAdapter.CategoryRow> rows;
        public String errorMessage;
    }

    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(new UiState());

    private final ExpensesRepository repo = new ExpensesRepository();

    private String uid;
    private Filter currentFilter = Filter.MONTH;

    private List<Expense> allExpenses = new ArrayList<>();

    public LiveData<UiState> getUiState() {
        return uiState;
    }

    public void init(@NonNull String uid) {
        this.uid = uid;
        // ברירת מחדל
        currentFilter = Filter.MONTH;
        publishLoading(false, null);
    }

    public void setFilter(Filter filter) {
        currentFilter = filter;
        recomputeAndPublish(null);
    }

    public void refresh() {
        if (uid == null || uid.trim().isEmpty()) {
            publishError("שגיאה: משתמש לא מחובר");
            return;
        }

        publishLoading(true, null);

        repo.fetchExpenses(uid, new ExpensesRepository.Callback<List<Expense>>() {
            @Override
            public void onSuccess(List<Expense> data) {
                allExpenses = (data == null) ? new ArrayList<>() : data;
                recomputeAndPublish(null);
            }

            @Override
            public void onError(String message) {
                allExpenses = new ArrayList<>();
                recomputeAndPublish(message == null ? "שגיאה בטעינת הוצאות" : message);
            }
        });
    }

    // ==========================
    // Logic (no UI)
    // ==========================

    private void recomputeAndPublish(String error) {
        UiState s = new UiState();
        s.loading = false;

        long now = System.currentTimeMillis();
        long from;

        if (currentFilter == Filter.WEEK) {
            from = now - (7L * 24 * 60 * 60 * 1000);
            s.periodTitle = "סיכום השבוע";
        } else if (currentFilter == Filter.MONTH) {
            from = now - (30L * 24 * 60 * 60 * 1000);
            s.periodTitle = "סיכום החודש";
        } else {
            from = 0L;
            s.periodTitle = "סיכום כל הזמנים";
        }

        List<Expense> filtered = new ArrayList<>();
        for (Expense e : allExpenses) {
            if (e == null) continue;
            if (e.getDate() >= from) filtered.add(e);
        }

        HashMap<String, Double> byCategory = new HashMap<>();
        double total = 0;

        for (Expense e : filtered) {
            String cat = e.getCategory();
            if (cat == null || cat.trim().isEmpty()) cat = "אחר";

            double amount = e.getAmount();
            if (amount < 0) amount = Math.abs(amount);

            total += amount;
            byCategory.put(cat, byCategory.getOrDefault(cat, 0.0) + amount);
        }

        List<CategoryTotalsAdapter.CategoryRow> rows = new ArrayList<>();
        for (String cat : byCategory.keySet()) {
            double sum = byCategory.get(cat);
            int percent = total == 0 ? 0 : (int) Math.round((sum / total) * 100);
            rows.add(new CategoryTotalsAdapter.CategoryRow(cat, sum, percent));
        }

        Collections.sort(rows, (a, b) -> Double.compare(b.amount, a.amount));

        s.total = total;
        s.rows = rows;
        s.errorMessage = error;

        uiState.postValue(s);
    }

    private void publishLoading(boolean loading, String error) {
        UiState s = new UiState();
        s.loading = loading;
        s.periodTitle = (currentFilter == Filter.WEEK) ? "סיכום השבוע"
                : (currentFilter == Filter.ALL) ? "סיכום כל הזמנים"
                : "סיכום החודש";
        s.total = 0;
        s.rows = new ArrayList<>();
        s.errorMessage = error;
        uiState.postValue(s);
    }

    private void publishError(String msg) {
        publishLoading(false, msg);
    }
}
