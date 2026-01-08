package com.nadav.easybudget.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "incomes")
public class Income {

    @PrimaryKey
    @NonNull
    private String id;

    @ColumnInfo(name = "userId")
    private String userId;

    @ColumnInfo(name = "source")
    private String source;

    @ColumnInfo(name = "amount")
    private double amount;
    @ColumnInfo(name = "goalId")
    private String goalId;


    @ColumnInfo(name = "date")
    private long date;

    public Income() {}

    public Income(@NonNull String id, String userId, String source, double amount, long date) {
        this.id = id;
        this.userId = userId;
        this.source = source;
        this.amount = amount;
        this.date = date;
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

}
