package com.nadav.easybudget.model;

public class Goal {
    private String id;
    private String userId;
    private String name;
    private double targetAmount;
    private double currentAmount;
    private long deadline;
    private boolean done;

    public Goal() {}

    public Goal(String id, String userId, String name, double targetAmount, double currentAmount, long deadline, boolean done) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.targetAmount = targetAmount;
        this.currentAmount = currentAmount;
        this.deadline = deadline;
        this.done = done;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getTargetAmount() { return targetAmount; }
    public void setTargetAmount(double targetAmount) { this.targetAmount = targetAmount; }

    public double getCurrentAmount() { return currentAmount; }
    public void setCurrentAmount(double currentAmount) { this.currentAmount = currentAmount; }

    public long getDeadline() { return deadline; }
    public void setDeadline(long deadline) { this.deadline = deadline; }

    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
}
