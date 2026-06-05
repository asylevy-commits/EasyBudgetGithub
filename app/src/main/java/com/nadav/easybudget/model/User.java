package com.nadav.easybudget.model;

import androidx.annotation.NonNull;

public class User {

    @NonNull
    private String uid;

    private String fullName;
    private String email;
    private String phone;
    private String password;
    private boolean isAdmin;

    // Family Mode fields — null when user is not in any family
    private String familyId;
    private String familyRole;   // Family.ROLE_PARENT or Family.ROLE_CHILD

    // חובה לפיירבייס
    public User() {}

    public User(@NonNull String uid, String fullName, String email, String phone, String password, boolean isAdmin) {
        this.uid = uid;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.password = password;
        this.isAdmin = isAdmin;
    }

    public User(@NonNull String uid, String fullName, String email, String phone, String password) {
        this(uid, fullName, email, phone, password, false);
    }

    @NonNull
    public String getUid() { return uid; }
    public void setUid(@NonNull String uid) { this.uid = uid; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public boolean isAdmin() { return isAdmin; }
    public void setAdmin(boolean admin) { isAdmin = admin; }

    public String getFamilyId() { return familyId; }
    public void setFamilyId(String familyId) { this.familyId = familyId; }

    public String getFamilyRole() { return familyRole; }
    public void setFamilyRole(String familyRole) { this.familyRole = familyRole; }

    /** Returns true if this user is currently a member of a family. */
    public boolean isInFamily() { return familyId != null && !familyId.isEmpty(); }

    /** Returns true if this user is a parent in their family. */
    public boolean isFamilyParent() { return Family.ROLE_PARENT.equals(familyRole); }

    @Override
    public String toString() {
        return "User{" +
                "uid='" + uid + '\'' +
                ", fullName='" + fullName + '\'' +
                ", email='" + email + '\'' +
                ", phone='" + phone + '\'' +
                ", password='" + password + '\'' +
                ", isAdmin=" + isAdmin +
                ", familyId='" + familyId + '\'' +
                ", familyRole='" + familyRole + '\'' +
                '}';
    }
}
