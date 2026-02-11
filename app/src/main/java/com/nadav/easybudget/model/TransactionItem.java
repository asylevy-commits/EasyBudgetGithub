package com.nadav.easybudget.model;

public class TransactionItem {
    public static final String TYPE_EXPENSE = "expense";
    public static final String TYPE_INCOME  = "income";

    public String id;
    public String type;      // expense / income
    public String title;     // expense title OR income source
    public String category;  // expense category OR income source label
    public double amount;
    public long date;

    public TransactionItem() {}
}
