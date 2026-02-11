package com.nadav.easybudget.model;

import androidx.annotation.NonNull;

public class Expense {

    @NonNull
    private String id;

    private String userId;
    private String title;
    private String category;
    private double amount;
    private long date;

    // ✅ קישור ליעד (יכול להיות null)
    private String goalId;

    // חובה לפיירבייס
    public Expense() {}

    // Constructor מלא
    public Expense(@NonNull String id,
                   String userId,
                   String title,
                   String category,
                   double amount,
                   long date,
                   String goalId) {

        this.id = id;
        this.userId = userId;
        this.title = title;
        this.category = category;
        this.amount = amount;
        this.date = date;
        this.goalId = goalId;
    }

    // ========================
    // Getters / Setters
    // ========================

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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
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

    public String getGoalId() {
        return goalId;
    }

    public void setGoalId(String goalId) {
        this.goalId = goalId;
    }

    @Override
    public String toString() {
        return "Expense{" +
                "id='" + id + '\'' +
                ", userId='" + userId + '\'' +
                ", title='" + title + '\'' +
                ", category='" + category + '\'' +
                ", amount=" + amount +
                ", date=" + date +
                ", goalId='" + goalId + '\'' +
                '}';
    }
}
