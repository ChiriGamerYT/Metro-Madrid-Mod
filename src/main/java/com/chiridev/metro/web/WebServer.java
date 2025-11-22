package com.chiridev.metro.web;

import com.chiridev.metro.group.GroupData;
import com.chiridev.metro.group.GroupManager;
import com.chiridev.metro.group.StationMetadata;
import com.chiridev.metro.group.ScheduleEntry;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

public final class WebServer {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Set<String> ACTIVE_TOKENS = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> TOKEN_USER = new ConcurrentHashMap<>();
    private static final Map<String, String> TOKEN_SESSION = new ConcurrentHashMap<>();
    private static final String DASHBOARD_HTML = loadDashboardHtml();
    private static Map<String, Object> layoutCache = null;
    private static long layoutCacheTime = 0L;

    private static HttpServer SERVER;

    private WebServer() {
    }

    public static void start() {
        if (SERVER != null) {
            return;
        }
        try {
            SERVER = HttpServer.create(new InetSocketAddress("0.0.0.0", 3000), 0);
            SERVER.createContext("/", new StaticHandler(DASHBOARD_HTML, "text/html; charset=utf-8"));
            SERVER.createContext("/api/login", WebServer::handleLogin);
            SERVER.createContext("/api/logout", WebServer::handleLogout);
            SERVER.createContext("/api/groups", WebServer::handleGroups);
            SERVER.createContext("/api/blocks", WebServer::handleBlocks);
            SERVER.createContext("/api/stationMetadata", WebServer::handleStationMetadata);
            SERVER.createContext("/api/updateGroup", WebServer::handleUpdateGroup);
            SERVER.createContext("/api/summary", WebServer::handleSummary);
            SERVER.createContext("/api/stationAction", WebServer::handleStationAction);
            SERVER.createContext("/api/setStationPosition", WebServer::handleSetStationPosition);
            SERVER.createContext("/api/setStationLine", WebServer::handleSetStationLine);
            SERVER.createContext("/api/addStationLink", WebServer::handleAddStationLink);
            SERVER.createContext("/api/removeStationLink", WebServer::handleRemoveStationLink);
            SERVER.createContext("/api/alerts", WebServer::handleAlerts);
            SERVER.createContext("/api/resolveAlert", WebServer::handleResolveAlert);
            SERVER.createContext("/api/logs", WebServer::handleLogs);
            SERVER.createContext("/api/schedules", WebServer::handleSchedules);
            SERVER.createContext("/api/testSchedule", WebServer::handleTestSchedule);
            SERVER.createContext("/api/layout", WebServer::handleLayout);
            SERVER.createContext("/api/setMaintenance", WebServer::handleSetMaintenance);
            SERVER.createContext("/api/diagnostics", WebServer::handleDiagnostics);
            SERVER.createContext("/api/status", WebServer::handleStatus);
            SERVER.setExecutor(Executors.newCachedThreadPool());
            SERVER.start();
            System.out.println("[MetroMadrid] Panel web disponible en http://localhost:3000");
        } catch (IOException e) {
            System.err.println("[MetroMadrid] No se pudo iniciar el servidor web: " + e.getMessage());
        }
    }

    private static String loadDashboardHtml() {
        try (InputStream is = WebServer.class.getResourceAsStream("/web/panel.html")) {
            if (is == null) {
                return "<html><body><h1>Panel no disponible</h1></body></html>";
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "<html><body><h1>Error cargando panel</h1></body></html>";
        }
    }

    private static void handleLogin(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String user = getRawString(payload.get("username"));
        String pass = getRawString(payload.get("password"));
        Map<String, String> creds = GroupManager.panelCredentials;
        String session = GroupManager.getSessionId();
        if (session == null) {
            respondError(exchange, 503, "Servidor sin mundo cargado");
            return;
        }
        if (creds == null || !creds.containsKey(user) || !creds.get(user).equals(pass)) {
            respondError(exchange, 401, "Credenciales incorrectas");
            return;
        }
        String token = UUID.randomUUID().toString();
        ACTIVE_TOKENS.add(token);
        TOKEN_USER.put(token, user);
        TOKEN_SESSION.put(token, session);
        GroupManager.addLog(user, "login", "Acceso al panel");
        respondJson(exchange, Map.of("ok", true, "token", token, "user", user));
    }

    private static void handleLogout(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        String token = getAuthToken(exchange);
        if (token != null) {
            ACTIVE_TOKENS.remove(token);
            TOKEN_USER.remove(token);
            TOKEN_SESSION.remove(token);
        }
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleStatus(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        long now = System.currentTimeMillis();
        boolean worldLoaded = GroupManager.isWorldLoaded();
        respondJson(exchange, Map.of(
                "worldLoaded", worldLoaded,
                "serverTime", now
        ));
    }

    private static void handleGroups(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        byte[] json = GSON.toJson(GroupManager.getStations()).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, json.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(json);
        }
    }

    private static void handleBlocks(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        byte[] json = GSON.toJson(BlockTracker.getBlocks()).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, json.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(json);
        }
    }

