package com.chiridev.metro.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class OperatorKeyItem extends Item {

    public OperatorKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!(entity instanceof Player player) || level.isClientSide()) {
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        // Solo se puede reclamar en creativo; si no, se borra
        if (!tag.contains("Owner")) {
            if (player.isCreative()) {
                tag.putString("Owner", player.getStringUUID());
            } else {
                player.getInventory().removeItem(stack);
                return;
            }
        }

        // Si no eres el dueño y no eres creativo, intenta devolver al dueño o borrar
        if (!player.isCreative() && !player.getStringUUID().equals(tag.getString("Owner"))) {
            sendBackToOwner(level, stack.copy(), tag.getString("Owner"));
            player.getInventory().removeItem(stack);
        }
    }

    public static boolean canUse(Player player, ItemStack stack) {
        if (player.isCreative()) return true;
        CompoundTag tag = stack.getTag();
        return tag != null && player.getStringUUID().equals(tag.getString("Owner"));
    }

    private static void sendBackToOwner(Level level, ItemStack stack, String owner) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (owner == null || owner.isEmpty()) return;
        try {
            ServerPlayer ownerPlayer = serverLevel.getServer().getPlayerList().getPlayer(java.util.UUID.fromString(owner));
            if (ownerPlayer != null) {
                boolean added = ownerPlayer.getInventory().add(stack);
                if (!added) {
                    stack.setCount(0);
                }
            } else {
                stack.setCount(0);
            }
        } catch (IllegalArgumentException ignored) {
            stack.setCount(0);
        }
    }
}
