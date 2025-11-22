package com.chiridev.metro.group;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StationMetadata {

    @Deprecated
    private String lineName = "";
    @Deprecated
    private String color = "#ffd159";

    private List<StationLine> lines = new ArrayList<>();
    private Set<String> manualLinks = new HashSet<>();
    private Map<String, StationLinkStyle> linkStyles = new HashMap<>();
    private Double manualX;
    private Double manualZ;
    private boolean maintenance = false;
    private String maintenanceNote = "";
    private long maintenanceSince = 0L;

    public List<StationLine> getLines() {
        migrateLegacy();
        if (lines == null) {
            lines = new ArrayList<>();
        }
        return lines;
    }

    public void setLines(List<StationLine> lines) {
        this.lines = (lines != null) ? new ArrayList<>(lines) : new ArrayList<>();
        this.lineName = null;
        this.color = null;
    }

    public void addLine(String name, String color) {
        StationLine line = new StationLine(name, color);
        getLines().add(line);
    }

    public void removeLine(int index) {
        if (index < 0) return;
        List<StationLine> current = getLines();
        if (index >= current.size()) return;
        current.remove(index);
    }

    public Set<String> getManualLinks() {
        if (manualLinks == null) {
            manualLinks = new HashSet<>();
        }
        return manualLinks;
    }

    public Map<String, StationLinkStyle> getLinkStyles() {
        if (linkStyles == null) {
            linkStyles = new HashMap<>();
        }
        return linkStyles;
    }

    public StationLinkStyle getLinkStyle(String stationId) {
        if (stationId == null) return null;
        return getLinkStyles().get(stationId);
    }

    public void addLink(String stationId, String lineName, String color) {
        if (stationId == null || stationId.isBlank()) return;
        getManualLinks().add(stationId);
        setLinkStyle(stationId, lineName, color);
    }

    public void removeLink(String stationId) {
        if (stationId == null) return;
        getManualLinks().remove(stationId);
        removeLinkStyle(stationId);
    }

    public void setLinkStyle(String stationId, String lineName, String color) {
        if (stationId == null) return;
        StationLinkStyle style = new StationLinkStyle();
        style.setLine(lineName);
        style.setColor(color);
        getLinkStyles().put(stationId, style);
    }

    public void removeLinkStyle(String stationId) {
        if (stationId == null || linkStyles == null) return;
        linkStyles.remove(stationId);
    }

    public Double getManualX() {
        return manualX;
    }

    public Double getManualZ() {
        return manualZ;
    }

    public void setManualPosition(Double x, Double z) {
        if (x == null || z == null) {
            manualX = null;
            manualZ = null;
        } else {
            manualX = x;
            manualZ = z;
        }
    }

    public boolean hasManualPosition() {
        return manualX != null && manualZ != null;
    }

    public boolean isMaintenance() {
        return maintenance;
    }

    public void setMaintenance(boolean maintenance) {
        this.maintenance = maintenance;
    }

    public String getMaintenanceNote() {
        return maintenanceNote != null ? maintenanceNote : "";
    }

    public void setMaintenanceNote(String maintenanceNote) {
        this.maintenanceNote = maintenanceNote != null ? maintenanceNote : "";
    }

    public long getMaintenanceSince() {
        return maintenanceSince;
    }

    public void setMaintenanceSince(long maintenanceSince) {
        this.maintenanceSince = maintenanceSince;
    }

    private void migrateLegacy() {
        if (lines != null && !lines.isEmpty()) return;
        if (lineName != null && !lineName.isBlank()) {
            addLine(lineName, color);
            lineName = null;
            color = null;
        }
    }

    public static class StationLine {
        private String name = "";
        private String color = "#ffd159";

        public StationLine() {
        }

        public StationLine(String name, String color) {
            this.name = name != null ? name : "";
            this.color = (color != null && !color.isBlank()) ? color : "#ffd159";
        }

        public String getName() {
            return name != null ? name : "";
        }

        public void setName(String name) {
            this.name = name != null ? name : "";
        }

        public String getColor() {
            return color != null ? color : "#ffd159";
        }

        public void setColor(String color) {
            this.color = (color != null && !color.isBlank()) ? color : "#ffd159";
        }
    }

    public static class StationLinkStyle {
        private String line = "";
        private String color = "#ffd159";

        public String getLine() {
            return line != null ? line : "";
        }

        public void setLine(String line) {
            this.line = line != null ? line : "";
        }

        public String getColor() {
            return color != null ? color : "#ffd159";
        }

        public void setColor(String color) {
            this.color = (color != null && !color.isBlank()) ? color : "#ffd159";
        }
    }
}
