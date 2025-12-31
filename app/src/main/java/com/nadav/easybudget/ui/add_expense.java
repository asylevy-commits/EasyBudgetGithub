package com.nadav.easybudget.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.nadav.easybudget.R;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class add_expense extends AppCompatActivity {

    // UI
    private TextInputEditText etName, etAmount, etDate;
    private Spinner spinnerCategory;
    private ImageView previewImage;

    // Image / File
    private Uri selectedImageUri;
    private Uri selectedFileUri;
    private Bitmap capturedBitmap;

    // Date
    private long selectedDateMillis = 0L;

    // Launchers
    private ActivityResultLauncher<Intent> galleryLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<Intent> fileLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_expense);

        previewImage = findViewById(R.id.previewImage);
        etName = findViewById(R.id.etExpenseName);
        etAmount = findViewById(R.id.etAmount);
        etDate = findViewById(R.id.etDate);
        spinnerCategory = findViewById(R.id.spinnerCategory);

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
                "מזון", "סופרמרקט", "מסעדות", "קפה",
                "דלק", "רכב", "ביטוח", "תחבורה ציבורית",
                "ביגוד", "הנעלה", "קוסמטיקה",
                "שכירות", "חשמל", "מים", "ארנונה",
                "אינטרנט", "טלפון",
                "חיות מחמד", "בילויים", "מתנות",
                "כושר", "בריאות", "תרופות",
                "לימודים", "נסיעות", "טיסה", "מלון",
                "ריהוט", "תיקונים", "ילדים", "אחר"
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
        etDate.setOnClickListener(v -> openDatePicker());
    }

    private void openDatePicker() {
        Calendar c = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (DatePicker view, int y, int m, int d) -> {
                    Calendar chosen = Calendar.getInstance();
                    chosen.set(y, m, d);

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
    }

    // ===============================================================
    // LAUNCHERS
    // ===============================================================
    private void setupLaunchers() {

        // Gallery
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        selectedImageUri = result.getData().getData();
                        capturedBitmap = null;
                        selectedFileUri = null;
                        previewImage.setImageURI(selectedImageUri);
                    }
                });

        // Camera
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Bitmap bitmap = (Bitmap) result.getData().getExtras().get("data");
                        capturedBitmap = bitmap;
                        selectedImageUri = null;
                        selectedFileUri = null;
                        previewImage.setImageBitmap(bitmap);
                    }
                });

        // File picker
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
    // POPUP MENU
    // ===============================================================
    private void setupButtons() {

        findViewById(R.id.btnSelectImage).setOnClickListener(v -> showPopup());

        MaterialButton save = findViewById(R.id.btnSaveExpense);
        save.setOnClickListener(v -> saveExpense());
    }

    private void showPopup() {

        String[] options = {"בחר מהגלריה", "צלם תמונה", "בחר קובץ"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("בחירת מקור")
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
    // ACTIONS
    // ===============================================================
    private void pickFromGallery() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this,
                    Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                        1001);
                return;
            }
        }

        Intent intent = new Intent(Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryLauncher.launch(intent);
    }

    private void openCamera() {

        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CAMERA},
                2001);

        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        cameraLauncher.launch(intent);
    }

    private void pickFile() {

        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        fileLauncher.launch(intent);
    }

    // ===============================================================
    // SAVE EXPENSE
    // ===============================================================
    private void saveExpense() {

        String name = etName.getText().toString().trim();
        String amountStr = etAmount.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("נדרש שם הוצאה");
            return;
        }

        if (amountStr.isEmpty()) {
            etAmount.setError("נדרש סכום");
            return;
        }

        if (selectedDateMillis == 0) {
            etDate.setError("בחר תאריך");
            return;
        }

        Toast.makeText(this, "ההוצאה נשמרה בהצלחה!", Toast.LENGTH_LONG).show();
        finish();
    }

    // ===============================================================
    // PERMISSIONS RESULT
    // ===============================================================
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 1001) {
            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pickFromGallery();
            } else {
                Toast.makeText(this, "אין הרשאה לגלריה", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
