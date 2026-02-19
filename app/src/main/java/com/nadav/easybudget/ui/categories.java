package com.nadav.easybudget.ui;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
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

    // "expense" / "income"
    private String currentType = "expense";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_categories);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        rv = findViewById(R.id.rvCategories);
        fab = findViewById(R.id.fabAddCategory);
        tabLayout = findViewById(R.id.tabLayout);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new CategoriesAdapter(new ArrayList<>(), this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        setupTabs();

        fab.setOnClickListener(v -> showAddDialog());

        // ברירת מחדל: הוצאות
        currentType = "expense";
        load();
    }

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
                        Toast.makeText(categories.this, "שגיאה בטעינת קטגוריות", Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showAddDialog() {
        EditText et = new EditText(this);
        et.setHint("שם קטגוריה");
        et.setInputType(InputType.TYPE_CLASS_TEXT);

        String title = currentType.equals("income") ? "הוספת קטגוריית הכנסות" : "הוספת קטגוריית הוצאות";

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(et)
                .setPositiveButton("הוסף", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) return;

                    String uid = FirebaseAuth.getInstance().getUid();
                    if (uid == null) return;

                    Category c = new Category();
                    c.setId(""); // ייוצר id ב-DatabaseService
                    c.setName(name);
                    c.setType(currentType); // ✅ נשמר לפי הטאב

                    DatabaseService.getInstance().createOrUpdateCategory(uid, c,
                            new DatabaseService.DatabaseCallback<Void>() {
                                @Override
                                public void onCompleted(Void object) {
                                    load();
                                }

                                @Override
                                public void onFailed(Exception e) {
                                    Toast.makeText(categories.this, "שגיאה בהוספה", Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("בטל", null)
                .show();
    }

    @Override
    public void onEdit(Category c) {
        // אם אתה רוצה עריכה אמיתית: אני אעשה לך dialog שמעדכן את אותו id.
        showAddDialog();
    }

    @Override
    public void onDelete(Category c) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        DatabaseService.getInstance().deleteCategory(uid, c,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override
                    public void onCompleted(Void object) {
                        load();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Toast.makeText(categories.this, "שגיאה במחיקה", Toast.LENGTH_LONG).show();
                    }
                });
    }
}
