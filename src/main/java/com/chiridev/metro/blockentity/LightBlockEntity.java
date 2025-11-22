package com.chiridev.metro.blockentity;

import com.chiridev.metro.block.BaseLightBlock;
import com.chiridev.metro.group.GroupData;
import com.chiridev.metro.group.GroupManager;
import com.chiridev.metro.registry.ModBlockEntities;
import com.chiridev.metro.web.BlockTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LightBlockEntity extends BlockEntity {

    private String stationId = "";
    private String groupId = "";
    private boolean on = false;
    private int intensity = 15;
    private boolean enabled = true;
    private BlockPos copySource = null;
    private int copyDepth = 0;
    private int pendingDelay = 0;
    private Boolean pendingOn = null;
    private Integer pendingIntensity = null;
    private Boolean pendingEnabled = null;

    public LightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LIGHT_BLOCK_ENTITY, pos, state);
    }

    // ======== GETTERS / SETTERS ========

    public String getStationId() {
        return stationId != null ? stationId : "";
    }

    public String getGroupId() {
        return groupId != null ? groupId : "";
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

    public BlockPos getCopySource() {
        return copySource;
    }

    public void setCopySource(BlockPos source, int depth) {
        this.copySource = source;
        this.copyDepth = Math.max(1, depth);
    }

    public int getCopyDepth() {
        return copyDepth;
    }

    public void setStationAndGroup(String stationId, String groupId) {
        this.stationId = stationId != null ? stationId : "";
        this.groupId = groupId != null ? groupId : "";
        this.copySource = null;
        this.copyDepth = 0;

        updateVisualStateFromData();
        setChangedAndSync();
        trackState();
    }

    public void setStationFromNeighbor(String stationId, String groupId, BlockPos source, int depth) {
        this.stationId = stationId != null ? stationId : "";
        this.groupId = groupId != null ? groupId : "";
        this.copySource = source;
        this.copyDepth = Math.max(1, depth);
        updateVisualStateFromData();
        setChangedAndSync();
        trackState();
    }

    /**
     * Llamado cuando el GroupManager actualiza el grupo (ON/OFF + intensidad + enabled).
     */
    public void applyStateFromGroup(boolean on, int intensity, boolean enabled) {
        this.on = on;
        this.intensity = clampIntensity(intensity);
        this.enabled = enabled;

        updateVisualStateFromData();
        setChangedAndSync();
        trackState();
    }

    /**
     * Decide si el bloque está UNCONFIGURED / OFF / ON según station/group + on.
     */
    private void updateVisualStateFromData() {
        if (this.level == null || this.level.isClientSide) return;

        boolean configured = !getStationId().isEmpty() && !getGroupId().isEmpty();
        BaseLightBlock.VisualState visualState;

        if (!configured) {
            visualState = BaseLightBlock.VisualState.UNCONFIGURED;
        } else if (this.on) {
            visualState = BaseLightBlock.VisualState.ON;
        } else {
            visualState = BaseLightBlock.VisualState.OFF;
        }

        BlockState state = this.level.getBlockState(this.worldPosition);
        if (state.getBlock() instanceof BaseLightBlock) {
            int levelValue = (visualState == BaseLightBlock.VisualState.ON && this.enabled) ? clampIntensity(this.intensity) : 0;
            state = state.setValue(BaseLightBlock.VISUAL_STATE, visualState)
                    .setValue(BaseLightBlock.INTENSITY, levelValue);
            this.level.setBlock(this.worldPosition, state, 3);
        }
    }

    private void setChangedAndSync() {
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, 3);
        }
    }

    // ======== NBT ========

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("StationId", this.stationId);
        tag.putString("GroupId", this.groupId);
        tag.putBoolean("On", this.on);
        tag.putInt("Intensity", this.intensity);
        tag.putBoolean("Enabled", this.enabled);
        if (this.copySource != null) {
            tag.putLong("CopySource", this.copySource.asLong());
        }
        tag.putInt("CopyDepth", this.copyDepth);
        if (this.pendingDelay > 0) {
            tag.putInt("PendingDelay", this.pendingDelay);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.stationId = tag.getString("StationId");
        this.groupId = tag.getString("GroupId");
        this.on = tag.getBoolean("On");
        this.intensity = tag.getInt("Intensity");
        this.enabled = tag.getBoolean("Enabled");
        this.copySource = tag.contains("CopySource") ? BlockPos.of(tag.getLong("CopySource")) : null;
        this.copyDepth = tag.contains("CopyDepth") ? tag.getInt("CopyDepth") : 0;
        this.pendingDelay = tag.contains("PendingDelay") ? tag.getInt("PendingDelay") : 0;
        // Cuando cargue del mundo, en servidor actualizamos estado visual
        if (this.level != null && !this.level.isClientSide) {
            updateVisualStateFromData();
            trackState();
        }
    }

    // ======== SYNC CLIENT <-> SERVER ========

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide) {
            BlockTracker.remove(this);
        }
    }

    private void trackState() {
        if (this.level != null && !this.level.isClientSide) {
            BlockTracker.updateLight(this);
        }
    }

    public void serverTick() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        ensureLinkIntegrity(level);

        if (stationId.isEmpty() || groupId.isEmpty()) {
            tryInheritFromNeighbor(level);
            if (level.getBlockState(worldPosition).getValue(BaseLightBlock.VISUAL_STATE) != BaseLightBlock.VisualState.UNCONFIGURED) {
                updateVisualStateFromData();
            }
            if (!level.isClientSide) {
                BlockTracker.remove(this);
            }
            return;
        }

        GroupData data = GroupManager.getGroup(stationId, groupId);
        if (data == null) {
            return;
        }

        if (pendingDelay > 0) {
            pendingDelay--;
            if (pendingDelay <= 0 && pendingOn != null && pendingIntensity != null && pendingEnabled != null) {
                applyStateFromGroup(pendingOn, pendingIntensity, pendingEnabled);
                pendingOn = null;
                pendingIntensity = null;
                pendingEnabled = null;
            }
            return;
        }

        boolean desiredOn = data.isEnabled() && data.isOn();
        int desiredIntensity = clampIntensity(data.getIntensity());
        boolean desiredEnabled = data.isEnabled();

        if (desiredOn != this.on || desiredIntensity != this.intensity || desiredEnabled != this.enabled) {
            int delay = computeWaveDelay(level);
            if (delay <= 0) {
                applyStateFromGroup(desiredOn, desiredIntensity, desiredEnabled);
            } else {
                this.pendingOn = desiredOn;
                this.pendingIntensity = desiredIntensity;
                this.pendingEnabled = desiredEnabled;
                this.pendingDelay = delay;
            }
        }
    }

    private int clampIntensity(int value) {
        return Math.max(0, Math.min(15, value));
    }

    private void tryInheritFromNeighbor(Level level) {
        BlockPos chosenPos = null;
        String chosenStation = "";
        String chosenGroup = "";
        int bestDepth = Integer.MAX_VALUE;

        for (var dir : net.minecraft.core.Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(dir);
            RootInfo info = resolveRoot(level, neighborPos, 1);
            if (!info.valid) continue;
            if (info.depth < bestDepth) {
                bestDepth = info.depth;
                chosenPos = neighborPos;
                chosenStation = info.station;
                chosenGroup = info.group;
            }
        }

        if (chosenPos != null) {
            setStationFromNeighbor(chosenStation, chosenGroup, chosenPos, bestDepth);
        } else if (this.copySource != null || !this.stationId.isEmpty() || !this.groupId.isEmpty()) {
            resetLinkedState();
        }
    }

    private int computeWaveDelay(Level level) {
        // 2 ticks por salto desde el origen
        return Math.max(0, copyDepth * 2);
    }

    private void ensureLinkIntegrity(Level level) {
        if (this.copySource == null) {
            this.copyDepth = 0;
            return;
        }
        RootInfo info = resolveRoot(level, this.copySource, 1);
        if (!info.valid) {
            resetLinkedState();
            return;
        }
        this.copyDepth = info.depth;
        if (!info.station.equals(this.stationId) || !info.group.equals(this.groupId)) {
            this.stationId = info.station;
            this.groupId = info.group;
            updateVisualStateFromData();
            setChangedAndSync();
            trackState();
        }
    }

    private void resetLinkedState() {
        this.stationId = "";
        this.groupId = "";
        this.copySource = null;
        this.copyDepth = 0;
        this.on = false;
        this.pendingDelay = 0;
        this.pendingOn = null;
        this.pendingIntensity = null;
        this.pendingEnabled = null;
        updateVisualStateFromData();
        setChangedAndSync();
        if (this.level != null && !this.level.isClientSide) {
            // Eliminamos del tracker para que no reciba más actualizaciones de grupo
            com.chiridev.metro.web.BlockTracker.remove(this);
        }
    }

    private RootInfo resolveRoot(Level level, BlockPos start, int depthStart) {
        BlockPos cursor = start;
        int depth = depthStart;
        int steps = 0;
        while (steps < 256 && cursor != null) {
            BlockEntity be = level.getBlockEntity(cursor);
            if (!(be instanceof LightBlockEntity other)) {
                return RootInfo.invalid();
            }
            String st = other.getStationId();
            String gp = other.getGroupId();
            if (st.isEmpty() || gp.isEmpty()) {
                return RootInfo.invalid();
            }
            if (other.copySource == null) {
                return new RootInfo(true, depth, st, gp);
            }
            cursor = other.copySource;
            depth++;
            steps++;
        }
        return RootInfo.invalid();
    }

    private record RootInfo(boolean valid, int depth, String station, String group) {
        static RootInfo invalid() {
            return new RootInfo(false, 0, "", "");
        }
    }

    /**
     * Devuelve la posición del bloque raíz (sin copySource) de esta línea de luz, o null si la cadena es inválida.
     */
    public static BlockPos findRoot(Level level, BlockPos start) {
        BlockPos cursor = start;
        int steps = 0;
        while (steps < 256 && cursor != null) {
            BlockEntity be = level.getBlockEntity(cursor);
            if (!(be instanceof LightBlockEntity lbe)) {
                return null;
            }
            if (lbe.copySource == null) {
                return cursor;
            }
            cursor = lbe.copySource;
            steps++;
        }
        return null;
    }
}
