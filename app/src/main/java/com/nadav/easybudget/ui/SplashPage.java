package com.nadav.easybudget.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.nadav.easybudget.R;

public class SplashPage extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash_page);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // הפניות לאלמנטים
        ImageView logo = findViewById(R.id.logoImage);
        TextView appName = findViewById(R.id.appName);
        TextView loadingText = findViewById(R.id.loadingText);

        // אפקט הופעה (fade in)
        logo.setAlpha(0f);
        logo.animate().alpha(1f).setDuration(1500).start();

        appName.setAlpha(0f);
        appName.animate().alpha(1f).setDuration(1800).setStartDelay(300).start();

        loadingText.setAlpha(0f);
        loadingText.animate().alpha(1f).setDuration(1800).setStartDelay(600).start();

        // מעבר למסך הראשי אחרי כמה שניות
        int splashDuration = 2500; // 2.5 שניות
        new Handler().postDelayed(() -> {
            Intent intent = new Intent(SplashPage.this, MainActivity.class);
            startActivity(intent);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }, splashDuration);
    }
}
