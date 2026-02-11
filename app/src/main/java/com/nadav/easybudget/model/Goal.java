package com.nadav.easybudget.model;

public class Goal {

    // סוג יעד
    public static final String TYPE_SAVINGS = "savings"; // הפקדה/משיכה
    public static final String TYPE_BUDGET  = "budget";  // מגבלת הוצאה לפי קטגוריה

    private String id;
    private String userId;

    private String name;
    private String type; // savings / budget

    // ליעד חיסכון: סכום יעד
    // ליעד Budget: מגבלה (limit)
    private double targetAmount;

    // מחושב (לא חייב להישמר בפיירבייס אבל אפשר)
    // savings: יתרה (הפקדות - משיכות) + baseAmount
    // budget: סכום הוצאות שנצברו בקטגוריה בטווח
    private double currentAmount;

    // תאריך יעד (deadline)
    private long deadline;

    // מאיזה תאריך מתחילים לחשב (ל-budget cap)
    // אם 0 -> נחשב מההתחלה
    private long startDate;

    // ליעד חיסכון: סכום התחלה (אופציונלי)
    private double baseAmount;

    // ל-budget cap: שם קטגוריה (כי Expense שומר category בתור String)
    private String categoryName;

    // נשאיר כדי לא לשבור לך UI קיים (ב-savings זה יכול להיות ידני)
    private boolean done;

    public Goal() {}

    public Goal(String id, String userId, String name, String type,
                double targetAmount, double currentAmount,
                long startDate, long deadline,
                double baseAmount, String categoryName,
                boolean done) {

        this.id = id;
        this.userId = userId;
        this.name = name;
        this.type = type;
        this.targetAmount = targetAmount;
        this.currentAmount = currentAmount;
        this.startDate = startDate;
        this.deadline = deadline;
        this.baseAmount = baseAmount;
        this.categoryName = categoryName;
        this.done = done;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public double getTargetAmount() { return targetAmount; }
    public void setTargetAmount(double targetAmount) { this.targetAmount = targetAmount; }

    public double getCurrentAmount() { return currentAmount; }
    public void setCurrentAmount(double currentAmount) { this.currentAmount = currentAmount; }

    public long getDeadline() { return deadline; }
    public void setDeadline(long deadline) { this.deadline = deadline; }

    public long getStartDate() { return startDate; }
    public void setStartDate(long startDate) { this.startDate = startDate; }

    public double getBaseAmount() { return baseAmount; }
    public void setBaseAmount(double baseAmount) { this.baseAmount = baseAmount; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
}
