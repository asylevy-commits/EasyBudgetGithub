package com.nadav.easybudget.ui;

import android.Manifest;
import android.app.AlertDialog;
import com.google.firebase.auth.FirebaseAuth;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class add_income extends AppCompatActivity {

    // UI
    private ImageView previewImage;
    private TextInputEditText etName, etAmount, etDate;
    private Spinner spinnerCategory;

    // Image/File Data
    private Uri selectedImageUri = null;
    private Uri selectedFileUri = null;
    private Bitmap capturedBitmap = null;

    // Date
    private long selectedDateMillis = 0L;

    // Launchers
    private ActivityResultLauncher<Intent> galleryLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<Intent> fileLauncher;

    // Preferences
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_income);

        prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);

        previewImage = findViewById(R.id.incomePreviewImage);
        etName = findViewById(R.id.etIncomeName);
        etAmount = findViewById(R.id.etIncomeAmount);
        etDate = findViewById(R.id.etIncomeDate);
        spinnerCategory = findViewById(R.id.spinnerIncomeCategory);

        setupCategorySpinner();
        setupDatePicker();
        setupLaunchers();
        setupButtons();
    }

    // ===============================================================
    // CATEGORY SPINNER
    // ===============================================================
    private void setupCategorySpinner() {
        String[] categories = {
                "משכורת", "מענקים", "מלגות", "שירותים", "טיפים",
                "השקעות", "החזרי מס", "שכירות", "מכירת חפצים",
                "הכנסה פסיבית", "עסק", "אחר"
        };

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);

        spinnerCategory.setAdapter(adapter);
    }

    // ===============================================================
    // DATE PICKER
    // ===============================================================
    private void setupDatePicker() {
        etDate.setFocusable(false);
        etDate.setOnClickListener(v -> showDatePicker());
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (DatePicker view, int y, int m, int d) -> {
                    Calendar chosen = Calendar.getInstance();
                    chosen.set(y, m, d, 0, 0, 0);
                    selectedDateMillis = chosen.getTimeInMillis();

                    SimpleDateFormat sdf =
                            new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
                    etDate.setText(sdf.format(chosen.getTime()));
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );

        dialog.show();
    }

    // ===============================================================
    // LAUNCHERS (Gallery / Camera / Files)
    // ===============================================================
    private void setupLaunchers() {

        // GALLERY result
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        selectedImageUri = result.getData().getData();
                        selectedFileUri = null;
                        capturedBitmap = null;
                        previewImage.setImageURI(selectedImageUri);
                    }
                });

        // CAMERA result
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK &&
                            result.getData() != null &&
                            result.getData().getExtras() != null) {

                        Bitmap bitmap = (Bitmap) result.getData().getExtras().get("data");
                        capturedBitmap = bitmap;
                        selectedImageUri = null;
                        selectedFileUri = null;
                        previewImage.setImageBitmap(bitmap);
                    }
                });

        // FILE result
        fileLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {

                        selectedFileUri = result.getData().getData();
                        selectedImageUri = null;
                        capturedBitmap = null;

                        Toast.makeText(this,
                                "נבחר קובץ: " + selectedFileUri.getLastPathSegment(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // ===============================================================
    // BUTTONS
    // ===============================================================
    private void setupButtons() {

        findViewById(R.id.btnIncomeSelectImage).setOnClickListener(v -> showPopupMenu());

        MaterialButton saveBtn = findViewById(R.id.btnSaveIncome);
        saveBtn.setOnClickListener(v -> saveIncome());
    }

    // ===============================================================
    // POPUP MENU (Gallery / Camera / Files)
    // ===============================================================
    private void showPopupMenu() {

        String[] options = {"בחר מהגלריה", "צלם תמונה", "בחר קובץ"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("בחר מקור לקובץ")
                .setItems(options, (dialog, which) -> {

                    switch (which) {
                        case 0:
                            pickFromGallery();
                            break;
                        case 1:
                            openCamera();
                            break;
                        case 2:
                            pickFile();
                            break;
                    }
                });

        builder.show();
    }

    // ===============================================================
    // CHOOSE FROM GALLERY
    // ===============================================================
    private void pickFromGallery() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                        this, Manifest.permission.READ_MEDIA_IMAGES)
                        != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                    2001
            );
            return;
        }

        Intent intent = new Intent(Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryLauncher.launch(intent);
    }

    // ===============================================================
    // OPEN CAMERA
    // ===============================================================
    private void openCamera() {

        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.CAMERA},
                3001
        );

        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        cameraLauncher.launch(intent);
    }

    // ===============================================================
    // PICK FILE
    // ===============================================================
    private void pickFile() {

        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        fileLauncher.launch(intent);
    }

    // ===============================================================
    // SAVE INCOME
    // ===============================================================
    private void saveIncome() {

        String name = etName.getText().toString().trim();
        String amountStr = etAmount.getText().toString().trim();
        String category = spinnerCategory.getSelectedItem().toString();

        if (name.isEmpty()) {
            etName.setError("נא להזין שם הכנסה");
            return;
        }

        if (amountStr.isEmpty()) {
            etAmount.setError("נא להזין סכום");
            return;
        }

        if (selectedDateMillis == 0L) {
            etDate.setError("נא לבחור תאריך");
            return;
        }

        String userId = prefs.getString("uid", null);
        if (userId == null) userId = FirebaseAuth.getInstance().getUid();

        if (userId == null) {
            Toast.makeText(this, "שגיאה: משתמש לא מחובר", Toast.LENGTH_SHORT).show();
            return;
        }


        double amount = Double.parseDouble(amountStr);

        Income income = new Income(
                null,
                userId,
                category,
                amount,
                selectedDateMillis
        );

        DatabaseService.getInstance().newIncome(
                income,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override
                    public void onCompleted(Void object) {
                        Toast.makeText(add_income.this, "ההכנסה נשמרה!", Toast.LENGTH_LONG).show();
                        finish();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        Toast.makeText(add_income.this,
                                "שגיאה: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    // ===============================================================
    // PERMISSIONS RESULT
    // ===============================================================
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 2001) {
            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pickFromGallery();
            } else {
                Toast.makeText(this, "אין הרשאה לגלריה", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
