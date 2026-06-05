package com.nadav.easybudget.model;

/**
 * Represents a single member inside a Family's members map.
 * Stored at: families/{familyId}/members/{uid}/
 */
public class FamilyMember {

    private String uid;
    private String displayName;
    private String role;       // Family.ROLE_PARENT or Family.ROLE_CHILD
    private long   joinedAt;

    /** Required no-arg constructor for Firebase deserialization */
    public FamilyMember() {}

    public FamilyMember(String uid, String displayName, String role, long joinedAt) {
        this.uid         = uid;
        this.displayName = displayName;
        this.role        = role;
        this.joinedAt    = joinedAt;
    }

    // ---- Getters / Setters ----

    public String getUid()                    { return uid; }
    public void   setUid(String uid)          { this.uid = uid; }

    public String getDisplayName()                       { return displayName; }
    public void   setDisplayName(String displayName)    { this.displayName = displayName; }

    public String getRole()                   { return role; }
    public void   setRole(String role)        { this.role = role; }

    public long   getJoinedAt()               { return joinedAt; }
    public void   setJoinedAt(long joinedAt)  { this.joinedAt = joinedAt; }

    public boolean isParent() {
        return Family.ROLE_PARENT.equals(role);
    }

    @Override
    public String toString() {
        return "FamilyMember{uid='" + uid + "', displayName='" + displayName +
               "', role='" + role + "'}";
    }
}
