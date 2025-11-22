package com.chiridev.metro.networking;

import com.chiridev.metro.client.gui.GroupControlScreen;
import com.chiridev.metro.client.gui.GroupSelectionScreen;
import com.chiridev.metro.client.gui.StationSelectionScreen;
import com.chiridev.metro.client.gui.AssignBlockScreen;
import com.chiridev.metro.client.gui.MergeRootsScreen;
import com.chiridev.metro.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class ClientPackets {

    private ClientPackets() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Packets.OPEN_PANEL, (client, handler, buf, responseSender) -> {
            int size = buf.readVarInt();
            List<String> stations = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                stations.add(buf.readUtf());
            }
            Minecraft minecraft = client;
            minecraft.execute(() -> StationSelectionScreen.open(stations));
        });

        ClientPlayNetworking.registerGlobalReceiver(Packets.OPEN_GROUPS, (client, handler, buf, responseSender) -> {
            String stationId = buf.readUtf();
            int count = buf.readVarInt();

            List<String> groupIds = new ArrayList<>(count);
            List<String> types = new ArrayList<>(count);
            List<Boolean> ons = new ArrayList<>(count);
            List<Integer> intensities = new ArrayList<>(count);
            List<Boolean> enabledList = new ArrayList<>(count);

            for (int i = 0; i < count; i++) {
                groupIds.add(buf.readUtf());
                types.add(buf.readUtf());
                ons.add(buf.readBoolean());
                intensities.add(buf.readVarInt());
                enabledList.add(buf.readBoolean());
            }

            client.execute(() -> GroupSelectionScreen.open(stationId, groupIds, types, ons, intensities, enabledList));
        });

        ClientPlayNetworking.registerGlobalReceiver(Packets.OPEN_GROUP_CONTROL, (client, handler, buf, responseSender) -> {
            String stationId = buf.readUtf();
            String groupId = buf.readUtf();
            String type = buf.readUtf();
            boolean on = buf.readBoolean();
            int intensity = buf.readVarInt();
            boolean enabled = buf.readBoolean();

            client.execute(() -> GroupControlScreen.open(stationId, groupId, type, on, intensity, enabled));
        });

        ClientPlayNetworking.registerGlobalReceiver(Packets.OPEN_ASSIGN_BLOCK, (client, handler, buf, responseSender) -> {
            long posLong = buf.readLong();
            String blockType = buf.readUtf();
            int stationCount = buf.readVarInt();
            List<AssignBlockScreen.Entry> entries = new ArrayList<>();
            for (int i = 0; i < stationCount; i++) {
                String stationId = buf.readUtf();
                int groups = buf.readVarInt();
                for (int g = 0; g < groups; g++) {
                    String groupId = buf.readUtf();
                    String type = buf.readUtf();
                    entries.add(new AssignBlockScreen.Entry(stationId, groupId, type));
                }
            }
            client.execute(() -> AssignBlockScreen.open(BlockPos.of(posLong), blockType, entries));
        });

        ClientPlayNetworking.registerGlobalReceiver(Packets.OPEN_MERGE_ROOTS, (client, handler, buf, responseSender) -> {
            long rootALong = buf.readLong();
            String stationA = buf.readUtf();
            String groupA = buf.readUtf();
            long rootBLong = buf.readLong();
            String stationB = buf.readUtf();
            String groupB = buf.readUtf();
            client.execute(() -> MergeRootsScreen.open(BlockPos.of(rootALong), stationA, groupA, BlockPos.of(rootBLong), stationB, groupB));
        });

    }

    public static void requestOpenPanel() {
        ClientPlayNetworking.send(Packets.REQUEST_OPEN_PANEL, PacketByteBufs.empty());
    }

    public static void requestOpenGroups(String stationId) {
        var buf = PacketByteBufs.create();
        buf.writeUtf(stationId);
        ClientPlayNetworking.send(Packets.REQUEST_OPEN_GROUPS, buf);
    }

    public static void requestOpenGroupControl(String stationId, String groupId) {
        var buf = PacketByteBufs.create();
        buf.writeUtf(stationId);
        buf.writeUtf(groupId);
        ClientPlayNetworking.send(Packets.REQUEST_OPEN_GROUP_CONTROL, buf);
    }

    public static void sendUpdateGroupState(String stationId, String groupId, boolean on, int intensity) {
        var buf = PacketByteBufs.create();
        buf.writeUtf(stationId);
        buf.writeUtf(groupId);
        buf.writeBoolean(on);
        buf.writeVarInt(intensity);
        ClientPlayNetworking.send(Packets.UPDATE_GROUP_STATE, buf);
    }

    public static void sendAssignBlock(BlockPos pos, String stationId, String groupId) {
        var buf = PacketByteBufs.create();
        buf.writeLong(pos.asLong());
        buf.writeUtf(stationId);
        buf.writeUtf(groupId);
        ClientPlayNetworking.send(Packets.ASSIGN_BLOCK, buf);
    }

    public static void sendMergeRoots(BlockPos keepRoot, BlockPos mergeRoot) {
        var buf = PacketByteBufs.create();
        buf.writeLong(keepRoot.asLong());
        buf.writeLong(mergeRoot.asLong());
        ClientPlayNetworking.send(Packets.MERGE_ROOTS, buf);
    }
}
