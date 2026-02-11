package com.nadav.easybudget.repositories;

import androidx.annotation.NonNull;

import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.services.DatabaseService;

import java.util.List;

public class ExpensesRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String message);
    }

    public void fetchExpenses(@NonNull String uid, @NonNull Callback<List<Expense>> callback) {
        DatabaseService.getInstance().getExpenseList(uid, new DatabaseService.DatabaseCallback<List<Expense>>() {
            @Override
            public void onCompleted(List<Expense> list) {
                callback.onSuccess(list);
            }

            @Override
            public void onFailed(Exception e) {
                callback.onError("שגיאה בטעינת הוצאות: " + (e != null ? e.getMessage() : ""));
            }
        });
    }
}
