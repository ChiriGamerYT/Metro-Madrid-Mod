package com.chiridev.metro.networking;

import com.chiridev.metro.MetroMadridMod;
import com.chiridev.metro.group.GroupData;
import com.chiridev.metro.group.GroupManager;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class Packets {

    public static final ResourceLocation REQUEST_OPEN_PANEL =
            new ResourceLocation(MetroMadridMod.MOD_ID, "request_open_panel");
    public static final ResourceLocation OPEN_PANEL =
            new ResourceLocation(MetroMadridMod.MOD_ID, "open_panel");

    public static final ResourceLocation REQUEST_OPEN_GROUPS =
            new ResourceLocation(MetroMadridMod.MOD_ID, "request_open_groups");
    public static final ResourceLocation OPEN_GROUPS =
            new ResourceLocation(MetroMadridMod.MOD_ID, "open_groups");

    public static final ResourceLocation REQUEST_OPEN_GROUP_CONTROL =
            new ResourceLocation(MetroMadridMod.MOD_ID, "request_open_group_control");
    public static final ResourceLocation OPEN_GROUP_CONTROL =
            new ResourceLocation(MetroMadridMod.MOD_ID, "open_group_control");

    public static final ResourceLocation OPEN_ASSIGN_BLOCK =
            new ResourceLocation(MetroMadridMod.MOD_ID, "open_assign_block");
    public static final ResourceLocation ASSIGN_BLOCK =
            new ResourceLocation(MetroMadridMod.MOD_ID, "assign_block");
    public static final ResourceLocation OPEN_MERGE_ROOTS =
            new ResourceLocation(MetroMadridMod.MOD_ID, "open_merge_roots");
    public static final ResourceLocation MERGE_ROOTS =
            new ResourceLocation(MetroMadridMod.MOD_ID, "merge_roots");

    public static final ResourceLocation UPDATE_GROUP_STATE =
            new ResourceLocation(MetroMadridMod.MOD_ID, "update_group_state");

    private Packets() {}

    public static void registerServer() {
        // Cliente pide abrir panel principal
        ServerPlayNetworking.registerGlobalReceiver(REQUEST_OPEN_PANEL, (server, player, handler, buf, responseSender) ->
                server.execute(() -> openPanelFor(player)));

        // Cliente pide abrir lista de grupos de una estación
        ServerPlayNetworking.registerGlobalReceiver(REQUEST_OPEN_GROUPS, (server, player, handler, buf, responseSender) -> {
            String station = buf.readUtf();
            server.execute(() -> openGroupsFor(player, station));
        });

        // Cliente pide abrir control de un grupo
        ServerPlayNetworking.registerGlobalReceiver(REQUEST_OPEN_GROUP_CONTROL, (server, player, handler, buf, responseSender) -> {
            String station = buf.readUtf();
            String group = buf.readUtf();
            server.execute(() -> openGroupControlFor(player, station, group));
        });

        // Cliente envía cambio de estado de grupo (ON/OFF + intensidad)
        ServerPlayNetworking.registerGlobalReceiver(UPDATE_GROUP_STATE, (server, player, handler, buf, responseSender) -> {
            String station = buf.readUtf();
            String group = buf.readUtf();
            boolean on = buf.readBoolean();
            int intensity = buf.readVarInt();
            server.execute(() -> GroupManager.updateGroup(station, group, on, intensity));
        });

        // Cliente asigna estación/grupo a un bloque concreto
        ServerPlayNetworking.registerGlobalReceiver(ASSIGN_BLOCK, (server, player, handler, buf, responseSender) -> {
            long posLong = buf.readLong();
            String station = buf.readUtf();
            String group = buf.readUtf();
            server.execute(() -> GroupManager.assignBlockTo(player, posLong, station, group));
        });

        // Cliente decide fusionar raíces
        ServerPlayNetworking.registerGlobalReceiver(MERGE_ROOTS, (server, player, handler, buf, responseSender) -> {
            long keepPos = buf.readLong();
            long mergePos = buf.readLong();
            server.execute(() -> GroupManager.mergeRoots(player, keepPos, mergePos));
        });
    }

    public static void openPanelFor(ServerPlayer player) {
        List<String> stationIds = new ArrayList<>(GroupManager.getStations().keySet());

        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeVarInt(stationIds.size());
        for (String id : stationIds) {
            out.writeUtf(id);
        }

        ServerPlayNetworking.send(player, OPEN_PANEL, out);
    }

    public static void openGroupsFor(ServerPlayer player, String stationId) {
        Map<String, GroupData> groups = GroupManager.getGroups(stationId);
        if (groups == null) {
            groups = Map.of();
        }

        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeUtf(stationId);
        out.writeVarInt(groups.size());

        for (Map.Entry<String, GroupData> entry : groups.entrySet()) {
            String groupId = entry.getKey();
            GroupData data = entry.getValue();

            out.writeUtf(groupId);
            out.writeUtf(data.getType());
            out.writeBoolean(data.isOn());
            out.writeVarInt(data.getIntensity());
            out.writeBoolean(data.isEnabled());
        }

        ServerPlayNetworking.send(player, OPEN_GROUPS, out);
    }

    public static void openGroupControlFor(ServerPlayer player, String stationId, String groupId) {
        GroupData data = GroupManager.getGroup(stationId, groupId);
        if (data == null) {
            return;
        }

        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeUtf(stationId);
        out.writeUtf(groupId);
        out.writeUtf(data.getType());
        out.writeBoolean(data.isOn());
        out.writeVarInt(data.getIntensity());
        out.writeBoolean(data.isEnabled());

        ServerPlayNetworking.send(player, OPEN_GROUP_CONTROL, out);
    }

    public static void openAssignBlockFor(ServerPlayer player, long posLong, String blockType) {
        Map<String, Map<String, GroupData>> stations = GroupManager.getStations();
        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeLong(posLong);
        out.writeUtf(blockType);
        out.writeVarInt(stations.size());
        for (Map.Entry<String, Map<String, GroupData>> entry : stations.entrySet()) {
            String stationId = entry.getKey();
            Map<String, GroupData> groups = entry.getValue();
            out.writeUtf(stationId);
            out.writeVarInt(groups.size());
            for (Map.Entry<String, GroupData> groupEntry : groups.entrySet()) {
                out.writeUtf(groupEntry.getKey());
                out.writeUtf(groupEntry.getValue().getType());
            }
        }

        ServerPlayNetworking.send(player, OPEN_ASSIGN_BLOCK, out);
    }

    public static void openMergeRoots(ServerPlayer player, BlockPos rootA, String stationA, String groupA,
                                      BlockPos rootB, String stationB, String groupB) {
        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeLong(rootA.asLong());
        out.writeUtf(stationA);
        out.writeUtf(groupA);
        out.writeLong(rootB.asLong());
        out.writeUtf(stationB);
        out.writeUtf(groupB);
        ServerPlayNetworking.send(player, OPEN_MERGE_ROOTS, out);
    }

    // =====================
}
