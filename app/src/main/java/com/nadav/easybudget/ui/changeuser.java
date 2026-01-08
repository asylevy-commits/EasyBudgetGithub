package com.nadav.easybudget.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.nadav.easybudget.R;

import java.util.HashMap;
import java.util.Map;

public class changeuser extends AppCompatActivity {

    public static final String EXTRA_UID = "uid";

    private TextInputEditText etName, etUsername, etPhone;
    private MaterialButton btnSave;
    private ProgressBar progress;

    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_changeuser);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        uid = getIntent().getStringExtra(EXTRA_UID);
        if (TextUtils.isEmpty(uid)) {
            Toast.makeText(this, "שגיאה: חסר UID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        etName = findViewById(R.id.etName);
        etUsername = findViewById(R.id.etUsername);
        etPhone = findViewById(R.id.etPhone);
        btnSave = findViewById(R.id.btnSave);
        progress = findViewById(R.id.progress);

        btnSave.setOnClickListener(v -> save());

        loadUser();
    }

    private void loadUser() {
        progress.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        progress.setVisibility(View.GONE);
                        btnSave.setEnabled(true);

                        if (!snapshot.exists()) {
                            Toast.makeText(changeuser.this, "משתמש לא נמצא", Toast.LENGTH_SHORT).show();
                            finish();
                            return;
                        }

                        // טוענים עם fallback לשמות שדות שונים אם קיימים אצלך בדאטה
                        String fullName =
                                getString(snapshot, "fullName") != null ? getString(snapshot, "fullName") :
                                        getString(snapshot, "full_name");

                        String phone =
                                getString(snapshot, "phone") != null ? getString(snapshot, "phone") :
                                        getString(snapshot, "phoneNumber");

                        if (fullName != null) {
                            etName.setText(fullName);
                            etUsername.setText(fullName); // אין username במודל שלך כרגע
                        }

                        if (phone != null) {
                            etPhone.setText(phone);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        progress.setVisibility(View.GONE);
                        btnSave.setEnabled(true);
                        Toast.makeText(changeuser.this, "שגיאה: " + error.getMessage(), Toast.LENGTH_LONG).show();
                        finish();
                    }
                });
    }

    private void save() {
        String name = text(etName);
        String username = text(etUsername);
        String phone = text(etPhone);

        if (TextUtils.isEmpty(name) && TextUtils.isEmpty(username)) {
            Toast.makeText(this, "לפחות שם או שם משתמש חייבים להיות מלאים", Toast.LENGTH_SHORT).show();
            return;
        }

        String finalName = !TextUtils.isEmpty(name) ? name : username;

        progress.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        // ✅ שומרים ישירות ל: users/{uid}
        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", finalName);
        updates.put("phone", phone);

        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    progress.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(changeuser.this, "עודכן בהצלחה ✅", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    progress.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(changeuser.this, "שגיאה בעדכון: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private String text(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private String getString(DataSnapshot snap, String key) {
        Object v = snap.child(key).getValue();
        return v != null ? v.toString() : null;
    }
}
