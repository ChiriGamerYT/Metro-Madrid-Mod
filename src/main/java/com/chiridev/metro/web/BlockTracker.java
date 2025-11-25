package com.chiridev.metro.web;

import com.chiridev.metro.blockentity.LightBlockEntity;
import com.chiridev.metro.blockentity.OperatorButtonBlockEntity;
import com.chiridev.metro.blockentity.RedstoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BlockTracker {

    private static final Map<BlockKey, BlockSnapshot> BLOCKS = new ConcurrentHashMap<>();
    private static final Map<BlockKey, UnconfiguredSnapshot> UNCONFIGURED = new ConcurrentHashMap<>();

    private BlockTracker() {
    }

    public static void updateLight(LightBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide()) {
            return;
        }
        BlockKey key = BlockKey.of(be.getLevel(), be.getBlockPos());
        if (be.getStationId().isEmpty() || be.getGroupId().isEmpty()) {
            BLOCKS.remove(key);
            UNCONFIGURED.put(key, UnconfiguredSnapshot.from("light", be.getLevel(), be.getBlockPos()));
            return;
        }
        UNCONFIGURED.remove(key);
        BlockSnapshot snapshot = BlockSnapshot.fromLight(be);
        BLOCKS.put(key, snapshot);
    }

    public static void updateRedstone(RedstoneBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide()) {
            return;
        }
        BlockKey key = BlockKey.of(be.getLevel(), be.getBlockPos());
        if (be.getStationId().isEmpty() || be.getGroupId().isEmpty()) {
            BLOCKS.remove(key);
            UNCONFIGURED.put(key, UnconfiguredSnapshot.from("redstone", be.getLevel(), be.getBlockPos()));
            return;
        }
        UNCONFIGURED.remove(key);
        BlockSnapshot snapshot = BlockSnapshot.fromRedstone(be);
        BLOCKS.put(key, snapshot);
    }

    public static void updateButton(OperatorButtonBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide()) {
            return;
        }
        BlockKey key = BlockKey.of(be.getLevel(), be.getBlockPos());
        if (be.isConfigured()) {
            UNCONFIGURED.remove(key);
        } else {
            UNCONFIGURED.put(key, UnconfiguredSnapshot.from("button", be.getLevel(), be.getBlockPos()));
        }
    }

    public static void remove(BlockEntity be) {
        Level level = be.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockKey key = BlockKey.of(level, be.getBlockPos());
        BLOCKS.remove(key);
        UNCONFIGURED.remove(key);
    }

    public static Collection<BlockSnapshot> getBlocks() {
        return new ArrayList<>(BLOCKS.values());
    }

    public static Collection<UnconfiguredSnapshot> getUnconfiguredBlocks() {
        return new ArrayList<>(UNCONFIGURED.values());
    }

    public static void clear() {
        BLOCKS.clear();
    }

    private record BlockKey(String dimension, int x, int y, int z) {
        static BlockKey of(Level level, BlockPos pos) {
            return new BlockKey(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
        }
    }

    public record BlockSnapshot(
            String blockType,
            String stationId,
            String groupId,
            String dimension,
            int x,
            int y,
            int z,
            boolean on,
            int intensity,
            boolean enabled
    ) {
        private static BlockSnapshot fromLight(LightBlockEntity be) {
            Level level = be.getLevel();
            BlockPos pos = be.getBlockPos();
            return new BlockSnapshot(
                    "light",
                    be.getStationId(),
                    be.getGroupId(),
                    level.dimension().location().toString(),
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    be.isOn(),
                    be.getIntensity(),
                    be.isEnabled()
            );
        }

        private static BlockSnapshot fromRedstone(RedstoneBlockEntity be) {
            Level level = be.getLevel();
            BlockPos pos = be.getBlockPos();
            return new BlockSnapshot(
                    "redstone",
                    be.getStationId(),
                    be.getGroupId(),
                    level.dimension().location().toString(),
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    be.isForcedState(),
                    15,
                    be.isEnabled()
            );
        }
    }

    public record UnconfiguredSnapshot(
            String blockType,
            String dimension,
            int x,
            int y,
            int z
    ) {
        private static UnconfiguredSnapshot from(String type, Level level, BlockPos pos) {
            return new UnconfiguredSnapshot(
                    type,
                    level.dimension().location().toString(),
                    pos.getX(),
                    pos.getY(),
                    pos.getZ()
            );
        }
    }
}
