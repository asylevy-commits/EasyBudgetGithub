package com.nadav.easybudget.model;

import androidx.annotation.NonNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents a family unit in EasyBudget.
 * Stored at: families/{familyId}/
 */
public class Family {

    public static final String ROLE_PARENT = "parent";
    public static final String ROLE_CHILD  = "child";

    private String familyId;
    private String familyName;
    private String familyCode;   // 6-char alphanumeric invite code
    private String ownerUid;
    private long   createdAt;

    // members map: uid -> FamilyMember
    // Firebase serialises Map<String,Object> cleanly
    private Map<String, FamilyMember> members;

    /** Required no-arg constructor for Firebase deserialization */
    public Family() {
        members = new HashMap<>();
    }

    public Family(@NonNull String familyId,
                  @NonNull String familyName,
                  @NonNull String familyCode,
                  @NonNull String ownerUid,
                  long createdAt) {
        this.familyId  = familyId;
        this.familyName = familyName;
        this.familyCode = familyCode;
        this.ownerUid  = ownerUid;
        this.createdAt = createdAt;
        this.members   = new HashMap<>();
    }

    // ---- Getters / Setters ----

    public String getFamilyId()                      { return familyId; }
    public void   setFamilyId(String familyId)       { this.familyId = familyId; }

    public String getFamilyName()                    { return familyName; }
    public void   setFamilyName(String familyName)   { this.familyName = familyName; }

    public String getFamilyCode()                    { return familyCode; }
    public void   setFamilyCode(String familyCode)   { this.familyCode = familyCode; }

    public String getOwnerUid()                      { return ownerUid; }
    public void   setOwnerUid(String ownerUid)       { this.ownerUid = ownerUid; }

    public long   getCreatedAt()                     { return createdAt; }
    public void   setCreatedAt(long createdAt)       { this.createdAt = createdAt; }

    public Map<String, FamilyMember> getMembers()            { return members; }
    public void setMembers(Map<String, FamilyMember> members) { this.members = members; }

    @Override
    public String toString() {
        return "Family{familyId='" + familyId + "', familyName='" + familyName +
               "', familyCode='" + familyCode + "', ownerUid='" + ownerUid + "'}";
    }
}
