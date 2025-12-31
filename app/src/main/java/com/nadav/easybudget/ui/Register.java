package com.nadav.easybudget.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.services.DatabaseService;

public class Register extends AppCompatActivity {

    public static final String MyPREFERENCES = "MyPrefs";
    SharedPreferences sharedpreferences;

    private TextInputEditText etFName, etPhone, etEmail, etPassword, etConfirmPassword;
    private MaterialButton btnCreateAccount;

    private DatabaseService databaseService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        databaseService = DatabaseService.getInstance();
        sharedpreferences = getSharedPreferences(MyPREFERENCES, MODE_PRIVATE);

        etFName = findViewById(R.id.etFName);
        etPhone = findViewById(R.id.etPhone);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnCreateAccount = findViewById(R.id.btnCreateAccount);

        findViewById(R.id.tvGoToLogin).setOnClickListener(v ->
                startActivity(new Intent(Register.this, login.class))
        );

        btnCreateAccount.setOnClickListener(v -> onRegisterClicked());
    }

    private void onRegisterClicked() {
        String fullName = etFName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (fullName.isEmpty() || phone.isEmpty() || email.isEmpty() ||
                password.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Invalid email address", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }

        User user = new User("tmp", fullName, email, phone, password, false);
        createUserInDatabase(user);
    }

    private void createUserInDatabase(User user) {
        databaseService.createNewUser(user, new DatabaseService.DatabaseCallback<String>() {
            @Override
            public void onCompleted(String uid) {

                // Save UID inside the user object
                user.setUid(uid);

                // Save in SharedPreferences
                SharedPreferences.Editor editor = sharedpreferences.edit();
                editor.putString("uid", uid);
                editor.putString("fullName", user.getFullName());
                editor.putString("email", user.getEmail());

                // REQUIRED by your login activity
                editor.putString("fname", user.getFullName());
                editor.putString("phone", user.getPhone());
                editor.putString("password", user.getPassword());

                editor.apply();

                Toast.makeText(Register.this, "Registered successfully!", Toast.LENGTH_LONG).show();

                // Go to home page
                Intent intent = new Intent(Register.this, mainhomepage.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }

            @Override
            public void onFailed(Exception e) {
                Toast.makeText(Register.this, "Database error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
}
