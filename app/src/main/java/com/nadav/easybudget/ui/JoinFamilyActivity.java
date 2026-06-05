package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.services.DatabaseService;

/**
 * Screen where a user enters a 6-character family invite code to join a family.
 * Joined users receive the CHILD role by default; a parent can promote them later.
 */
public class JoinFamilyActivity extends AppCompatActivity {

    private TextInputEditText etJoinCode;
    private MaterialButton    btnJoin;
    private MaterialButton    btnBack;
    private CircularProgressIndicator progressBar;

    private DatabaseService db;
    private String currentUid;
    private String currentName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_join_family);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();

        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        currentUid  = prefs.getString("uid",      "");
        currentName = prefs.getString("fullName", prefs.getString("fname", "משתמש"));

        etJoinCode  = findViewById(R.id.etJoinCode);
        btnJoin     = findViewById(R.id.btnJoinSubmit);
        btnBack     = findViewById(R.id.btnJoinBack);
        progressBar = findViewById(R.id.progressBarJoin);

        btnBack.setOnClickListener(v -> finish());
        btnJoin.setOnClickListener(v -> attemptJoin());
    }

    private void attemptJoin() {
        String code = etJoinCode.getText() != null
                ? etJoinCode.getText().toString().trim().toUpperCase() : "";

        if (TextUtils.isEmpty(code)) {
            etJoinCode.setError("נא להזין קוד הצטרפות");
            return;
        }
        if (code.length() != 6) {
            etJoinCode.setError("הקוד חייב להכיל 6 תווים");
            return;
        }
        if (currentUid.isEmpty()) {
            android.widget.Toast.makeText(this, "שגיאה: משתמש לא מזוהה", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        // First verify the user is not already a member of a different family
        db.getUser(currentUid, new DatabaseService.DatabaseCallback<com.nadav.easybudget.model.User>() {
            @Override
            public void onCompleted(com.nadav.easybudget.model.User user) {
                if (user != null && user.isInFamily()) {
                    setLoading(false);
                    android.widget.Toast.makeText(JoinFamilyActivity.this,
                            "אתה כבר חבר במשפחה. יש לעזוב אותה קודם.", android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                proceedWithJoin(code);
            }
            @Override
            public void onFailed(Exception e) {
                // If user record fails to load, proceed anyway — Firebase rules will guard the write
                proceedWithJoin(code);
            }
        });
    }

    private void proceedWithJoin(String code) {
        db.getFamilyByCode(code, new DatabaseService.DatabaseCallback<Family>() {
            @Override
            public void onCompleted(Family family) {
                if (family == null) {
                    setLoading(false);
                    etJoinCode.setError("קוד לא נמצא — בדוק שוב");
                    return;
                }

                // Check if user is already a member
                if (family.getMembers() != null && family.getMembers().containsKey(currentUid)) {
                    setLoading(false);
                    android.widget.Toast.makeText(JoinFamilyActivity.this,
                            "אתה כבר חבר במשפחה זו", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                db.joinFamily(family, currentUid, currentName,
                        new DatabaseService.DatabaseCallback<Void>() {
                            @Override
                            public void onCompleted(Void o) {
                                setLoading(false);
                                android.widget.Toast.makeText(JoinFamilyActivity.this,
                                        "הצטרפת למשפחת " + family.getFamilyName() + "!",
                                        android.widget.Toast.LENGTH_SHORT).show();
                                setResult(RESULT_OK);
                                finish();
                            }

                            @Override
                            public void onFailed(Exception e) {
                                setLoading(false);
                                android.widget.Toast.makeText(JoinFamilyActivity.this,
                                        "שגיאה בהצטרפות: " + e.getMessage(),
                                        android.widget.Toast.LENGTH_LONG).show();
                            }
                        });
            }

            @Override
            public void onFailed(Exception e) {
                setLoading(false);
                if ("FAMILY_NOT_FOUND".equals(e.getMessage())) {
                    etJoinCode.setError("קוד לא נמצא — בדוק שוב");
                } else {
                    android.widget.Toast.makeText(JoinFamilyActivity.this,
                            "שגיאה: " + e.getMessage(),
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnJoin.setEnabled(!loading);
    }
}
