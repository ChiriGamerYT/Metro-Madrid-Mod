package com.chiridev.metro.item;

import com.chiridev.metro.blockentity.LightBlockEntity;
import com.chiridev.metro.blockentity.RedstoneBlockEntity;
import com.chiridev.metro.networking.Packets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class MetroPanelItem extends Item {

    public MetroPanelItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof LightBlockEntity light) {
            if (!light.getStationId().isEmpty() && !light.getGroupId().isEmpty()) {
                Packets.openGroupControlFor(serverPlayer, light.getStationId(), light.getGroupId());
                return InteractionResult.SUCCESS;
            }
        } else if (be instanceof RedstoneBlockEntity redstone) {
            if (!redstone.getStationId().isEmpty() && !redstone.getGroupId().isEmpty()) {
                Packets.openGroupControlFor(serverPlayer, redstone.getStationId(), redstone.getGroupId());
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            Packets.openPanelFor(serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
