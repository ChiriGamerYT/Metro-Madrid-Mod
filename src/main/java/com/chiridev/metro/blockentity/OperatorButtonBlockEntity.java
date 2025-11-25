package com.chiridev.metro.blockentity;

import com.chiridev.metro.group.GroupManager;
import com.chiridev.metro.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.chiridev.metro.block.OperatorButtonBlock;
import com.chiridev.metro.web.BlockTracker;
import net.minecraft.world.level.block.Block;

public class OperatorButtonBlockEntity extends BlockEntity {

    private String stationId = "";
    private String groupId = "";
    private String action = "toggle";
    private int pressTicks = 0;
    private int lightTicks = 0;

    public OperatorButtonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OPERATOR_BUTTON_BLOCK_ENTITY, pos, state);
    }

    public void setStationAndGroup(String station, String group) {
        this.stationId = station != null ? station.toUpperCase() : "";
        this.groupId = group != null ? group.toUpperCase() : "";
        this.pressTicks = 0;
        this.lightTicks = 0;
        setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.level.getBlockState(this.worldPosition);
            if (state.getBlock() instanceof OperatorButtonBlock) {
                BlockState newState = state;
                if (state.getValue(OperatorButtonBlock.PRESSED)) {
                    newState = newState.setValue(OperatorButtonBlock.PRESSED, false);
                }
                if (state.getValue(OperatorButtonBlock.LIT)) {
                    newState = newState.setValue(OperatorButtonBlock.LIT, false);
                }
                if (newState != state) {
                    this.level.setBlock(this.worldPosition, newState, Block.UPDATE_ALL);
                }
            }
        }
    }

    public String getStationId() {
        return stationId;
    }

    public String getGroupId() {
        return groupId;
    }

    public boolean isConfigured() {
        return !stationId.isBlank() && !groupId.isBlank();
    }

    public void trigger() {
        if (!isConfigured()) return;
        GroupManager.applyGroupAction(stationId, groupId, action, 15);
    }

    public void startPress(int ticks) {
        pressTicks = Math.max(pressTicks, ticks);
    }

    public void startLight(int ticks) {
        lightTicks = Math.max(lightTicks, ticks);
    }

    // Returns true when it just finished
    public boolean tickPress() {
        if (pressTicks > 0) {
            pressTicks--;
            return pressTicks == 0;
        }
        return false;
    }

    public boolean isPressActive() {
        return pressTicks > 0;
    }

    // Returns true when it just finished
    public boolean tickLight() {
        if (lightTicks > 0) {
            lightTicks--;
            return lightTicks == 0;
        }
        return false;
    }

    public boolean isLightActive() {
        return lightTicks > 0;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide) {
            BlockTracker.remove(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("StationId", stationId);
        tag.putString("GroupId", groupId);
        tag.putString("Action", action);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.stationId = tag.getString("StationId");
        this.groupId = tag.getString("GroupId");
        this.action = tag.contains("Action") ? tag.getString("Action") : "toggle";
    }
}
