package com.nadav.easybudget;

import android.app.Application;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;
import com.nadav.easybudget.widget.WidgetSync;

/**
 * Application-level init:
 * - Enables Firebase Realtime Database disk persistence (offline mode).
 * - Starts a lightweight sync that keeps the home-screen widget up to date.
 */
public class EasyBudgetApp extends Application {

    private FirebaseAuth.AuthStateListener authStateListener;

    @Override
    public void onCreate() {
        super.onCreate();

        // ✅ Firebase offline (must be set BEFORE any database reference is used)
        try {
            FirebaseDatabase db = FirebaseDatabase.getInstance();
            db.setPersistenceEnabled(true);
            db.setPersistenceCacheSizeBytes(20L * 1024L * 1024L); // 20MB cache
        } catch (Throwable ignored) { }

        // ✅ Keep widget synced when user is logged-in.
        authStateListener = newAuthListener();
        FirebaseAuth.getInstance().addAuthStateListener(authStateListener);

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            WidgetSync.getInstance().start(this);
        }
    }

    @NonNull
    private FirebaseAuth.AuthStateListener newAuthListener() {
        return firebaseAuth -> {
            if (firebaseAuth.getCurrentUser() != null) {
                WidgetSync.getInstance().start(EasyBudgetApp.this);
            } else {
                WidgetSync.getInstance().stop();
            }
        };
    }
}
