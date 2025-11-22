package com.chiridev.metro.group;

public class SystemAlert {
    private String id;
    private String user;
    private String reason;
    private String dimension;
    private int x;
    private int y;
    private int z;
    private long created;

    public SystemAlert() {}

    public SystemAlert(String id, String user, String reason, String dimension, int x, int y, int z, long created) {
        this.id = id;
        this.user = user;
        this.reason = reason;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.created = created;
    }

    public String getId() { return id; }
    public String getUser() { return user; }
    public String getReason() { return reason; }
    public String getDimension() { return dimension; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public long getCreated() { return created; }
}
