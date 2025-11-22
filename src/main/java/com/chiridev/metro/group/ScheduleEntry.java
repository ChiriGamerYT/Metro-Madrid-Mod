package com.chiridev.metro.group;

public class ScheduleEntry {
    private String id;
    private String mode; // interval or daily
    private int intervalMinutes;
    private int hour;
    private int minute;
    private String scope; // station, group, all
    private String stationId;
    private String groupId;
    private String action; // on/off/toggle
    private int intensity;
    private long nextRun;

    public ScheduleEntry() {}

    public ScheduleEntry(String id, String mode, int intervalMinutes, int hour, int minute,
                         String scope, String stationId, String groupId, String action, int intensity, long nextRun) {
        this.id = id;
        this.mode = mode;
        this.intervalMinutes = intervalMinutes;
        this.hour = hour;
        this.minute = minute;
        this.scope = scope;
        this.stationId = stationId;
        this.groupId = groupId;
        this.action = action;
        this.intensity = intensity;
        this.nextRun = nextRun;
    }

    public String getId() { return id; }
    public String getMode() { return mode; }
    public int getIntervalMinutes() { return intervalMinutes; }
    public int getHour() { return hour; }
    public int getMinute() { return minute; }
    public String getScope() { return scope; }
    public String getStationId() { return stationId; }
    public String getGroupId() { return groupId; }
    public String getAction() { return action; }
    public int getIntensity() { return intensity; }
    public long getNextRun() { return nextRun; }
    public void setNextRun(long nextRun) { this.nextRun = nextRun; }
}
