package com.nadav.easybudget.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.TransactionAdapter;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.List;

public class transactions extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private ChipGroup chipGroup;
    private Chip chipAll, chipExpenses, chipIncomes;
    private RecyclerView rv;
    private TextView tvEmpty;

    private TransactionAdapter adapter;

    private final List<Expense> allExpenses = new ArrayList<>();
    private final List<Income> allIncomes = new ArrayList<>();

    private enum Scope { ALL, EXPENSES, INCOMES }
    private Scope scope = Scope.ALL;

    private boolean expensesLoaded = false;
    private boolean incomesLoaded = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transactions);

        toolbar = findViewById(R.id.toolbar);
        chipGroup = findViewById(R.id.chipGroup);
        chipAll = findViewById(R.id.chipAll);
        chipExpenses = findViewById(R.id.chipExpenses);
        chipIncomes = findViewById(R.id.chipIncomes);
        rv = findViewById(R.id.rvTransactions);
        tvEmpty = findViewById(R.id.tvEmpty);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new TransactionAdapter(new TransactionAdapter.Listener() {
            @Override
            public void onClick(TransactionAdapter.TransactionItem item) {
                openForEdit(item);
            }

            @Override
            public void onLongClick(TransactionAdapter.TransactionItem item) {
                confirmDelete(item);
            }
        });

        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipExpenses) scope = Scope.EXPENSES;
            else if (id == R.id.chipIncomes) scope = Scope.INCOMES;
            else scope = Scope.ALL;

            render();
        });

        loadAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAll(); // כדי שאחרי עריכה נחזור ונראה מעודכן
    }

    private void loadAll() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "משתמש לא מחובר", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        expensesLoaded = false;
        incomesLoaded = false;
        allExpenses.clear();
        allIncomes.clear();

        DatabaseService.getInstance().getExpenseList(uid, new DatabaseService.DatabaseCallback<List<Expense>>() {
            @Override
            public void onCompleted(List<Expense> list) {
                if (list != null) allExpenses.addAll(list);
                expensesLoaded = true;
                afterLoad();
            }

            @Override
            public void onFailed(Exception e) {
                expensesLoaded = true;
                afterLoad();
            }
        });

        DatabaseService.getInstance().getIncomeList(uid, new DatabaseService.DatabaseCallback<List<Income>>() {
            @Override
            public void onCompleted(List<Income> list) {
                if (list != null) allIncomes.addAll(list);
                incomesLoaded = true;
                afterLoad();
            }

            @Override
            public void onFailed(Exception e) {
                incomesLoaded = true;
                afterLoad();
            }
        });
    }

    private void afterLoad() {
        if (!expensesLoaded || !incomesLoaded) return;
        render();
    }

    private void render() {
        List<TransactionAdapter.TransactionItem> tx = new ArrayList<>();

        if (scope == Scope.ALL || scope == Scope.EXPENSES) {
            for (Expense e : allExpenses) {
                if (e == null) continue;

                TransactionAdapter.TransactionItem t = new TransactionAdapter.TransactionItem();
                t.id = e.getId();
                t.type = "expense";
                t.title = safe(e.getTitle(), "הוצאה");
                t.category = safe(e.getCategory(), "אחר");
                t.amount = Math.abs(e.getAmount());
                t.dateMillis = e.getDate();
                tx.add(t);
            }
        }

        if (scope == Scope.ALL || scope == Scope.INCOMES) {
            for (Income i : allIncomes) {
                if (i == null) continue;

                TransactionAdapter.TransactionItem t = new TransactionAdapter.TransactionItem();
                t.id = i.getId();
                t.type = "income";
                t.title = safe(i.getSource(), "הכנסה");
                t.category = safe(i.getSource(), "אחר");
                t.amount = Math.abs(i.getAmount());
                t.dateMillis = i.getDate();
                tx.add(t);
            }
        }

        // sort by date desc
        tx.sort((a, b) -> Long.compare(b.dateMillis, a.dateMillis));

        adapter.setItems(tx);

        boolean empty = tx.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void openForEdit(TransactionAdapter.TransactionItem item) {
        if (item == null) return;

        if ("expense".equals(item.type)) {
            Intent i = new Intent(this, add_expense.class);
            i.putExtra(add_expense.EXTRA_EDIT_EXPENSE_ID, item.id);
            startActivity(i);
        } else {
            Intent i = new Intent(this, add_income.class);
            i.putExtra(add_income.EXTRA_EDIT_INCOME_ID, item.id);
            startActivity(i);
        }
    }

    private void confirmDelete(TransactionAdapter.TransactionItem item) {
        if (item == null) return;

        new AlertDialog.Builder(this)
                .setTitle("מחיקה")
                .setMessage("למחוק את הפריט הזה?")
                .setPositiveButton("מחק", (d, w) -> deleteItem(item))
                .setNegativeButton("בטל", null)
                .show();
    }

    private void deleteItem(TransactionAdapter.TransactionItem item) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        DatabaseService.DatabaseCallback<Void> cb = new DatabaseService.DatabaseCallback<Void>() {
            @Override
            public void onCompleted(Void object) {
                Toast.makeText(transactions.this, "נמחק", Toast.LENGTH_SHORT).show();
                loadAll();
            }

            @Override
            public void onFailed(Exception e) {
                Toast.makeText(transactions.this, "שגיאה: " + (e != null ? e.getMessage() : ""), Toast.LENGTH_LONG).show();
            }
        };

        if ("expense".equals(item.type)) {
            DatabaseService.getInstance().deleteExpense(uid, item.id, cb);
        } else {
            DatabaseService.getInstance().deleteIncome(uid, item.id, cb);
        }
    }

    private String safe(String s, String fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        return t.isEmpty() ? fallback : t;
    }
}
