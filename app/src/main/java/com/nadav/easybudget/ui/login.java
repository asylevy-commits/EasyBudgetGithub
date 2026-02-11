package com.nadav.easybudget.ui;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.nadav.easybudget.R;

public class login extends AppCompatActivity {

    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin;
    private FirebaseAuth auth;
    private ProgressDialog progressDialog;

    public static final String MyPREFERENCES = "MyPrefs";
    private SharedPreferences sharedpreferences;

    // ADMIN CREDENTIALS
    private static final String ADMIN_EMAIL = "nadvlevy2@gmail.com";
    private static final String ADMIN_PASSWORD = "nadavlevy2008";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        sharedpreferences = getSharedPreferences(MyPREFERENCES, MODE_PRIVATE);
        auth = FirebaseAuth.getInstance();

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);

        // Load saved email & password if available
        String savedEmail = sharedpreferences.getString("email", "");
        String savedPassword = sharedpreferences.getString("password", "");

        etEmail.setText(savedEmail);
        etPassword.setText(savedPassword);

        progressDialog = new ProgressDialog(this);
        progressDialog.setCancelable(false);
        progressDialog.setMessage("מתחבר...");

        btnLogin.setOnClickListener(v -> loginUser());

        ((TextView) findViewById(R.id.tvGoToRegister)).setOnClickListener(v ->
                startActivity(new Intent(login.this, Register.class)));
    }

    private void loginUser() {
        String email = safeText(etEmail);
        String password = safeText(etPassword);

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("אימייל לא תקין");
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("הכנס סיסמה");
            return;
        }

        progressDialog.show();

        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    progressDialog.dismiss();

                    if (!task.isSuccessful()) {
                        String msg = (task.getException() != null) ? task.getException().getMessage() : "שגיאה לא ידועה";
                        Toast.makeText(login.this, "שגיאה: " + msg, Toast.LENGTH_LONG).show();
                        return;
                    }

                    SharedPreferences.Editor editor = sharedpreferences.edit();

                    // ✅ ADMIN LOGIN (עדיין דורש גם משתמש אמיתי ב-Firebase)
                    if (email.equals(ADMIN_EMAIL) && password.equals(ADMIN_PASSWORD)) {

                        editor.putBoolean("isAdmin", true);
                        editor.putString("email", email);
                        editor.putString("password", password);
                        editor.apply();

                        Toast.makeText(login.this, "ברוך הבא אדמין!", Toast.LENGTH_SHORT).show();

                        Intent intent = new Intent(login.this, adminactivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        return;
                    }

                    // ✅ NORMAL USER LOGIN (בטוח נגד null)
                    FirebaseUser user = auth.getCurrentUser();
                    if (user == null) {
                        Toast.makeText(login.this, "שגיאה: משתמש לא נטען (נסה שוב)", Toast.LENGTH_LONG).show();
                        return;
                    }

                    String uid = user.getUid();
                    if (uid == null || uid.trim().isEmpty()) {
                        Toast.makeText(login.this, "שגיאה: UID ריק", Toast.LENGTH_LONG).show();
                        return;
                    }

                    editor.putBoolean("isAdmin", false);
                    editor.putString("uid", uid);
                    editor.putString("email", email);
                    editor.putString("password", password);
                    editor.apply();

                    Toast.makeText(login.this, "התחברות הצליחה!", Toast.LENGTH_SHORT).show();

                    // ✅ חשוב: לעבור למסך הנכון (אצלך mainhomepage)
                    Intent intent = new Intent(login.this, mainhomepage.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                });
    }

    private String safeText(TextInputEditText et) {
        if (et == null || et.getText() == null) return "";
        return et.getText().toString().trim();
    }
}
