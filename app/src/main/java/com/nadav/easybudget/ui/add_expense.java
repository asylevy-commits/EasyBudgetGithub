package com.nadav.easybudget.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Category;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.services.DatabaseService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class add_expense extends AppCompatActivity {

    public static final String EXTRA_EDIT_EXPENSE_ID = "edit_expense_id";

    private TextInputEditText etName, etAmount, etDate;
    private ChipGroup chipGroupCategories;

    private long selectedDateMillis = 0L;
    private String selectedCategory = null;

    private final List<String> categories = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_expense);

        etName = findViewById(R.id.etExpenseName);
        etAmount = findViewById(R.id.etAmount);
        etDate = findViewById(R.id.etDate);
        chipGroupCategories = findViewById(R.id.chipGroupCategories);

        setupDatePicker();
        loadCategories();
        setupSave();
    }

    private void loadCategories() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        categories.clear();

        // ✅ תמיד מתחילים בברירת מחדל
        addDefaultCategoriesIfMissing();

        DatabaseService.getInstance().getCategoryList(
                uid,
                "expense",
                new DatabaseService.DatabaseCallback<List<Category>>() {
                    @Override
                    public void onCompleted(List<Category> list) {

                        if (list != null) {
                            for (Category c : list) {
                                if (c != null && c.getName() != null) {
                                    String name = c.getName().trim();
                                    if (!name.isEmpty() && !categories.contains(name)) {
                                        categories.add(name);
                                    }
                                }
                            }
                        }

                        renderChips();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        // גם אם נכשלה טעינה — לפחות יהיו ברירות מחדל
                        renderChips();
                        Toast.makeText(add_expense.this,
                                "לא נטענו קטגוריות מהשרת — מוצגות ברירות מחדל",
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }


    private void addDefaultCategoriesIfMissing() {
        // ✅ מוסיפים רק אם חסר (כדי לא למחוק קטגוריות קיימות)
        addIfMissing("אוכל");
        addIfMissing("סופר");
        addIfMissing("תחבורה");
        addIfMissing("בגדים");
        addIfMissing("משחקים");
        addIfMissing("תשלומים");
        addIfMissing("הזמנות");
        addIfMissing("לימודים");
        addIfMissing("קבוע");
    }

    private void addIfMissing(String name) {
        if (!categories.contains(name)) categories.add(name);
    }


    private void renderChips() {
        chipGroupCategories.removeAllViews();
        selectedCategory = null;

        for (String cat : categories) {
            Chip chip = new Chip(this);

            chip.setId(View.generateViewId()); // ✅ חובה כדי שה־checkedId יהיה תקין
            chip.setText(cat);
            chip.setCheckable(true);
            chip.setClickable(true);

            // אופציונלי – מראה טוב יותר (אם לא מפריע לך)
            chip.setCheckedIconVisible(true);

            // אפשר לבחור בלחיצה בלי תלות ב-listener
            chip.setOnClickListener(v -> selectedCategory = cat);

            chipGroupCategories.addView(chip);
        }

        // listener רשמי של ChipGroup
        chipGroupCategories.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId != View.NO_ID && checkedId != -1) {
                Chip chip = group.findViewById(checkedId);
                if (chip != null) {
                    selectedCategory = chip.getText().toString();
                }
            }
        });
    }

    private void setupDatePicker() {
        etDate.setFocusable(false);
        etDate.setClickable(true);

        etDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();

            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, y, m, d) -> {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(y, m, d, 0, 0, 0);
                        chosen.set(Calendar.MILLISECOND, 0);

                        selectedDateMillis = chosen.getTimeInMillis();

                        SimpleDateFormat sdf =
                                new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
                        etDate.setText(sdf.format(chosen.getTime()));
                    },
                    c.get(Calendar.YEAR),
                    c.get(Calendar.MONTH),
                    c.get(Calendar.DAY_OF_MONTH)
            );

            dialog.show();
        });

        // ברירת מחדל: היום
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        selectedDateMillis = today.getTimeInMillis();

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
        etDate.setText(sdf.format(today.getTime()));
    }

    private void setupSave() {
        MaterialButton save = findViewById(R.id.btnSaveExpense);

        save.setOnClickListener(v -> {

            String name = etName.getText() == null ? "" : etName.getText().toString().trim();
            String amountStr = etAmount.getText() == null ? "" : etAmount.getText().toString().trim();

            if (name.isEmpty()) {
                etName.setError("נדרש שם");
                return;
            }

            if (amountStr.isEmpty()) {
                etAmount.setError("נדרש סכום");
                return;
            }

            double amount;
            try {
                amount = Double.parseDouble(amountStr);
            } catch (Exception e) {
                etAmount.setError("סכום לא תקין");
                return;
            }

            if (selectedCategory == null || selectedCategory.trim().isEmpty()) {
                Toast.makeText(this, "בחר קטגוריה", Toast.LENGTH_SHORT).show();
                return;
            }

            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user == null) return;

            Expense expense = new Expense();
            expense.setUserId(user.getUid());
            expense.setTitle(name);
            expense.setCategory(selectedCategory);
            expense.setAmount(amount);
            expense.setDate(selectedDateMillis);



            DatabaseService.getInstance().newExpense(expense, new DatabaseService.DatabaseCallback<Void>() {
                @Override
                public void onCompleted(Void object) {
                    Toast.makeText(add_expense.this, "נשמר!", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                }

                @Override
                public void onFailed(Exception e) {
                    Toast.makeText(add_expense.this, "שגיאה בשמירה", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}
