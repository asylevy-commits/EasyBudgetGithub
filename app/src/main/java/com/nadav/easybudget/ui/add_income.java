package com.nadav.easybudget.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Category;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class add_income extends AppCompatActivity {
    public static final String EXTRA_EDIT_INCOME_ID = "edit_income_id";


    private TextInputEditText etName, etAmount, etDate;
    private ChipGroup chipGroupCategories;

    private long selectedDateMillis = 0L;
    private String selectedCategory = null;

    private final List<String> categories = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_income);

        etName = findViewById(R.id.etIncomeName);
        etAmount = findViewById(R.id.etIncomeAmount);
        etDate = findViewById(R.id.etIncomeDate);
        chipGroupCategories = findViewById(R.id.chipGroupIncomeCategories);

        setupDatePicker();
        loadCategories();
        setupSave();
    }

    private void loadCategories() {

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        categories.clear();

        DatabaseService.getInstance().getCategoryList(
                uid,
                "income",
                new DatabaseService.DatabaseCallback<List<Category>>() {

                    @Override
                    public void onCompleted(List<Category> list) {

                        if (list != null) {
                            for (Category c : list) {
                                if (c != null && c.getName() != null) {
                                    categories.add(c.getName().trim());
                                }
                            }
                        }

                        renderChips();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Toast.makeText(add_income.this,
                                "שגיאה בטעינת קטגוריות",
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void renderChips() {

        chipGroupCategories.removeAllViews();

        for (String cat : categories) {

            Chip chip = new Chip(this);
            chip.setText(cat);
            chip.setCheckable(true);
            chip.setClickable(true);

            chipGroupCategories.addView(chip);
        }

        chipGroupCategories.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId != -1) {
                Chip chip = group.findViewById(checkedId);
                if (chip != null) {
                    selectedCategory = chip.getText().toString();
                }
            }
        });
    }

    private void setupDatePicker() {

        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> {

            Calendar c = Calendar.getInstance();

            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, y, m, d) -> {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(y, m, d, 0, 0, 0);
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
    }

    private void setupSave() {

        MaterialButton save = findViewById(R.id.btnSaveIncome);

        save.setOnClickListener(v -> {

            String name = etName.getText().toString().trim();
            String amountStr = etAmount.getText().toString().trim();

            if (name.isEmpty()) {
                etName.setError("נדרש שם");
                return;
            }

            if (amountStr.isEmpty()) {
                etAmount.setError("נדרש סכום");
                return;
            }

            if (selectedCategory == null) {
                Toast.makeText(this, "בחר קטגוריה", Toast.LENGTH_SHORT).show();
                return;
            }

            String uid = FirebaseAuth.getInstance().getUid();
            if (uid == null) return;

            Income income = new Income();
            income.setUserId(uid);
            income.setSource(selectedCategory);
            income.setAmount(Double.parseDouble(amountStr));
            income.setDate(selectedDateMillis);

            DatabaseService.getInstance().newIncome(income, null);

            Toast.makeText(this, "נשמר!", Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}
