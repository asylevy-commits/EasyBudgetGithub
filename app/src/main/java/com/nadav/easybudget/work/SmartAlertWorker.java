package com.nadav.easybudget.work;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Alert;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.services.DatabaseService;

import java.util.Calendar;
import java.util.List;

public class SmartAlertWorker extends Worker {

    private static final String CHANNEL_ID = "smart_alerts_channel";

    public SmartAlertWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {

        String userId = getInputData().getString("userId");
        if (userId == null) return Result.success();

        DatabaseService db = DatabaseService.getInstance();

        // טווח חודש נוכחי
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        long monthStart = cal.getTimeInMillis();

        cal.add(Calendar.MONTH, 1);
        long monthEnd = cal.getTimeInMillis();

        double monthlyBudget = 2000;

        db.getExpenseList(userId, new DatabaseService.DatabaseCallback<List<Expense>>() {
            @Override
            public void onCompleted(List<Expense> expenses) {

                // ============================
                // בדיקת חריגה מהתקציב
                // ============================
                double total = 0;
                for (Expense e : expenses) {
                    if (e.getDate() >= monthStart && e.getDate() <= monthEnd) {
                        total += e.getAmount();
                    }
                }

                if (total > monthlyBudget * 0.8) {
                    createAlert(
                            userId,
                            "BUDGET_WARNING",
                            "הגעת ל־" + (int)((total / monthlyBudget) * 100) + "% מהתקציב שלך!"
                    );
                }

                // ============================
                // בדיקת הוצאה חריגה
                // ============================
                double sum = 0;
                for (Expense e : expenses) sum += e.getAmount();
                double avg = expenses.isEmpty() ? 0 : sum / expenses.size();

                for (Expense e : expenses) {
                    if (e.getAmount() > avg * 3) {
                        createAlert(
                                userId,
                                "UNUSUAL_EXPENSE",
                                "הוצאה חריגה: " + e.getTitle() + " (" + e.getAmount() + "₪)"
                        );
                    }
                }
            }

            @Override
            public void onFailed(Exception e) {
                // לא מפיל את ה־Worker
            }
        });

        return Result.success();
    }

    private void createAlert(String userId, String type, String message) {

        DatabaseService db = DatabaseService.getInstance();

        Alert alert = new Alert(
                String.valueOf(System.currentTimeMillis()),
                userId,
                message,                 // ✅ message
                type,                    // ✅ type
                System.currentTimeMillis(),
                false
        );

        db.writeAlert(alert, null);     // ✅ שומר בפיירבייס
        sendNotification(message);      // ✅ וגם שולח נוטיפיקציה
    }


    private void sendNotification(String message) {

        NotificationManager nm =
                (NotificationManager) getApplicationContext()
                        .getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Smart Alerts",
                    NotificationManager.IMPORTANCE_HIGH
            );
            nm.createNotificationChannel(ch);
        }

        NotificationCompat.Builder b = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("התראה חכמה")
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH);

        nm.notify((int) System.currentTimeMillis(), b.build());
    }
}
