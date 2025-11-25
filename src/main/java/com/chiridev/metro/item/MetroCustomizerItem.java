package com.chiridev.metro.item;

import com.chiridev.metro.block.BaseLightBlock;
import com.chiridev.metro.block.RedstoneBlockControlled;
import com.chiridev.metro.block.OperatorButtonBlock;
import com.chiridev.metro.blockentity.LightBlockEntity;
import com.chiridev.metro.blockentity.RedstoneBlockEntity;
import com.chiridev.metro.blockentity.OperatorButtonBlockEntity;
import com.chiridev.metro.group.GroupManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class MetroCustomizerItem extends Item {

    private static final String PRESET_STATION = "PresetStation";
    private static final String PRESET_GROUP = "PresetGroup";

    public MetroCustomizerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        InteractionHand hand = context.getHand();
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        boolean sneaking = player.isShiftKeyDown();
        ItemStack stack = context.getItemInHand();
        CompoundTag tag = stack.getOrCreateTag();

        boolean isLight = block instanceof BaseLightBlock;
        boolean isRedstone = block instanceof RedstoneBlockControlled;
        boolean isButton = block instanceof OperatorButtonBlock;

        if (!isLight && !isRedstone && !isButton) {
            sendMessage(player, "message.metromadrid.metro_customizer.not_compatible");
            return InteractionResult.PASS;
        }

        BlockEntity be = level.getBlockEntity(pos);

        if (sneaking) {
            if (isLight && be instanceof LightBlockEntity light) {
                String station = light.getStationId();
                String group = light.getGroupId();
                if (station.isEmpty() || group.isEmpty()) {
                    sendMessage(player, "message.metromadrid.metro_customizer.block_unconfigured");
                    return InteractionResult.SUCCESS;
                }
                savePreset(stack, station, group);
                sendMessage(player, "message.metromadrid.metro_customizer.preset_saved", station, group);
                return InteractionResult.SUCCESS;
            }

            if (isRedstone && be instanceof RedstoneBlockEntity redstone) {
                String station = redstone.getStationId();
                String group = redstone.getGroupId();
                if (station.isEmpty() || group.isEmpty()) {
                    sendMessage(player, "message.metromadrid.metro_customizer.block_unconfigured");
                    return InteractionResult.SUCCESS;
                }
                savePreset(stack, station, group);
                sendMessage(player, "message.metromadrid.metro_customizer.preset_saved", station, group);
                return InteractionResult.SUCCESS;
            }

            if (isButton && be instanceof OperatorButtonBlockEntity button) {
                String station = button.getStationId();
                String group = button.getGroupId();
                if (station.isEmpty() || group.isEmpty()) {
                    sendMessage(player, "message.metromadrid.metro_customizer.block_unconfigured");
                    return InteractionResult.SUCCESS;
                }
                savePreset(stack, station, group);
                sendMessage(player, "message.metromadrid.metro_customizer.preset_saved", station, group);
                return InteractionResult.SUCCESS;
            }

            sendMessage(player, "message.metromadrid.metro_customizer.block_unconfigured");
            return InteractionResult.SUCCESS;
        }

        if (!tag.contains(PRESET_STATION) || !tag.contains(PRESET_GROUP)) {
            if (player instanceof ServerPlayer serverPlayer) {
                if (isLight && be instanceof LightBlockEntity light) {
                    // detectar raíces vecinas distintas para fusionar
                    BlockPos rootHere = LightBlockEntity.findRoot(serverPlayer.serverLevel(), pos);
                    BlockPos neighborRoot = findAdjacentDifferentRoot(serverPlayer.serverLevel(), pos, rootHere, light.getStationId(), light.getGroupId());
                    if (rootHere != null && neighborRoot != null) {
                        LightBlockEntity rootA = (LightBlockEntity) serverPlayer.serverLevel().getBlockEntity(rootHere);
                        LightBlockEntity rootB = (LightBlockEntity) serverPlayer.serverLevel().getBlockEntity(neighborRoot);
                        if (rootA != null && rootB != null) {
                            com.chiridev.metro.networking.Packets.openMergeRoots(serverPlayer, rootHere, rootA.getStationId(), rootA.getGroupId(), neighborRoot, rootB.getStationId(), rootB.getGroupId());
                            return InteractionResult.SUCCESS;
                        }
                    }
                    if (!light.getStationId().isEmpty() && !light.getGroupId().isEmpty()) {
                        String coords = light.getCopySource() != null ? light.getCopySource().getX() + ", " + light.getCopySource().getY() + ", " + light.getCopySource().getZ() : "-";
                        sendMessage(player, "message.metromadrid.metro_customizer.copy_info", light.getStationId(), light.getGroupId(), coords);
                    }
                }
                String type = isLight ? "light" : isRedstone ? "redstone" : "";
                com.chiridev.metro.networking.Packets.openAssignBlockFor(serverPlayer, pos.asLong(), type);
                sendMessage(player, "message.metromadrid.metro_customizer.open_assign");
            } else {
                sendMessage(player, "message.metromadrid.metro_customizer.no_preset");
            }
            return InteractionResult.SUCCESS;
        }

        String station = tag.getString(PRESET_STATION);
        String group = tag.getString(PRESET_GROUP);

        if (!GroupManager.hasGroup(station, group)) {
            sendMessage(player, "message.metromadrid.metro_customizer.group_not_found", station, group);
            return InteractionResult.SUCCESS;
        }

        if (isLight && be instanceof LightBlockEntity light) {
            if (light.getCopySource() != null && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                BlockPos root = LightBlockEntity.findRoot(serverLevel, light.getBlockPos());
                if (root != null) {
                    BlockEntity rootBe = serverLevel.getBlockEntity(root);
                    if (rootBe instanceof LightBlockEntity rootLight) {
                        rootLight.setStationAndGroup(station, group);
                        sendMessage(player, "message.metromadrid.metro_customizer.assigned_light", station, group);
                        return InteractionResult.SUCCESS;
                    }
                }
                sendMessage(player, "message.metromadrid.metro_customizer.not_compatible");
                return InteractionResult.SUCCESS;
            }
            light.setStationAndGroup(station, group);
            sendMessage(player, "message.metromadrid.metro_customizer.assigned_light", station, group);
            return InteractionResult.SUCCESS;
        }

        if (isRedstone && be instanceof RedstoneBlockEntity redstone) {
            redstone.setStationAndGroup(station, group);
            sendMessage(player, "message.metromadrid.metro_customizer.assigned_redstone", station, group);
            return InteractionResult.SUCCESS;
        }

        if (isButton && be instanceof OperatorButtonBlockEntity btn) {
            btn.setStationAndGroup(station, group);
            sendMessage(player, "message.metromadrid.metro_customizer.assigned_light", station, group);
            return InteractionResult.SUCCESS;
        }

        sendMessage(player, "message.metromadrid.metro_customizer.block_unconfigured");
        return InteractionResult.SUCCESS;
    }

    private static void savePreset(ItemStack stack, String station, String group) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(PRESET_STATION, station);
        tag.putString(PRESET_GROUP, group);
    }

    private void sendMessage(Player player, String key, Object... args) {
        Component prefix = Component.translatable("message.metromadrid.prefix");
        Component msg = Component.translatable(key, args);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(prefix.copy().append(msg));
        } else {
            player.displayClientMessage(prefix.copy().append(msg), false);
        }
    }

    private BlockPos findAdjacentDifferentRoot(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockPos ownRoot, String station, String group) {
        for (var dir : net.minecraft.core.Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            BlockEntity be = level.getBlockEntity(neighbor);
            if (be instanceof LightBlockEntity) {
                BlockPos root = LightBlockEntity.findRoot(level, neighbor);
                if (root != null && (ownRoot == null || !root.equals(ownRoot))) {
                    LightBlockEntity rootBe = (LightBlockEntity) level.getBlockEntity(root);
                    if (rootBe != null && (!rootBe.getStationId().equals(station) || !rootBe.getGroupId().equals(group))) {
                        return root;
                    }
                }
            }
        }
        return null;
    }
}