    private static void handleStationMetadata(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!GroupManager.isWorldLoaded()) {
            respondError(exchange, 503, "Servidor sin mundo cargado");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        respondJson(exchange, GroupManager.getStationMetadataSnapshot());
    }

    private static void handleSummary(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!GroupManager.isWorldLoaded()) {
            respondError(exchange, 503, "Servidor sin mundo cargado");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Map<String, GroupData>> stations = GroupManager.getStations();
        int stationCount = stations.size();
        int groupsTotal = 0;
        int lightsTotal = 0;
        int lightsOn = 0;
        int redstoneTotal = 0;
        int redstoneOn = 0;

        for (Map<String, GroupData> groups : stations.values()) {
            for (GroupData data : groups.values()) {
                groupsTotal++;
                if ("light".equalsIgnoreCase(data.getType())) {
                    lightsTotal++;
                    if (data.isOn()) {
                        lightsOn++;
                    }
                } else {
                    redstoneTotal++;
                    if (data.isOn()) {
                        redstoneOn++;
                    }
                }
            }
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("stations", stationCount);
        summary.put("groups", groupsTotal);
        summary.put("lightsTotal", lightsTotal);
        summary.put("lightsOn", lightsOn);
        summary.put("redstoneTotal", redstoneTotal);
        summary.put("redstoneOn", redstoneOn);
        long now = System.currentTimeMillis();
        summary.put("recentUpdate", now);
        summary.put("serverTime", now);

        respondJson(exchange, summary);
    }

    private static void handleStationAction(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        String action = getRawString(payload.get("action"));
        Double intensityRaw = getDouble(payload.get("intensity"));
        if (station == null || action == null) {
            sendBadRequest(exchange, "Faltan campos");
            return;
        }
        int intensity = intensityRaw != null ? clamp(intensityRaw.intValue(), 0, 15) : 15;
        if (!GroupManager.applyStationAction(station, action, intensity)) {
            sendBadRequest(exchange, "No se pudo aplicar la acción");
            return;
        }
        GroupManager.addLog(user != null ? user : "system", "stationAction", station + " -> " + action.toLowerCase());
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleUpdateGroup(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        String group = getString(payload.get("groupId"));
        Boolean on = getBoolean(payload.get("on"));
        Double intensity = getDouble(payload.get("intensity"));
        if (station == null || group == null || on == null) {
            sendBadRequest(exchange, "Faltan campos obligatorios");
            return;
        }
        GroupData data = GroupManager.getGroup(station, group);
        if (data == null) {
            sendBadRequest(exchange, "Grupo no encontrado");
            return;
        }
        if (GroupManager.isStationInMaintenance(station)) {
            respondError(exchange, 409, "Estación en mantenimiento");
            return;
        }
        int nextIntensity = intensity != null ? clamp(intensity.intValue(), 0, 15) : data.getIntensity();
        GroupManager.updateGroup(station, group, on, nextIntensity);
        GroupManager.addLog(user != null ? user : "system", "groupAction",
                station + "/" + group + " -> " + (on ? "on" : "off") + " @" + nextIntensity);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleSetStationLine(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        if (station == null) {
            sendBadRequest(exchange, "Estación requerida");
            return;
        }
        List<StationMetadata.StationLine> lines = parseLines(payload);
        GroupManager.setStationLines(station, lines);
        GroupManager.addLog(user != null ? user : "system", "setStationLine", station);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleAddStationLink(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        String target = getString(payload.get("targetId"));
        String lineName = getRawString(payload.get("lineName"));
        String color = getRawString(payload.get("color"));
        if (station == null || target == null) {
            sendBadRequest(exchange, "Estación destino requerida");
            return;
        }
        GroupManager.addManualLink(station, target, lineName, color);
        GroupManager.addLog(user != null ? user : "system", "addLink", station + " -> " + target);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleRemoveStationLink(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        String target = getString(payload.get("targetId"));
        if (station == null || target == null) {
            sendBadRequest(exchange, "Estación destino requerida");
            return;
        }
        GroupManager.removeManualLink(station, target);
        GroupManager.addLog(user != null ? user : "system", "removeLink", station + " -> " + target);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleAlerts(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        respondJson(exchange, GroupManager.getAlerts());
    }

    private static void handleResolveAlert(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String id = getRawString(payload.get("id"));
        if (id == null) {
            sendBadRequest(exchange, "ID requerido");
            return;
        }
        GroupManager.removeAlert(id);
        GroupManager.addLog(user != null ? user : "system", "resolveAlert", id);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleLogs(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        respondJson(exchange, GroupManager.getLogs());
    }

    private static void handleSchedules(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        String method = exchange.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            respondJson(exchange, GroupManager.getSchedules());
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, Object> payload = readJsonBody(exchange);
            if (payload == null) {
                sendBadRequest(exchange, "JSON inválido");
                return;
            }
            ScheduleEntry entry = parseSchedule(payload);
            if (entry == null) {
                sendBadRequest(exchange, "Datos inválidos");
                return;
            }
            String id = GroupManager.addSchedule(entry);
            GroupManager.addLog(user != null ? user : "system", "schedule_create", entry.getAction() + " " + entry.getScope());
            respondJson(exchange, Map.of("ok", true, "id", id));
            return;
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            Map<String, Object> payload = readJsonBody(exchange);
            if (payload == null) {
                sendBadRequest(exchange, "JSON inválido");
                return;
            }
            String id = getRawString(payload.get("id"));
            if (id == null) {
                sendBadRequest(exchange, "ID requerido");
                return;
            }
            GroupManager.removeSchedule(id);
            GroupManager.addLog(user != null ? user : "system", "schedule_delete", id);
            respondJson(exchange, Map.of("ok", true));
            return;
        }
        sendMethodNotAllowed(exchange);
    }

    private static void handleTestSchedule(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String id = getRawString(payload.get("id"));
        if (id != null) {
            boolean ok = GroupManager.runScheduleById(id, user);
            respondJson(exchange, Map.of("ok", ok));
            return;
        }
        ScheduleEntry entry = parseSchedule(payload);
        if (entry == null) {
            sendBadRequest(exchange, "Datos inválidos");
            return;
        }
        GroupManager.runScheduleInline(entry, user);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleLayout(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> layout = getLayoutConfig();
        respondJson(exchange, layout);
    }

    private static void handleSetMaintenance(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        String user = getAuthUser(exchange);
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        Boolean active = getBoolean(payload.get("active"));
        String note = getRawString(payload.get("note"));
        if (station == null || active == null) {
            sendBadRequest(exchange, "Datos incompletos");
            return;
        }
        if (note != null && note.length() > 160) {
            note = note.substring(0, 160);
        }
        GroupManager.setStationMaintenance(station, active, note);
        GroupManager.addLog(user != null ? user : "system", active ? "maintenance_on" : "maintenance_off", station);
        respondJson(exchange, Map.of("ok", true));
    }

    private static void handleDiagnostics(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!GroupManager.isWorldLoaded()) {
            respondError(exchange, 503, "Servidor sin mundo cargado");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        respondJson(exchange, GroupManager.getDiagnosticsSnapshot());
    }

    private static ScheduleEntry parseSchedule(Map<String, Object> payload) {
        String mode = getRawString(payload.get("mode"));
        String scope = getRawString(payload.get("scope"));
        String action = getRawString(payload.get("action"));
        if (mode == null || scope == null || action == null) return null;
        int interval = payload.get("interval") instanceof Number n ? n.intValue() : 0;
        int hour = payload.get("hour") instanceof Number n1 ? n1.intValue() : 0;
        int minute = payload.get("minute") instanceof Number n2 ? n2.intValue() : 0;
        String station = getString(payload.get("stationId"));
        String group = getString(payload.get("groupId"));
        int intensity = payload.get("intensity") instanceof Number n3 ? n3.intValue() : 15;
        if (!mode.equalsIgnoreCase("interval") && !mode.equalsIgnoreCase("daily")) return null;
        if (!scope.equalsIgnoreCase("all") && !scope.equalsIgnoreCase("station") && !scope.equalsIgnoreCase("group")) return null;
        return new ScheduleEntry(null, mode, interval, hour, minute, scope, station, group, action, intensity, 0L);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getLayoutConfig() {
        long now = System.currentTimeMillis();
        if (layoutCache != null && now - layoutCacheTime < 5_000) {
            return layoutCache;
        }
        try {
            java.nio.file.Path dataDir = GroupManager.getDataDir();
            if (dataDir != null) {
                java.nio.file.Path path = dataDir.resolve("panel_layout.json");
                if (java.nio.file.Files.exists(path)) {
                    try (java.io.Reader r = java.nio.file.Files.newBufferedReader(path)) {
                        Map<String, Object> map = GSON.fromJson(r, Map.class);
                        if (map != null) {
                            layoutCache = map;
                            layoutCacheTime = now;
                            return map;
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[MetroMadrid] No se pudo leer panel_layout.json: " + e.getMessage());
        }
        layoutCache = Map.of();
        layoutCacheTime = now;
        return layoutCache;
    }

    private static void handleSetStationPosition(HttpExchange exchange) throws IOException {
        if (!ensureAuthorized(exchange)) return;
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendMethodNotAllowed(exchange);
            return;
        }
        Map<String, Object> payload = readJsonBody(exchange);
        if (payload == null) {
            sendBadRequest(exchange, "JSON inválido");
            return;
        }
        String station = getString(payload.get("stationId"));
        Double x = getDouble(payload.get("x"));
        Double z = getDouble(payload.get("z"));
        if (station == null) {
            sendBadRequest(exchange, "Estación requerida");
            return;
        }
        if (x == null || z == null) {
            GroupManager.setStationPosition(station, null, null);
        } else {
            GroupManager.setStationPosition(station, x, z);
        }
        respondJson(exchange, Map.of("ok", true));
    }

    private static Map<String, Object> readJsonBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return GSON.fromJson(body, Map.class);
        }
    }

    private static String getString(Object value) {
        return value instanceof String str ? str.toUpperCase() : null;
    }

    private static String getRawString(Object value) {
        return value instanceof String str ? str.trim() : null;
    }

    private static Boolean getBoolean(Object value) {
        return value instanceof Boolean b ? b : null;
    }

    private static Double getDouble(Object value) {
        return value instanceof Number n ? n.doubleValue() : null;
    }

    private static List<StationMetadata.StationLine> parseLines(Map<String, Object> payload) {
        List<StationMetadata.StationLine> lines = new ArrayList<>();
        Object provided = payload.get("lines");
        if (provided instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> map) {
                    String name = getRawString(map.get("name"));
                    String color = getRawString(map.get("color"));
                    if (name != null && !name.isBlank()) {
                        lines.add(new StationMetadata.StationLine(name, color));
                    }
                }
            }
        } else {
            String lineName = getRawString(payload.get("lineName"));
            String color = getRawString(payload.get("color"));
            if (lineName != null && !lineName.isBlank()) {
                lines.add(new StationMetadata.StationLine(lineName, color));
            }
        }
        return lines;
    }

    private static void respondJson(HttpExchange exchange, Object body) throws IOException {
        byte[] json = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, json.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(json);
        }
    }

    private static void sendBadRequest(HttpExchange exchange, String msg) throws IOException {
        respondError(exchange, 400, msg);
    }

    private static void sendMethodNotAllowed(HttpExchange exchange) throws IOException {
        respondError(exchange, 405, "Método no permitido");
    }

    private static void respondError(HttpExchange exchange, int status, String msg) throws IOException {
        Map<String, String> response = new HashMap<>();
        response.put("error", msg);
        byte[] json = GSON.toJson(response).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, json.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(json);
        }
    }

    private static boolean ensureAuthorized(HttpExchange exchange) throws IOException {
        String currentSession = GroupManager.getSessionId();
        String token = getAuthToken(exchange);
        if (token != null && ACTIVE_TOKENS.contains(token) && currentSession != null) {
            String tokenSession = TOKEN_SESSION.get(token);
            if (currentSession.equals(tokenSession)) {
                return true;
            }
            ACTIVE_TOKENS.remove(token);
            TOKEN_USER.remove(token);
            TOKEN_SESSION.remove(token);
        }
        respondError(exchange, 401, "No autorizado");
        return false;
    }

    private static String getAuthToken(HttpExchange exchange) {
        return exchange.getRequestHeaders().getFirst("X-Auth-Token");
    }

    private static String getAuthUser(HttpExchange exchange) {
        String token = getAuthToken(exchange);
        if (token == null) return null;
        return TOKEN_USER.get(token);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record StaticHandler(String body, String contentType) implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendMethodNotAllowed(exchange);
                return;
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }
}
