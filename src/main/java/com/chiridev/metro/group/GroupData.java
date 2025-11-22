package com.chiridev.metro.group;

public class GroupData {

    private String type;      
    private boolean on;       
    private int intensity;    
    private boolean enabled;  

    public GroupData() {
        this.type = "light";
        this.on = false;
        this.intensity = 15;
        this.enabled = true;
    }

    public GroupData(String type, boolean on, int intensity, boolean enabled) {
        this.type = type;
        this.on = on;
        this.intensity = intensity;
        this.enabled = enabled;
    }

    public String getType() {
        return type;
    }

    public boolean isOn() {
        return on;
    }

    public int getIntensity() {
        return intensity;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setType(String type) {
        this.type = type;
    }

    public void setOn(boolean on) {
        this.on = on;
    }

    public void setIntensity(int intensity) {
        this.intensity = intensity;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}