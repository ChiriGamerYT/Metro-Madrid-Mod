package com.chiridev.metro.client.gui;

import com.chiridev.metro.networking.ClientPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public class MergeRootsScreen extends Screen {

    private final BlockPos rootA;
    private final String stationA;
    private final String groupA;
    private final BlockPos rootB;
    private final String stationB;
    private final String groupB;

    public MergeRootsScreen(BlockPos rootA, String stationA, String groupA,
                            BlockPos rootB, String stationB, String groupB) {
        super(Component.translatable("gui.metromadrid.merge_roots.title"));
        this.rootA = rootA;
        this.stationA = stationA;
        this.groupA = groupA;
        this.rootB = rootB;
        this.stationB = stationB;
        this.groupB = groupB;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.width / 2 - 120;
        int y = 40;
        int w = 240;

        this.addRenderableWidget(Button.builder(
                Component.literal(stationA + " / " + groupA + " (" + coords(rootA) + ")"),
                b -> {
                    ClientPackets.sendMergeRoots(rootA, rootB);
                    onClose();
                }).bounds(x, y, w, 20).build());
        y += 30;
        this.addRenderableWidget(Button.builder(
                Component.literal(stationB + " / " + groupB + " (" + coords(rootB) + ")"),
                b -> {
                    ClientPackets.sendMergeRoots(rootB, rootA);
                    onClose();
                }).bounds(x, y, w, 20).build());
        y += 30;
        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.cancel"),
                b -> onClose()
        ).bounds(x, y, w, 20).build());
    }

    private String coords(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public static void open(BlockPos rootA, String stationA, String groupA,
                            BlockPos rootB, String stationB, String groupB) {
        Minecraft.getInstance().setScreen(new MergeRootsScreen(rootA, stationA, groupA, rootB, stationB, groupB));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
