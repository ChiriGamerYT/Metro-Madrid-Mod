package com.chiridev.metro.group;

import com.chiridev.metro.web.BlockTracker;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class GroupManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // stationId -> (groupId -> GroupData)
    static Map<String, Map<String, GroupData>> stations = new HashMap<>();
    static Map<String, StationMetadata> stationMetadata = new HashMap<>();
    static List<SystemAlert> alerts = new ArrayList<>();
    public static Map<String, String> panelCredentials = new HashMap<>();
    static List<ActionLog> actionLogs = new ArrayList<>();
    static List<ScheduleEntry> schedules = new ArrayList<>();

    private static Path configPath;
    private static Path credentialsPath;
    private static MinecraftServer currentServer;
    private static java.util.concurrent.ScheduledExecutorService scheduler;
    private static String sessionId;

    public static void init(MinecraftServer server) {
        currentServer = server;
        Path worldDir = server.getWorldPath(LevelResource.ROOT).resolve("data");
        try {
            Files.createDirectories(worldDir);
        } catch (IOException e) {
            System.err.println("[MetroMadrid] No se pudo crear el directorio de datos: " + e.getMessage());
        }
        configPath = worldDir.resolve("metro_madrid.json");
        credentialsPath = worldDir.resolve("panel_credentials.json");
        if (Files.exists(configPath)) {
            loadFromDisk();
        } else {
            stations = new HashMap<>();
            stationMetadata = new HashMap<>();
            alerts = new ArrayList<>();
            actionLogs = new ArrayList<>();
            schedules = new ArrayList<>();
            saveToDisk();
        }
        loadCredentials();
        startScheduler();
        sessionId = UUID.randomUUID().toString();
    }

    public static void unload() {
        saveToDisk();
        configPath = null;
        credentialsPath = null;
        currentServer = null;
        stations.clear();
        stationMetadata.clear();
        alerts.clear();
        panelCredentials.clear();
        actionLogs.clear();
        schedules.clear();
        stopScheduler();
        sessionId = null;
    }

    public static String getSessionId() {
        return sessionId;
    }

    public static boolean isWorldLoaded() {
        return currentServer != null && configPath != null;
    }

    public static Map<String, Object> getDiagnosticsSnapshot() {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> stationStats = new ArrayList<>();
        List<Map<String, Object>> issues = new ArrayList<>();
        long now = System.currentTimeMillis();

        stations.forEach((stationId, groups) -> {
            int total = 0;
            int lightsTotal = 0;
            int lightsOn = 0;
            int redstoneTotal = 0;
            int redstoneOn = 0;
            int disabled = 0;
            for (Map.Entry<String, GroupData> entry : groups.entrySet()) {
                total++;
                GroupData data = entry.getValue();
                if (!data.isEnabled()) {
                    disabled++;
                }
                if ("light".equalsIgnoreCase(data.getType())) {
                    lightsTotal++;
                    if (data.isOn()) lightsOn++;
                } else {
                    redstoneTotal++;
                    if (data.isOn()) redstoneOn++;
                }
            }
            Map<String, Object> stat = new HashMap<>();
            stat.put("stationId", stationId);
            stat.put("groups", total);
            stat.put("lightsTotal", lightsTotal);
            stat.put("lightsOn", lightsOn);
            stat.put("redstoneTotal", redstoneTotal);
            stat.put("redstoneOn", redstoneOn);
            stat.put("disabled", disabled);
            stationStats.add(stat);

            StationMetadata meta = stationMetadata.get(stationId);
            if (meta == null) {
                issues.add(issue("warning", stationId, "Sin metadatos", "Esta estación no tiene configuración de líneas ni posición."));
            } else {
                if (!meta.hasManualPosition()) {
                    issues.add(issue("info", stationId, "Sin coordenadas", "Define una posición manual para ubicarla en el mapa."));
                }
                if (meta.getLines().isEmpty()) {
                    issues.add(issue("info", stationId, "Sin líneas asignadas", "Añade la estación a una línea para colorearla en el mapa."));
                }
            }
            if (disabled > 0) {
                issues.add(issue("warning", stationId, "Grupos deshabilitados", disabled + " grupos están fuera de servicio."));
            }
        });

        stationMetadata.forEach((stationId, meta) -> {
            for (String link : meta.getManualLinks()) {
                if (!stations.containsKey(link)) {
                    issues.add(issue("info", stationId, "Enlace huérfano", "El enlace apunta a " + link + " que no existe."));
                }
            }
        });

        BlockTracker.getUnconfiguredBlocks().forEach(block -> {
            String coords = block.x() + "," + block.y() + "," + block.z();
            String detail = "Bloque " + block.blockType() + " sin estación/grupo en " + block.dimension() + " @ " + coords;
            issues.add(issue("warning", "SIN_CONFIG", "Bloque sin configurar", detail));
        });

        result.put("generatedAt", now);
        result.put("stations", stationStats);
        result.put("issues", issues);
        return result;
    }

    private static Map<String, Object> issue(String severity, String stationId, String title, String detail) {
        Map<String, Object> map = new HashMap<>();
        map.put("severity", severity);
        map.put("stationId", stationId);
        map.put("title", title);
        map.put("detail", detail);
        return map;
    }

    public static Path getDataDir() {
        return configPath != null ? configPath.getParent() : null;
    }

    public static void loadFromDisk() {
        if (configPath == null) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(configPath)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root.isJsonObject() && root.getAsJsonObject().has("stations")) {
                JsonObject obj = root.getAsJsonObject();
                Type type = new TypeToken<Map<String, Map<String, GroupData>>>() {}.getType();
                Map<String, Map<String, GroupData>> loadedStations = GSON.fromJson(obj.get("stations"), type);
                Type metaType = new TypeToken<Map<String, StationMetadata>>() {}.getType();
                Map<String, StationMetadata> loadedMeta = obj.has("metadata")
                        ? GSON.fromJson(obj.get("metadata"), metaType)
                        : new HashMap<>();
                Type alertType = new TypeToken<List<SystemAlert>>() {}.getType();
                List<SystemAlert> loadedAlerts = obj.has("alerts")
                        ? GSON.fromJson(obj.get("alerts"), alertType)
                        : new ArrayList<>();
                Type scheduleType = new TypeToken<List<ScheduleEntry>>() {}.getType();
                List<ScheduleEntry> loadedSchedules = obj.has("schedules")
                        ? GSON.fromJson(obj.get("schedules"), scheduleType)
                        : new ArrayList<>();
                Type logType = new TypeToken<List<ActionLog>>() {}.getType();
                List<ActionLog> loadedLogs = obj.has("logs")
                        ? GSON.fromJson(obj.get("logs"), logType)
                        : new ArrayList<>();
                stations = (loadedStations != null) ? loadedStations : new HashMap<>();
                stationMetadata = (loadedMeta != null) ? loadedMeta : new HashMap<>();
                alerts = (loadedAlerts != null) ? loadedAlerts : new ArrayList<>();
                schedules = (loadedSchedules != null) ? loadedSchedules : new ArrayList<>();
                actionLogs = (loadedLogs != null) ? loadedLogs : new ArrayList<>();
            } else {
                Type type = new TypeToken<Map<String, Map<String, GroupData>>>() {}.getType();
                Map<String, Map<String, GroupData>> loaded = GSON.fromJson(root, type);
                stations = (loaded != null) ? loaded : new HashMap<>();
                stationMetadata = new HashMap<>();
                alerts = new ArrayList<>();
                schedules = new ArrayList<>();
                actionLogs = new ArrayList<>();
            }
            System.out.println("[MetroMadrid] Config cargada.");

        } catch (Exception e) {
            System.err.println("[MetroMadrid] Error cargando config: " + e.getMessage());
        }
    }

    public static void saveToDisk() {
        if (configPath == null) {
            return;
        }
        try (BufferedWriter writer = Files.newBufferedWriter(configPath)) {
            JsonObject root = new JsonObject();
            root.add("stations", GSON.toJsonTree(stations));
            root.add("metadata", GSON.toJsonTree(stationMetadata));
            root.add("alerts", GSON.toJsonTree(alerts));
            root.add("schedules", GSON.toJsonTree(schedules));
            root.add("logs", GSON.toJsonTree(actionLogs));
            GSON.toJson(root, writer);
            System.out.println("[MetroMadrid] Config guardada.");
        } catch (IOException e) {
            System.err.println("[MetroMadrid] Error guardando JSON: " + e.getMessage());
        }
    }

    public static void reload() {
        if (configPath == null) {
            return;
        }
        loadFromDisk();
    }

    public static Map<String, Map<String, GroupData>> getStations() {
        return Collections.unmodifiableMap(stations);
    }

    public static Map<String, GroupData> getGroups(String stationId) {
        if (stationId == null) return Collections.emptyMap();
        return stations.getOrDefault(stationId.toUpperCase(), Collections.emptyMap());
    }

    public static GroupData getGroup(String stationId, String groupId) {
        if (stationId == null || groupId == null) return null;
        Map<String, GroupData> groups = stations.get(stationId.toUpperCase());
        if (groups == null) return null;
        return groups.get(groupId.toUpperCase());
    }

    public static void addGroup(String station, String group, String type) {
        if (station == null || group == null) return;
        String stationKey = station.toUpperCase();
        String groupKey = group.toUpperCase();
        stations.computeIfAbsent(stationKey, k -> new HashMap<>());
        stations.get(stationKey).put(groupKey, new GroupData(type, false, type.equals("light") ? 15 : 0, true));
        saveToDisk();
    }

    public static boolean removeGroup(String stationId, String groupId) {
        if (stationId == null || groupId == null) return false;
        String stationKey = stationId.toUpperCase();
        String groupKey = groupId.toUpperCase();
        Map<String, GroupData> groups = stations.get(stationKey);
        if (groups == null || !groups.containsKey(groupKey)) return false;
        groups.remove(groupKey);
        if (groups.isEmpty()) {
            stations.remove(stationKey);
        }
        saveToDisk();
        return true;
    }

    public static boolean removeStation(String stationId) {
        if (stationId == null || stationId.isBlank()) return false;
        String key = stationId.toUpperCase();
        boolean removed = stations.remove(key) != null;
        stationMetadata.remove(key);
        if (removed) {
            saveToDisk();
        }
        return removed;
    }

    /**
     * Actualiza el estado de un grupo (on/intensity).
     * Si el grupo no existe, no hace nada.
     */
    public static void updateGroup(String stationId, String groupId, boolean on, int intensity) {
        GroupData data = getGroup(stationId, groupId);
        if (data == null) {
            System.out.println("[MetroMadrid] updateGroup: grupo no encontrado " + stationId + " / " + groupId);
            return;
        }

        data.setOn(on);
        if ("light".equals(data.getType())) {
            data.setIntensity(Math.max(0, Math.min(15, intensity)));
        }

        saveToDisk();
        System.out.println("[MetroMadrid] Grupo actualizado: " + stationId + " / " + groupId +
                " -> on=" + on + ", intensity=" + intensity);
    }

    public static boolean isValidId(String id) {
        return id != null && id.matches("[A-Z0-9-]+");
    }

    public static boolean hasGroup(String stationId, String groupId) {
        Map<String, GroupData> groups = stations.get(stationId != null ? stationId.toUpperCase() : null);
        if (groups == null) return false;
        return groups.containsKey(groupId != null ? groupId.toUpperCase() : null);
    }

    public static boolean hasStation(String stationId) {
        return stationId != null && stations.containsKey(stationId.toUpperCase());
    }

    public static Map<String, StationMetadata> getStationMetadataSnapshot() {
        return Collections.unmodifiableMap(stationMetadata);
    }

    public static StationMetadata getStationMetadata(String stationId) {
        if (stationId == null) return null;
        return stationMetadata.get(stationId.toUpperCase());
    }

    private static StationMetadata getOrCreateMetadata(String stationId) {
        if (stationId == null || stationId.isBlank()) return null;
        String key = stationId.toUpperCase();
        StationMetadata meta = stationMetadata.computeIfAbsent(key, s -> new StationMetadata());
        return meta;
    }

    public static boolean isStationInMaintenance(String stationId) {
        StationMetadata meta = getStationMetadata(stationId);
        return meta != null && meta.isMaintenance();
    }

    public static void setStationMaintenance(String stationId, boolean active, String note) {
        String key = stationId != null ? stationId.toUpperCase() : null;
        StationMetadata meta = getOrCreateMetadata(key);
        if (meta == null) return;
        meta.setMaintenance(active);
        meta.setMaintenanceNote(active ? note : "");
        meta.setMaintenanceSince(active ? System.currentTimeMillis() : 0L);
        if (active) {
            applyActionToStations(key, "off", 0);
        }
        saveToDisk();
    }

    public static boolean applyStationAction(String stationId, String action, int intensity) {
        return applyActionToStationInternal(stationId, action, intensity);
    }

    public static boolean applyGroupAction(String stationId, String groupsCsv, String action, int intensity) {
        if (stationId == null || stationId.isBlank() || groupsCsv == null || groupsCsv.isBlank()) return false;
        String key = stationId.toUpperCase();
        if (isStationInMaintenance(key)) return false;
        Map<String, GroupData> stationGroups = stations.get(key);
        if (stationGroups == null || stationGroups.isEmpty()) return false;
        String act = action == null ? "on" : action.toLowerCase();
        boolean applied = false;
        for (String part : groupsCsv.split("\\s*,\\s*")) {
            if (part.isBlank()) continue;
            String groupId = part.toUpperCase();
            GroupData data = stationGroups.get(groupId);
            if (data == null) continue;
            applyActionToGroup(key, groupId, data, act, intensity);
            applied = true;
        }
        return applied;
    }

    public static void setStationLines(String stationId, List<StationMetadata.StationLine> lines) {
        if (stationId == null) return;
        String key = stationId.toUpperCase();
        StationMetadata meta = stationMetadata.computeIfAbsent(key, s -> new StationMetadata());
        meta.setLines(lines);
        saveToDisk();
    }

    public static List<StationMetadata.StationLine> getStationLines(String stationId) {
        StationMetadata meta = getStationMetadata(stationId);
        if (meta == null) return new ArrayList<>();
        return meta.getLines();
    }

    public static void addManualLink(String stationId, String targetStation, String lineName, String color) {
        if (stationId == null || targetStation == null) return;
        String key = stationId.toUpperCase();
        String targetKey = targetStation.toUpperCase();
        if (key.equals(targetKey)) return;
        StationMetadata meta = stationMetadata.computeIfAbsent(key, s -> new StationMetadata());
        StationMetadata target = stationMetadata.computeIfAbsent(targetKey, s -> new StationMetadata());
        meta.addLink(targetKey, lineName, color);
        target.addLink(key, lineName, color);
        saveToDisk();
    }

    public static void setStationPosition(String stationId, Double x, Double z) {
        if (stationId == null) return;
        String key = stationId.toUpperCase();
        StationMetadata meta = stationMetadata.computeIfAbsent(key, s -> new StationMetadata());
        if (x == null || z == null) {
            meta.setManualPosition(null, null);
        } else {
            meta.setManualPosition(x, z);
        }
        saveToDisk();
    }

    public static Double getManualX(String stationId) {
        StationMetadata meta = getStationMetadata(stationId);
        return meta != null ? meta.getManualX() : null;
    }

    public static Double getManualZ(String stationId) {
        StationMetadata meta = getStationMetadata(stationId);
        return meta != null ? meta.getManualZ() : null;
    }

    public static void removeManualLink(String stationId, String targetStation) {
        if (stationId == null || targetStation == null) return;
        String key = stationId.toUpperCase();
        String targetKey = targetStation.toUpperCase();
        StationMetadata meta = stationMetadata.get(key);
        StationMetadata target = stationMetadata.get(targetKey);
        if (meta != null) {
            meta.removeLink(targetKey);
        }
        if (target != null) {
            target.removeLink(key);
        }
        saveToDisk();
    }

    public static void assignBlockTo(net.minecraft.server.level.ServerPlayer player, long posLong, String stationId, String groupId) {
        if (player == null || stationId == null || groupId == null) return;
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.of(posLong);
        var level = player.level();
        var be = level.getBlockEntity(pos);
        if (be instanceof com.chiridev.metro.blockentity.LightBlockEntity light) {
            com.chiridev.metro.blockentity.LightBlockEntity target = light;
            if (light.getCopySource() != null && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.minecraft.core.BlockPos root = com.chiridev.metro.blockentity.LightBlockEntity.findRoot(serverLevel, pos);
                if (root != null) {
                    var rootBe = serverLevel.getBlockEntity(root);
                    if (rootBe instanceof com.chiridev.metro.blockentity.LightBlockEntity rootLight) {
                        target = rootLight;
                    }
                }
            }
            target.setStationAndGroup(stationId, groupId);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.metromadrid.prefix")
                    .append(net.minecraft.network.chat.Component.translatable("message.metromadrid.metro_customizer.assigned_light", stationId, groupId)));
        } else if (be instanceof com.chiridev.metro.blockentity.RedstoneBlockEntity redstone) {
            redstone.setStationAndGroup(stationId, groupId);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.metromadrid.prefix")
                    .append(net.minecraft.network.chat.Component.translatable("message.metromadrid.metro_customizer.assigned_redstone", stationId, groupId)));
        } else if (be instanceof com.chiridev.metro.blockentity.OperatorButtonBlockEntity button) {
            button.setStationAndGroup(stationId, groupId);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.metromadrid.prefix")
                    .append(net.minecraft.network.chat.Component.translatable("message.metromadrid.metro_customizer.assigned_redstone", stationId, groupId)));
        } else {
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.metromadrid.prefix")
                    .append(net.minecraft.network.chat.Component.translatable("message.metromadrid.metro_customizer.not_compatible")));
        }
    }

    public static void mergeRoots(net.minecraft.server.level.ServerPlayer player, long keepPosLong, long mergePosLong) {
        if (player == null) return;
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        net.minecraft.core.BlockPos keepPos = net.minecraft.core.BlockPos.of(keepPosLong);
        net.minecraft.core.BlockPos mergePos = net.minecraft.core.BlockPos.of(mergePosLong);
        var keepBe = level.getBlockEntity(keepPos);
        var mergeBe = level.getBlockEntity(mergePos);
        if (!(keepBe instanceof com.chiridev.metro.blockentity.LightBlockEntity keep) ||
            !(mergeBe instanceof com.chiridev.metro.blockentity.LightBlockEntity merge)) {
            return;
        }
        if (keep.getStationId().isEmpty() || keep.getGroupId().isEmpty()) return;
        String station = keep.getStationId();
        String group = keep.getGroupId();

        // BFS sobre el componente de merge para reencadenarlo al jefe keep
        java.util.ArrayDeque<net.minecraft.core.BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<net.minecraft.core.BlockPos> visited = new java.util.HashSet<>();
        queue.add(mergePos);
        visited.add(mergePos);

        java.util.Map<net.minecraft.core.BlockPos, net.minecraft.core.BlockPos> parent = new java.util.HashMap<>();
        parent.put(mergePos, keepPos);

        while (!queue.isEmpty()) {
            net.minecraft.core.BlockPos current = queue.poll();
            com.chiridev.metro.blockentity.LightBlockEntity currentBe = (com.chiridev.metro.blockentity.LightBlockEntity) level.getBlockEntity(current);
            net.minecraft.core.BlockPos parentPos = parent.get(current);
            int depth = 1;
            if (parentPos != null && level.getBlockEntity(parentPos) instanceof com.chiridev.metro.blockentity.LightBlockEntity parentBe) {
                depth = parentBe.getCopySource() == null ? 1 : parentBe.getCopyDepth() + 1;
            }
            currentBe.setStationFromNeighbor(station, group, parentPos, depth);

            for (var dir : net.minecraft.core.Direction.values()) {
                net.minecraft.core.BlockPos neighbor = current.relative(dir);
                if (visited.contains(neighbor) || neighbor.equals(keepPos)) continue;
                var be = level.getBlockEntity(neighbor);
                if (be instanceof com.chiridev.metro.blockentity.LightBlockEntity) {
                    visited.add(neighbor);
                    parent.put(neighbor, current);
                    queue.add(neighbor);
                }
            }
        }

        player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.metromadrid.prefix")
                .append(net.minecraft.network.chat.Component.translatable("message.metromadrid.metro_customizer.assigned_light", station, group)));
    }

    public static List<SystemAlert> getAlerts() {
        return new ArrayList<>(alerts);
    }

    public static boolean addAlert(String user, String reason, String dimension, int x, int y, int z) {
        if (reason == null || reason.isBlank()) return false;
        String normalized = normalizeReason(reason);
        long now = System.currentTimeMillis();
        for (SystemAlert alert : alerts) {
            if (!alert.getDimension().equals(dimension)) continue;
            int dx = alert.getX() - x;
            int dy = alert.getY() - y;
            int dz = alert.getZ() - z;
            int dist2 = dx * dx + dy * dy + dz * dz;
            if (dist2 > 25) continue; // más de 5 bloques de diferencia
            if (similarReason(normalized, normalizeReason(alert.getReason()))) {
                return false;
            }
        }
        String id = java.util.UUID.randomUUID().toString();
        alerts.add(new SystemAlert(id, user, reason, dimension, x, y, z, now));
        saveToDisk();
        return true;
    }

    public static void removeAlert(String id) {
        alerts.removeIf(a -> a.getId().equals(id));
        saveToDisk();
    }

    private static String normalizeReason(String reason) {
        return reason == null ? "" : reason.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean similarReason(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        Set<String> sa = new HashSet<>(List.of(a.split("\\s+")));
        Set<String> sb = new HashSet<>(List.of(b.split("\\s+")));
        if (sa.isEmpty() || sb.isEmpty()) return false;
        Set<String> inter = new HashSet<>(sa);
        inter.retainAll(sb);
        Set<String> uni = new HashSet<>(sa);
        uni.addAll(sb);
        double jaccard = (double) inter.size() / (double) uni.size();
        return jaccard >= 0.7;
    }

    public static void addLog(String user, String action, String detail) {
        if (user == null || user.isBlank()) user = "unknown";
        if (action == null) action = "";
        if (detail == null) detail = "";
        actionLogs.add(new ActionLog(java.util.UUID.randomUUID().toString(), System.currentTimeMillis(), user, action, detail));
        if (actionLogs.size() > 500) {
            actionLogs = new ArrayList<>(actionLogs.subList(actionLogs.size() - 500, actionLogs.size()));
        }
        saveToDisk();
    }

    public static List<ActionLog> getLogs() {
        return new ArrayList<>(actionLogs);
    }

    public static List<ScheduleEntry> getSchedules() {
        return new ArrayList<>(schedules);
    }

    public static String addSchedule(ScheduleEntry entry) {
        if (entry == null) return null;
        String id = java.util.UUID.randomUUID().toString();
        entry = new ScheduleEntry(id,
                entry.getMode(), entry.getIntervalMinutes(), entry.getHour(), entry.getMinute(),
                entry.getScope(), entry.getStationId(), entry.getGroupId(), entry.getAction(), entry.getIntensity(),
                computeNextRun(entry));
        schedules.add(entry);
        saveToDisk();
        return id;
    }

    public static void removeSchedule(String id) {
        schedules.removeIf(s -> s.getId().equals(id));
        saveToDisk();
    }

    private static long computeNextRun(ScheduleEntry entry) {
        long now = System.currentTimeMillis();
        if ("interval".equalsIgnoreCase(entry.getMode())) {
            long mins = Math.max(1, entry.getIntervalMinutes());
            return now + mins * 60_000L;
        }
        // daily
        java.time.LocalDateTime nowDt = java.time.LocalDateTime.now();
        java.time.LocalDateTime target = nowDt.withHour(entry.getHour()).withMinute(entry.getMinute()).withSecond(0).withNano(0);
        if (!target.isAfter(nowDt)) {
            target = target.plusDays(1);
        }
        return target.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static void startScheduler() {
        if (scheduler != null) return;
        scheduler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(() -> {
            try {
                tickSchedules();
            } catch (Exception e) {
                System.err.println("[MetroMadrid] Error en scheduler: " + e.getMessage());
            }
        }, 5, 5, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static void stopScheduler() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    private static void tickSchedules() {
        if (currentServer == null) return;
        long now = System.currentTimeMillis();
        List<ScheduleEntry> due = new ArrayList<>();
        for (ScheduleEntry s : schedules) {
            if (s.getNextRun() <= now) {
                due.add(s);
            }
        }
        if (due.isEmpty()) return;
        for (ScheduleEntry s : due) {
            s.setNextRun(computeNextRun(s));
        }
        saveToDisk();
        for (ScheduleEntry s : due) {
            currentServer.execute(() -> applySchedule(s));
        }
    }

    private static void applySchedule(ScheduleEntry entry) {
        String action = entry.getAction() == null ? "on" : entry.getAction().toLowerCase();
        int intensity = entry.getIntensity();
        switch (entry.getScope()) {
            case "all" -> {
                applyActionToStations(String.join(",", stations.keySet()), action, intensity);
                addLog("timer", "schedule_all", action);
            }
            case "station" -> {
                if (applyActionToStationInternal(entry.getStationId(), action, intensity)) {
                    addLog("timer", "schedule_station", entry.getStationId() + " -> " + action);
                }
            }
            case "group" -> {
                String station = entry.getStationId();
                String group = entry.getGroupId();
                if (station == null || station.isBlank() || group == null || group.isBlank()) return;
                if (isStationInMaintenance(station)) return;
                List<String> groups = List.of(group.split("\\s*,\\s*"));
                for (String g : groups) {
                    GroupData data = getGroup(station, g);
                    if (data != null) {
                        applyActionToGroup(station.toUpperCase(), g.toUpperCase(), data, action, intensity);
                        addLog("timer", "schedule_group", station + "/" + g + " -> " + action);
                    }
                }
            }
        }
    }

    private static void applyActionToStations(String stationList, String action, int intensity) {
        if (stationList == null || stationList.isBlank()) return;
        for (String station : stationList.split("\\s*,\\s*")) {
            if (station.isBlank()) continue;
            applyActionToStationInternal(station, action, intensity);
        }
    }

    private static boolean applyActionToStationInternal(String stationId, String action, int intensity) {
        if (stationId == null || stationId.isBlank()) return false;
        String key = stationId.toUpperCase();
        if (isStationInMaintenance(key)) return false;
        Map<String, GroupData> stationGroups = stations.get(key);
        if (stationGroups == null || stationGroups.isEmpty()) return false;
        String act = action == null ? "on" : action.toLowerCase();
        for (Map.Entry<String, GroupData> entry : stationGroups.entrySet()) {
            applyActionToGroup(key, entry.getKey(), entry.getValue(), act, intensity);
        }
        return true;
    }

    private static void applyActionToGroup(String stationId, String groupId, GroupData data, String action, int intensity) {
        switch (action) {
            case "on" -> updateGroup(stationId, groupId, true,
                    "light".equalsIgnoreCase(data.getType()) ? intensity : 15);
            case "off" -> updateGroup(stationId, groupId, false, data.getIntensity());
            case "toggle" -> updateGroup(stationId, groupId, !data.isOn(), data.getIntensity());
        }
    }

    public static boolean runScheduleById(String id, String userLabel) {
        if (id == null) return false;
        ScheduleEntry found = schedules.stream().filter(s -> id.equals(s.getId())).findFirst().orElse(null);
        if (found == null) return false;
        applySchedule(found);
        addLog(userLabel != null ? userLabel : "system", "schedule_test", id);
        return true;
    }

    public static void runScheduleInline(ScheduleEntry entry, String userLabel) {
        if (entry == null) return;
        ScheduleEntry temp = new ScheduleEntry(null, entry.getMode(), entry.getIntervalMinutes(), entry.getHour(),
                entry.getMinute(), entry.getScope(), entry.getStationId(), entry.getGroupId(), entry.getAction(),
                entry.getIntensity(), 0L);
        applySchedule(temp);
        addLog(userLabel != null ? userLabel : "system", "schedule_test_inline", temp.getScope() + ":" + temp.getAction());
    }

    private static void loadCredentials() {
        if (credentialsPath == null) return;
        if (!Files.exists(credentialsPath)) {
            try {
                Files.createDirectories(credentialsPath.getParent());
                String defaultCreds = "{\n  \"users\": [\n    { \"username\": \"admin\", \"password\": \"metro2024\" }\n  ]\n}";
                Files.writeString(credentialsPath, defaultCreds);
            } catch (IOException e) {
                System.err.println("[MetroMadrid] No se pudo crear panel_credentials.json: " + e.getMessage());
            }
        }
        try (BufferedReader reader = Files.newBufferedReader(credentialsPath)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject()) return;
            var arr = root.getAsJsonObject().getAsJsonArray("users");
            if (arr == null) return;
            panelCredentials.clear();
            arr.forEach(el -> {
                if (el.isJsonObject()) {
                    var obj = el.getAsJsonObject();
                    String user = obj.has("username") ? obj.get("username").getAsString() : null;
                    String pass = obj.has("password") ? obj.get("password").getAsString() : null;
                    if (user != null && pass != null) {
                        panelCredentials.put(user, pass);
                    }
                }
            });
        } catch (Exception e) {
            System.err.println("[MetroMadrid] Error leyendo panel_credentials.json: " + e.getMessage());
        }
    }
}
