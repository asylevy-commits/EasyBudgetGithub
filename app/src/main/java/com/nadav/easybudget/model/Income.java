package com.nadav.easybudget.model;

import androidx.annotation.NonNull;

public class Income {

    @NonNull
    private String id;

    private String userId;
    private String source;
    private double amount;
    private long date;

    // קישור ליעד (יכול להיות null)
    private String goalId;

    // חובה לפיירבייס
    public Income() {}

    public Income(@NonNull String id, String userId, String source, double amount, long date, String goalId) {
        this.id = id;
        this.userId = userId;
        this.source = source;
        this.amount = amount;
        this.date = date;
        this.goalId = goalId;
    }

    // אם יש לך שימושים ישנים בקונסטרקטור בלי goalId
    public Income(@NonNull String id, String userId, String source, double amount, long date) {
        this(id, userId, source, amount, date, null);
    }

    @NonNull
    public String getId() {
        return id;
    }

    public void setId(@NonNull String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public long getDate() {
        return date;
    }

    public void setDate(long date) {
        this.date = date;
    }

    public String getGoalId() { return goalId; }
    public void setGoalId(String goalId) { this.goalId = goalId; }

    @Override
    public String toString() {
        return "Income{" +
                "id='" + id + '\'' +
                ", userId='" + userId + '\'' +
                ", source='" + source + '\'' +
                ", amount=" + amount +
                ", date=" + date +
                ", goalId='" + goalId + '\'' +
                '}';
    }
}
