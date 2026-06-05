package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import android.content.ClipData;
import android.content.ClipboardManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.services.DatabaseService;

/**
 * Screen where a user creates a new family and becomes its parent/owner.
 * On success the family join code is revealed so they can share it.
 */
public class CreateFamilyActivity extends AppCompatActivity {

    private TextInputEditText etFamilyName;
    private MaterialButton    btnCreate;
    private MaterialButton    btnBack;
    private CircularProgressIndicator progressBar;

    // Success card
    private View              cardSuccess;
    private TextView          tvSuccessCode;
    private TextView          tvSuccessFamilyName;
    private MaterialButton    btnDone;

    private DatabaseService db;
    private String currentUid;
    private String currentName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_create_family);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();

        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        currentUid  = prefs.getString("uid",      "");
        currentName = prefs.getString("fullName", prefs.getString("fname", "משתמש"));

        etFamilyName  = findViewById(R.id.etFamilyName);
        btnCreate     = findViewById(R.id.btnCreateFamilySubmit);
        btnBack       = findViewById(R.id.btnCreateFamilyBack);
        progressBar   = findViewById(R.id.progressBarCreateFamily);
        cardSuccess   = findViewById(R.id.cardCreateSuccess);
        tvSuccessCode      = findViewById(R.id.tvSuccessCode);
        tvSuccessFamilyName = findViewById(R.id.tvSuccessFamilyName);
        btnDone       = findViewById(R.id.btnCreateDone);

        btnBack.setOnClickListener(v -> finish());

        btnCreate.setOnClickListener(v -> attemptCreate());

        btnDone.setOnClickListener(v -> {
            setResult(RESULT_OK);
            finish();
        });
    }

    private void attemptCreate() {
        String name = etFamilyName.getText() != null
                ? etFamilyName.getText().toString().trim() : "";

        if (TextUtils.isEmpty(name)) {
            etFamilyName.setError("נא להזין שם משפחה");
            return;
        }
        if (name.length() < 2) {
            etFamilyName.setError("השם חייב להכיל לפחות 2 תווים");
            return;
        }
        if (currentUid.isEmpty()) {
            android.widget.Toast.makeText(this, "שגיאה: משתמש לא מזוהה", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        // Guard: do not let a user who is already in a family create another one
        db.getUser(currentUid, new DatabaseService.DatabaseCallback<com.nadav.easybudget.model.User>() {
            @Override
            public void onCompleted(com.nadav.easybudget.model.User user) {
                if (user != null && user.isInFamily()) {
                    setLoading(false);
                    android.widget.Toast.makeText(CreateFamilyActivity.this,
                            "אתה כבר חבר במשפחה. יש לעזוב אותה קודם.", android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                proceedWithCreate(name);
            }
            @Override
            public void onFailed(Exception e) {
                // If record cannot be read, proceed — Firebase rules guard the write
                proceedWithCreate(name);
            }
        });
    }

    private void proceedWithCreate(String name) {
        db.createFamily(name, currentUid, currentName, new DatabaseService.DatabaseCallback<String>() {
            @Override
            public void onCompleted(String familyId) {
                // Fetch the family to get the generated code
                db.getFamilyById(familyId, new DatabaseService.DatabaseCallback<com.nadav.easybudget.model.Family>() {
                    @Override
                    public void onCompleted(Family family) {
                        setLoading(false);
                        if (family != null) {
                            showSuccess(family.getFamilyName(), family.getFamilyCode());
                        } else {
                            android.widget.Toast.makeText(CreateFamilyActivity.this,
                                    "המשפחה נוצרה בהצלחה!", android.widget.Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }
                    @Override
                    public void onFailed(Exception e) {
                        setLoading(false);
                        android.widget.Toast.makeText(CreateFamilyActivity.this,
                                "המשפחה נוצרה בהצלחה!", android.widget.Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
            }

            @Override
            public void onFailed(Exception e) {
                setLoading(false);
                android.widget.Toast.makeText(CreateFamilyActivity.this,
                        "שגיאה ביצירת המשפחה: " + e.getMessage(),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showSuccess(String familyName, String code) {
        etFamilyName.setVisibility(View.GONE);
        btnCreate.setVisibility(View.GONE);

        tvSuccessFamilyName.setText("משפחת " + familyName + " נוצרה!");
        tvSuccessCode.setText(code);
        cardSuccess.setVisibility(View.VISIBLE);

        // Tap the code to copy
        tvSuccessCode.setOnClickListener(v -> copyToClipboard(code));
    }

    private void copyToClipboard(String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Family Code", text));
        android.widget.Toast.makeText(this, "הקוד הועתק!", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnCreate.setEnabled(!loading);
    }
}
