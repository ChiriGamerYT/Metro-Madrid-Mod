package com.chiridev.metro.client;

import com.chiridev.metro.block.BaseLightBlock;
import com.chiridev.metro.block.RedstoneBlockControlled;
import com.chiridev.metro.blockentity.LightBlockEntity;
import com.chiridev.metro.blockentity.RedstoneBlockEntity;
import com.chiridev.metro.registry.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

import java.util.Objects;

public final class HudOverlay {

    private HudOverlay() {}

    public static void register() {
        HudRenderCallback.EVENT.register(HudOverlay::render);
        ClientTickEvents.END_CLIENT_TICK.register(client -> spawnRootParticles());
    }

    private static void render(net.minecraft.client.gui.GuiGraphics guiGraphics, float tickDelta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }

        // Solo si tenemos el Metro Customizer en la mano principal
        if (!mc.player.getMainHandItem().is(ModItems.METRO_CUSTOMIZER)) {
            return;
        }

        // Raycast a 5 bloques
        HitResult hit = mc.player.pick(5.0D, tickDelta, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockHitResult bhr = (BlockHitResult) hit;
        BlockPos pos = bhr.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);

        // Solo nuestros bloques de luz / redstone
        if (!(state.getBlock() instanceof BaseLightBlock) &&
            !(state.getBlock() instanceof RedstoneBlockControlled)) {
            return;
        }

        BlockEntity be = mc.level.getBlockEntity(pos);
        String stationId = "";
        String groupId = "";
        String type = "";

        if (be instanceof LightBlockEntity lightBe) {
            stationId = lightBe.getStationId();
            groupId = lightBe.getGroupId();
            type = "light";
            if (lightBe.getCopySource() != null) {
                pos = lightBe.getCopySource();
            }
        } else if (be instanceof RedstoneBlockEntity redstoneBe) {
            stationId = redstoneBe.getStationId();
            groupId = redstoneBe.getGroupId();
            type = "redstone";
        } else {
            return;
        }

        boolean configured = stationId != null && !stationId.isEmpty() && groupId != null && !groupId.isEmpty();
        Component text = configured
                ? Component.translatable("gui.metromadrid.hud.info", stationId, groupId, type)
                : Component.translatable("gui.metromadrid.hud.unconfigured");
        Component coords = Component.literal("XYZ: " + pos.getX() + " " + pos.getY() + " " + pos.getZ());

        int x = 10;
        int y = 10;
        guiGraphics.drawString(mc.font, text, x, y, 0xFFFFFF);
        y += 12;
        guiGraphics.drawString(mc.font, coords, x, y, 0xAAAAAA);
    }

    private static void spawnRootParticles() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (!mc.player.getMainHandItem().is(ModItems.METRO_CUSTOMIZER)) return;

        BlockPos playerPos = mc.player.blockPosition();
        int radius = 20;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = playerPos.offset(dx, dy, dz);
                    BlockEntity be = mc.level.getBlockEntity(pos);
                    if (!(be instanceof LightBlockEntity light)) continue;
                    if (light.getCopySource() != null) continue;
                    if (light.getStationId().isEmpty() || light.getGroupId().isEmpty()) continue;
                    int hash = Objects.hash(pos.getX(), pos.getY(), pos.getZ());
                    float r = ((hash >> 16) & 0xFF) / 255f;
                    float g = ((hash >> 8) & 0xFF) / 255f;
                    float b = (hash & 0xFF) / 255f;
                    Vector3f color = new Vector3f(r, g, b);
                    double x = pos.getX() + 0.5 + (mc.level.random.nextDouble() - 0.5) * 0.6;
                    double y = pos.getY() + 0.6 + mc.level.random.nextDouble() * 0.4;
                    double z = pos.getZ() + 0.5 + (mc.level.random.nextDouble() - 0.5) * 0.6;
                    mc.level.addParticle(new DustParticleOptions(color, 1.2f), x, y, z, 0, 0.01, 0);
                }
            }
        }
    }
}
