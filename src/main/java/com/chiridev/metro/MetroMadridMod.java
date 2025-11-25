package com.chiridev.metro;

import com.chiridev.metro.block.BaseLightBlock;
import com.chiridev.metro.block.RedstoneBlockControlled;
import com.chiridev.metro.blockentity.LightBlockEntity;
import com.chiridev.metro.blockentity.RedstoneBlockEntity;
import com.chiridev.metro.group.GroupManager;
import com.chiridev.metro.networking.Packets;
import com.chiridev.metro.player.CreativeArmorManager;
import com.chiridev.metro.registry.ModBlockEntities;
import com.chiridev.metro.registry.ModBlocks;
import com.chiridev.metro.registry.ModItems;
import com.chiridev.metro.registry.ModSounds;
import com.chiridev.metro.util.PermissionUtil;
import com.chiridev.metro.web.BlockTracker;
import com.chiridev.metro.web.WebServer;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class MetroMadridMod implements ModInitializer {

    public static final String MOD_ID = "metromadrid";
    private static final Set<String> VALID_ACTIONS = Set.of("on", "off", "toggle");

    @Override
    public void onInitialize() {
        System.out.println("[MetroMadrid] Mod inicializado.");

        ModBlocks.registerModBlocks();
        ModBlockEntities.registerBlockEntities();
        ModItems.registerModItems();
        ModSounds.register();
        Packets.registerServer();
        CreativeArmorManager.init();
        WebServer.start();
        ServerLifecycleEvents.SERVER_STARTING.register(GroupManager::init);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            GroupManager.unload();
            BlockTracker.clear();
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher));
    }

    private void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("metro")
                        .then(panelCommand())
                        .then(reloadCommand())
                .then(createGroupCommand())
                .then(removeGroupCommand())
                .then(removeStationCommand())
                .then(setGroupCommand())
                        .then(setBlockHereCommand())
                        .then(stationActionCommand())
                        .then(groupActionCommand())
                        .then(maintenanceCommand())
                        .then(diagnosticsCommand())
                        .then(createAlertCommand())
        );
    }

    private LiteralArgumentBuilder<CommandSourceStack> panelCommand() {
        return Commands.literal("panel")
                .requires(PermissionUtil.require("metromadrid.command.panel", 2))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    if (player == null) {
                        return 0;
                    }
                    Packets.openPanelFor(player);
                    return 1;
                });
    }

    private LiteralArgumentBuilder<CommandSourceStack> reloadCommand() {
        return Commands.literal("reload")
                .requires(PermissionUtil.require("metromadrid.command.reload", 2))
                .executes(ctx -> {
                    GroupManager.reload();
                    sendChat(ctx.getSource(), "message.metromadrid.command.reload");
                    return 1;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> createGroupCommand() {
        return Commands.literal("createGroup")
                .requires(PermissionUtil.require("metromadrid.command.creategroup", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("group", StringArgumentType.word())
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String station = StringArgumentType.getString(ctx, "station").toUpperCase();
                                            String group = StringArgumentType.getString(ctx, "group").toUpperCase();
                                            String type = StringArgumentType.getString(ctx, "type").toLowerCase();

                                            if (!GroupManager.isValidId(station) || !GroupManager.isValidId(group)) {
                                                sendChat(ctx.getSource(), "message.metromadrid.command.invalid_ids", station, group);
                                                return 0;
                                            }

                                            if (!type.equals("light") && !type.equals("redstone")) {
                                                sendChat(ctx.getSource(), "message.metromadrid.command.invalid_type", type);
                                                return 0;
                                            }

                                            GroupManager.addGroup(station, group, type);
                                            sendChat(ctx.getSource(), "message.metromadrid.command.group_created", station, group, type);
                                            return 1;
                                        }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> setGroupCommand() {
        return Commands.literal("setGroup")
                .requires(PermissionUtil.require("metromadrid.command.setgroup", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("group", StringArgumentType.word())
                                .then(Commands.argument("on", BoolArgumentType.bool())
                                        .executes(ctx -> updateGroup(ctx, 15))
                                        .then(Commands.argument("intensity", IntegerArgumentType.integer(0, 15))
                                                .executes(ctx -> {
                                                    int intensity = IntegerArgumentType.getInteger(ctx, "intensity");
                                                    return updateGroup(ctx, intensity);
                                        })))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> removeGroupCommand() {
        return Commands.literal("removeGroup")
                .requires(PermissionUtil.require("metromadrid.command.removegroup", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("group", StringArgumentType.word())
                                .executes(ctx -> {
                                    String station = StringArgumentType.getString(ctx, "station").toUpperCase();
                                    String group = StringArgumentType.getString(ctx, "group").toUpperCase();
                                    if (!GroupManager.hasGroup(station, group)) {
                                        sendChat(ctx.getSource(), "message.metromadrid.command.group_action_fail", station, group);
                                        return 0;
                                    }
                                    boolean removed = GroupManager.removeGroup(station, group);
                                    if (removed) {
                                        GroupManager.addLog(getActor(ctx.getSource()), "group_deleted", station + "/" + group);
                                        sendChat(ctx.getSource(), "message.metromadrid.command.group_deleted", station, group);
                                        return 1;
                                    }
                                    sendChat(ctx.getSource(), "message.metromadrid.command.group_action_fail", station, group);
                                    return 0;
                                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> removeStationCommand() {
        return Commands.literal("removeStation")
                .requires(PermissionUtil.require("metromadrid.command.removestation", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .executes(ctx -> {
                            String station = StringArgumentType.getString(ctx, "station").toUpperCase();
                            if (!GroupManager.hasStation(station)) {
                                sendChat(ctx.getSource(), "message.metromadrid.command.station_not_found", station);
                                return 0;
                            }
                            boolean removed = GroupManager.removeStation(station);
                            if (removed) {
                                GroupManager.addLog(getActor(ctx.getSource()), "station_deleted", station);
                                sendChat(ctx.getSource(), "message.metromadrid.command.station_deleted", station);
                                return 1;
                            }
                            sendChat(ctx.getSource(), "message.metromadrid.command.station_delete_fail", station);
                            return 0;
                        }));
    }

    private static int updateGroup(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, int intensity) {
        String station = StringArgumentType.getString(ctx, "station").toUpperCase();
        String group = StringArgumentType.getString(ctx, "group").toUpperCase();
        boolean on = BoolArgumentType.getBool(ctx, "on");
        GroupManager.updateGroup(station, group, on, intensity);
        sendChat(ctx.getSource(), "message.metromadrid.command.group_updated", station, group, on, intensity);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> setBlockHereCommand() {
        return Commands.literal("setBlockHere")
                .requires(PermissionUtil.require("metromadrid.command.setblock", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("group", StringArgumentType.word())
                                .executes(ctx -> {
                                    CommandSourceStack source = ctx.getSource();
                                    ServerPlayer player = source.getPlayerOrException();

                                    String station = StringArgumentType.getString(ctx, "station").toUpperCase();
                                    String group = StringArgumentType.getString(ctx, "group").toUpperCase();

                                    if (!GroupManager.hasGroup(station, group)) {
                                        sendChat(source, "message.metromadrid.command.group_not_found", station, group);
                                        return 0;
                                    }

                                    HitResult hit = player.pick(5.0D, 0.0F, false);
                                    if (hit.getType() != HitResult.Type.BLOCK) {
                                        sendChat(source, "message.metromadrid.command.setblock.no_target");
                                        return 0;
                                    }

                                    BlockPos pos = ((BlockHitResult) hit).getBlockPos();
                                    BlockState state = player.level().getBlockState(pos);
                                    Block block = state.getBlock();

                                    if (block instanceof BaseLightBlock && player.level().getBlockEntity(pos) instanceof LightBlockEntity be) {
                                        be.setStationAndGroup(station, group);
                                        sendChat(source, "message.metromadrid.command.setblock.success_light", station, group);
                                        return 1;
                                    }

                                    if (block instanceof RedstoneBlockControlled && player.level().getBlockEntity(pos) instanceof RedstoneBlockEntity be) {
                                        be.setStationAndGroup(station, group);
                                        sendChat(source, "message.metromadrid.command.setblock.success_redstone", station, group);
                                        return 1;
                                    }

                                    sendChat(source, "message.metromadrid.command.setblock.not_compatible");
                                    return 0;
                                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> createAlertCommand() {
        return Commands.literal("createAlert")
                .requires(PermissionUtil.require("metromadrid.command.alert", 2))
                .then(Commands.argument("reason", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            CommandSourceStack source = ctx.getSource();
                            ServerPlayer player = source.getPlayerOrException();
                            String reason = StringArgumentType.getString(ctx, "reason");
                            var pos = player.blockPosition();
                            String dim = player.level().dimension().location().toString();
                            boolean added = GroupManager.addAlert(player.getName().getString(), reason, dim, pos.getX(), pos.getY(), pos.getZ());
                            if (added) {
                                sendChat(source, "message.metromadrid.command.alert_created", reason);
                                return 1;
                            } else {
                                sendChat(source, "message.metromadrid.command.alert_duplicate");
                                return 0;
                            }
                        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> stationActionCommand() {
        return Commands.literal("stationAction")
                .requires(PermissionUtil.require("metromadrid.command.stationaction", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("action", StringArgumentType.word())
                                .executes(ctx -> performStationAction(ctx, 15))
                                .then(Commands.argument("intensity", IntegerArgumentType.integer(0, 15))
                                        .executes(ctx -> performStationAction(ctx, IntegerArgumentType.getInteger(ctx, "intensity"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> groupActionCommand() {
        return Commands.literal("groupAction")
                .requires(PermissionUtil.require("metromadrid.command.groupaction", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("groups", StringArgumentType.word())
                                .then(Commands.argument("action", StringArgumentType.word())
                                        .executes(ctx -> performGroupAction(ctx, 15))
                                        .then(Commands.argument("intensity", IntegerArgumentType.integer(0, 15))
                                                .executes(ctx -> performGroupAction(ctx, IntegerArgumentType.getInteger(ctx, "intensity")))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> maintenanceCommand() {
        return Commands.literal("maintenance")
                .requires(PermissionUtil.require("metromadrid.command.maintenance", 2))
                .then(Commands.argument("station", StringArgumentType.word())
                        .then(Commands.argument("active", BoolArgumentType.bool())
                                .executes(ctx -> toggleMaintenance(ctx, false))
                                .then(Commands.argument("note", StringArgumentType.greedyString())
                                        .executes(ctx -> toggleMaintenance(ctx, true)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> diagnosticsCommand() {
        return Commands.literal("diagnostics")
                .requires(PermissionUtil.require("metromadrid.command.diagnostics", 2))
                .executes(ctx -> showDiagnostics(ctx, null))
                .then(Commands.argument("station", StringArgumentType.word())
                        .executes(ctx -> showDiagnostics(ctx, StringArgumentType.getString(ctx, "station").toUpperCase())));
    }

    private static void sendChat(CommandSourceStack source, String key, Object... args) {
        Component prefix = Component.translatable("message.metromadrid.prefix");
        Component msg = Component.translatable(key, args);
        source.sendSuccess(() -> prefix.copy().append(msg), false);
    }

    private static int performStationAction(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, int intensity) {
        String station = StringArgumentType.getString(ctx, "station").toUpperCase();
        String action = StringArgumentType.getString(ctx, "action").toLowerCase();
        if (!GroupManager.hasStation(station)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.station_not_found", station);
            return 0;
        }
        if (!VALID_ACTIONS.contains(action)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.invalid_action", action);
            return 0;
        }
        if (!GroupManager.applyStationAction(station, action, intensity)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.station_action_fail", station);
            return 0;
        }
        GroupManager.addLog(getActor(ctx.getSource()), "station_action_cmd", station + " -> " + action);
        sendChat(ctx.getSource(), "message.metromadrid.command.station_action_ok", action, station);
        return 1;
    }

    private static int performGroupAction(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, int intensity) {
        String station = StringArgumentType.getString(ctx, "station").toUpperCase();
        String groups = StringArgumentType.getString(ctx, "groups");
        String action = StringArgumentType.getString(ctx, "action").toLowerCase();
        if (!GroupManager.hasStation(station)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.station_not_found", station);
            return 0;
        }
        if (!VALID_ACTIONS.contains(action)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.invalid_action", action);
            return 0;
        }
        if (!GroupManager.applyGroupAction(station, groups, action, intensity)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.group_action_fail", station, groups);
            return 0;
        }
        GroupManager.addLog(getActor(ctx.getSource()), "group_action_cmd", station + " -> " + groups + " : " + action);
        sendChat(ctx.getSource(), "message.metromadrid.command.group_action_ok", action, station, groups);
        return 1;
    }

    private static int toggleMaintenance(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, boolean hasNote) {
        String station = StringArgumentType.getString(ctx, "station").toUpperCase();
        if (!GroupManager.hasStation(station)) {
            sendChat(ctx.getSource(), "message.metromadrid.command.station_not_found", station);
            return 0;
        }
        boolean active = BoolArgumentType.getBool(ctx, "active");
        String note = hasNote ? StringArgumentType.getString(ctx, "note") : "";
        GroupManager.setStationMaintenance(station, active, note);
        GroupManager.addLog(getActor(ctx.getSource()), active ? "maintenance_on_cmd" : "maintenance_off_cmd", station);
        sendChat(ctx.getSource(), active ? "message.metromadrid.command.maintenance_on" : "message.metromadrid.command.maintenance_off", station);
        return 1;
    }

    private static int showDiagnostics(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, String stationFilter) {
        Map<String, Object> snapshot = GroupManager.getDiagnosticsSnapshot();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> stations = snapshot.containsKey("stations")
                ? (List<Map<String, Object>>) snapshot.get("stations") : List.of();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> issues = snapshot.containsKey("issues")
                ? (List<Map<String, Object>>) snapshot.get("issues") : List.of();

        if (stationFilter != null) {
            Map<String, Object> target = stations.stream()
                    .filter(stat -> stationFilter.equalsIgnoreCase((String) stat.get("stationId")))
                    .findFirst()
                    .orElse(null);
            if (target == null) {
                sendChat(ctx.getSource(), "message.metromadrid.command.station_not_found", stationFilter);
                return 0;
            }
            sendDiagnosticsEntry(ctx, target);
            issues.stream()
                    .filter(issue -> stationFilter.equalsIgnoreCase((String) issue.get("stationId")))
                    .limit(5)
                    .forEach(issue -> sendChat(ctx.getSource(), "message.metromadrid.command.diagnostics_issue",
                            issue.getOrDefault("severity", "info"), issue.getOrDefault("stationId", "-"), issue.getOrDefault("detail", "")));
        } else {
            stations.stream().limit(5).forEach(stat -> sendDiagnosticsEntry(ctx, stat));
            if (issues.isEmpty()) {
                sendChat(ctx.getSource(), "message.metromadrid.command.diagnostics_none");
            } else {
                issues.stream().limit(5).forEach(issue -> sendChat(ctx.getSource(), "message.metromadrid.command.diagnostics_issue",
                        issue.getOrDefault("severity", "info"), issue.getOrDefault("stationId", "-"), issue.getOrDefault("detail", "")));
            }
        }
        return 1;
    }

    private static void sendDiagnosticsEntry(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, Map<String, Object> stat) {
        String id = String.valueOf(stat.getOrDefault("stationId", "-"));
        int lightsOn = numberFromMap(stat, "lightsOn");
        int lightsTotal = numberFromMap(stat, "lightsTotal");
        int redOn = numberFromMap(stat, "redstoneOn");
        int redTotal = numberFromMap(stat, "redstoneTotal");
        int disabled = numberFromMap(stat, "disabled");
        sendChat(ctx.getSource(), "message.metromadrid.command.diagnostics_header", id, lightsOn, lightsTotal, redOn, redTotal, disabled);
    }

    private static String getActor(CommandSourceStack source) {
        try {
            return source.getTextName();
        } catch (Exception e) {
            return "console";
        }
    }

    private static int numberFromMap(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }
}
