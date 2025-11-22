package com.chiridev.metro.group;

public class ActionLog {
    private String id;
    private long timestamp;
    private String user;
    private String action;
    private String detail;

    public ActionLog() {}

    public ActionLog(String id, long timestamp, String user, String action, String detail) {
        this.id = id;
        this.timestamp = timestamp;
        this.user = user;
        this.action = action;
        this.detail = detail;
    }

    public String getId() { return id; }
    public long getTimestamp() { return timestamp; }
    public String getUser() { return user; }
    public String getAction() { return action; }
    public String getDetail() { return detail; }
}
