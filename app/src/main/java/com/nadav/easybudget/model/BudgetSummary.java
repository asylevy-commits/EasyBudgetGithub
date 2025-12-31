package com.nadav.easybudget.model;

public class BudgetSummary {

    private double totalExpenses;
    private double totalIncome;
    private double balance;

    public BudgetSummary() {}

    public BudgetSummary(double totalExpenses, double totalIncome) {
        this.totalExpenses = totalExpenses;
        this.totalIncome = totalIncome;
        this.balance = totalIncome - totalExpenses;
    }

    public double getTotalExpenses() {
        return totalExpenses;
    }

    public void setTotalExpenses(double totalExpenses) {
        this.totalExpenses = totalExpenses;
        updateBalance();
    }

    public double getTotalIncome() {
        return totalIncome;
    }

    public void setTotalIncome(double totalIncome) {
        this.totalIncome = totalIncome;
        updateBalance();
    }

    public double getBalance() {
        return balance;
    }

    private void updateBalance() {
        this.balance = totalIncome - totalExpenses;
    }

    @Override
    public String toString() {
        return "BudgetSummary{" +
                "totalExpenses=" + totalExpenses +
                ", totalIncome=" + totalIncome +
                ", balance=" + balance +
                '}';
    }
}
