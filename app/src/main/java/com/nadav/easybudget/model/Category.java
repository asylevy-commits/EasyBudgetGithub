package com.nadav.easybudget.model;

import androidx.annotation.NonNull;

public class Category {

    @NonNull
    private String id;

    private String name;
    private String icon;
    private String type;   // "expense" / "income"

    /**
     * Monthly budget in ₪. Meaningful only for expense categories.
     * 0 = no budget set. Old Firebase records that don't have this field
     * will deserialize to 0.0 (Java double default) — safe by design.
     */
    private double budget;

    public Category() {}

    public Category(@NonNull String id, String name, String icon, String type) {
        this.id   = id;
        this.name = name;
        this.icon = icon;
        this.type = type;
    }

    @NonNull
    public String getId()                   { return id; }
    public void   setId(@NonNull String id) { this.id = id; }

    public String getName()                 { return name; }
    public void   setName(String name)      { this.name = name; }

    public String getIcon()                 { return icon; }
    public void   setIcon(String icon)      { this.icon = icon; }

    public String getType()                 { return type; }
    public void   setType(String type)      { this.type = type; }

    public double getBudget()               { return budget; }
    public void   setBudget(double budget)  { this.budget = budget; }
}
