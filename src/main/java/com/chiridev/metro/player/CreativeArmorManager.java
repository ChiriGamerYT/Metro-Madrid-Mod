package com.chiridev.metro.player;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

public final class CreativeArmorManager {

    private static final Map<UUID, GameType> LAST_MODE = new HashMap<>();
    private static final Map<UUID, ItemStack[]> SAVED_ARMOR = new HashMap<>();

    private CreativeArmorManager() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var present = new HashSet<UUID>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                present.add(id);
                GameType current = player.gameMode.getGameModeForPlayer();
                GameType previous = LAST_MODE.get(id);
                if (previous == null) {
                    LAST_MODE.put(id, current);
                    continue;
                }
                if (previous != current) {
                    handleTransition(player, previous, current);
                    LAST_MODE.put(id, current);
                }
            }
            LAST_MODE.keySet().retainAll(present);
            SAVED_ARMOR.keySet().retainAll(present);
        });
    }

    private static void handleTransition(ServerPlayer player, GameType previous, GameType current) {
        if (!previous.isCreative() && current.isCreative()) {
            saveArmor(player);
        } else if (previous.isCreative() && !current.isCreative()) {
            restoreArmor(player);
        }
    }

    private static void saveArmor(ServerPlayer player) {
        ItemStack[] copy = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack stack = player.getInventory().armor.get(i);
            copy[i] = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        }
        SAVED_ARMOR.put(player.getUUID(), copy);
    }

    private static void restoreArmor(ServerPlayer player) {
        ItemStack[] saved = SAVED_ARMOR.remove(player.getUUID());
        if (saved == null) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            player.getInventory().armor.set(i, saved[i].copy());
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }
}
