package com.nadav.easybudget.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.CategoriesAdapter;
import com.nadav.easybudget.model.Category;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.List;

public class categories extends AppCompatActivity implements CategoriesAdapter.Listener {

    private RecyclerView rv;
    private ExtendedFloatingActionButton fab;
    private TabLayout tabLayout;
    private CategoriesAdapter adapter;

    private String currentType = "expense";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_categories);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        rv       = findViewById(R.id.rvCategories);
        fab      = findViewById(R.id.fabAddCategory);
        tabLayout= findViewById(R.id.tabLayout);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new CategoriesAdapter(new ArrayList<>(), this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        setupTabs();
        fab.setOnClickListener(v -> showCategoryDialog(null));

        currentType = "expense";
        load();
    }

    // ─────────────────────────────────────────
    // Tabs
    // ─────────────────────────────────────────

    private void setupTabs() {
        tabLayout.removeAllTabs();
        tabLayout.addTab(tabLayout.newTab().setText("הוצאות"), true);
        tabLayout.addTab(tabLayout.newTab().setText("הכנסות"));

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentType = (tab.getPosition() == 0) ? "expense" : "income";
                load();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    // ─────────────────────────────────────────
    // Load
    // ─────────────────────────────────────────

    private void load() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        DatabaseService.getInstance().getCategoryList(uid, currentType,
                new DatabaseService.DatabaseCallback<List<Category>>() {
                    @Override
                    public void onCompleted(List<Category> list) {
                        adapter.setItems(list == null ? new ArrayList<>() : list);
                    }
                    @Override
                    public void onFailed(Exception e) {
                        Toast.makeText(categories.this,
                                "שגיאה בטעינת קטגוריות", Toast.LENGTH_LONG).show();
                    }
                });
    }

    // ─────────────────────────────────────────
    // Add / Edit dialog
    // ─────────────────────────────────────────

    /**
     * Shows a dialog to add a new category (existing == null)
     * or edit an existing one (existing != null).
     */
    private void showCategoryDialog(@Nullable Category existing) {
        boolean isEditing    = (existing != null);
        boolean isIncomeType = "income".equals(currentType);

        int dpPad = Math.round(16 * getResources().getDisplayMetrics().density);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpPad, dpPad / 2, dpPad, 0);

        // ── Category name ────────────────────────────────────────────────────
        EditText etName = new EditText(this);
        etName.setHint("שם קטגוריה");
        etName.setInputType(InputType.TYPE_CLASS_TEXT);
        if (isEditing) etName.setText(existing.getName());
        layout.addView(etName);

        // ── Budget (expense categories only) ─────────────────────────────────
        EditText etBudget = null;
        if (!isIncomeType) {
            etBudget = new EditText(this);
            etBudget.setHint("תקציב חודשי (₪) — אופציונלי");
            etBudget.setInputType(
                    InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            if (isEditing && existing.getBudget() > 0) {
                double b = existing.getBudget();
                etBudget.setText((b == (long) b)
                        ? String.valueOf((long) b)
                        : String.valueOf(b));
            }
            layout.addView(etBudget);
        }

        final EditText finalEtBudget = etBudget;

        String dialogTitle = isEditing ? "עריכת קטגוריה"
                : (isIncomeType ? "הוספת קטגוריית הכנסות" : "הוספת קטגוריית הוצאות");

        new AlertDialog.Builder(this)
                .setTitle(dialogTitle)
                .setView(layout)
                .setPositiveButton(isEditing ? "שמור" : "הוסף", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this,
                                "שם קטגוריה לא יכול להיות ריק", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double budget = 0;
                    if (finalEtBudget != null) {
                        String budgetStr = finalEtBudget.getText().toString().trim();
                        if (!budgetStr.isEmpty()) {
                            try {
                                budget = Double.parseDouble(budgetStr);
                                if (budget < 0) {
                                    Toast.makeText(this,
                                            "תקציב לא יכול להיות שלילי", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                            } catch (NumberFormatException e) {
                                Toast.makeText(this,
                                        "ערך תקציב לא תקין", Toast.LENGTH_SHORT).show();
                                return;
                            }
                        }
                    }

                    String uid = FirebaseAuth.getInstance().getUid();
                    if (uid == null) return;

                    Category c = new Category();
                    // When editing, reuse the same Firebase ID so we overwrite the existing node
                    c.setId(isEditing ? existing.getId() : "");
                    c.setName(name);
                    c.setType(currentType);
                    c.setIcon("ic_category");
                    c.setBudget(budget);

                    DatabaseService.getInstance().createOrUpdateCategory(uid, c,
                            new DatabaseService.DatabaseCallback<Void>() {
                                @Override
                                public void onCompleted(Void v) { load(); }
                                @Override
                                public void onFailed(Exception e) {
                                    Toast.makeText(categories.this,
                                            isEditing ? "שגיאה בעדכון" : "שגיאה בהוספה",
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("בטל", null)
                .show();
    }

    // ─────────────────────────────────────────
    // CategoriesAdapter.Listener
    // ─────────────────────────────────────────

    @Override
    public void onEdit(Category c) {
        showCategoryDialog(c);   // now actually edits the passed category
    }

    @Override
    public void onDelete(Category c) {
        new AlertDialog.Builder(this)
                .setTitle("מחיקת קטגוריה")
                .setMessage("למחוק את הקטגוריה \"" + c.getName() + "\"?")
                .setPositiveButton("מחק", (d, w) -> {
                    String uid = FirebaseAuth.getInstance().getUid();
                    if (uid == null) return;

                    DatabaseService.getInstance().deleteCategory(uid, c,
                            new DatabaseService.DatabaseCallback<Void>() {
                                @Override
                                public void onCompleted(Void v) { load(); }
                                @Override
                                public void onFailed(Exception e) {
                                    Toast.makeText(categories.this,
                                            "שגיאה במחיקה", Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("בטל", null)
                .show();
    }
}
