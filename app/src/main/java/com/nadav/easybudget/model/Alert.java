package com.nadav.easybudget.model;

import androidx.annotation.NonNull;

public class Alert {

    @NonNull
    private String id;

    private String uid;
    private String message;
    private String type;
    private long createdAt;
    private boolean resolved;

    // חובה לפיירבייס
    public Alert() {}

    public Alert(@NonNull String id, String uid, String message, String type, long createdAt, boolean resolved) {
        this.id = id;
        this.uid = uid;
        this.message = message;
        this.type = type;
        this.createdAt = createdAt;
        this.resolved = resolved;
    }

    @NonNull
    public String getId() { return id; }
    public void setId(@NonNull String id) { this.id = id; }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public boolean isResolved() { return resolved; }
    public void setResolved(boolean resolved) { this.resolved = resolved; }

    @Override
    public String toString() {
        return "Alert{" +
                "id='" + id + '\'' +
                ", uid='" + uid + '\'' +
                ", message='" + message + '\'' +
                ", type='" + type + '\'' +
                ", createdAt=" + createdAt +
                ", resolved=" + resolved +
                '}';
    }
}
