package com.chiridev.metro.blockentity;

import com.chiridev.metro.block.RedstoneBlockControlled;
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

public class RedstoneBlockEntity extends BlockEntity {

    private String stationId = "";
    private String groupId = "";
    private boolean forcedState = false;
    private boolean enabled = true;

    public RedstoneBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REDSTONE_BLOCK_ENTITY, pos, state);
    }

    // ======== GETTERS / SETTERS ========

    public String getStationId() {
        return stationId != null ? stationId : "";
    }

    public String getGroupId() {
        return groupId != null ? groupId : "";
    }

    public boolean isForcedState() {
        return forcedState;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setStationAndGroup(String stationId, String groupId) {
        this.stationId = stationId != null ? stationId : "";
        this.groupId = groupId != null ? groupId : "";

        updateVisualStateFromData();
        setChangedAndSync();
        trackState();
    }

    /**
     * Llamado cuando el GroupManager actualiza el grupo (ON/OFF + enabled).
     */
    public void applyStateFromGroup(boolean on, boolean enabled) {
        this.forcedState = on;
        this.enabled = enabled;

        updateVisualStateFromData();
        setChangedAndSync();
        notifySignalChange();
        trackState();
    }

    private void updateVisualStateFromData() {
        if (this.level == null || this.level.isClientSide) return;

        boolean configured = !getStationId().isEmpty() && !getGroupId().isEmpty();
        RedstoneBlockControlled.VisualState visualState;

        if (!configured) {
            visualState = RedstoneBlockControlled.VisualState.UNCONFIGURED;
        } else if (this.forcedState) {
            visualState = RedstoneBlockControlled.VisualState.ON;
        } else {
            visualState = RedstoneBlockControlled.VisualState.OFF;
        }

        BlockState state = this.level.getBlockState(this.worldPosition);
        if (state.getBlock() instanceof RedstoneBlockControlled) {
            state = state.setValue(RedstoneBlockControlled.VISUAL_STATE, visualState);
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

    private void notifySignalChange() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        this.level.updateNeighborsAt(this.worldPosition, state.getBlock());
        this.level.updateNeighborsAt(this.worldPosition.below(), state.getBlock());
    }

    // ======== NBT ========

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("StationId", this.stationId);
        tag.putString("GroupId", this.groupId);
        tag.putBoolean("ForcedState", this.forcedState);
        tag.putBoolean("Enabled", this.enabled);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.stationId = tag.getString("StationId");
        this.groupId = tag.getString("GroupId");
        this.forcedState = tag.getBoolean("ForcedState");
        this.enabled = tag.getBoolean("Enabled");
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

    public void serverTick() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        if (stationId.isEmpty() || groupId.isEmpty()) {
            if (forcedState) {
                applyStateFromGroup(false, false);
            }
            if (level != null && !level.isClientSide) {
                BlockTracker.remove(this);
            }
            return;
        }

        GroupData data = GroupManager.getGroup(stationId, groupId);
        if (data == null) {
            return;
        }

        boolean desiredOn = data.isEnabled() && data.isOn();
        boolean desiredEnabled = data.isEnabled();
        if (desiredOn != this.forcedState || desiredEnabled != this.enabled) {
            applyStateFromGroup(desiredOn, desiredEnabled);
        }
    }

    private void trackState() {
        if (this.level != null && !this.level.isClientSide) {
            BlockTracker.updateRedstone(this);
        }
    }
}
