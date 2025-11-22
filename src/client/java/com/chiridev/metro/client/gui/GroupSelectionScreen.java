package com.chiridev.metro.client.gui;

import com.chiridev.metro.networking.ClientPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class GroupSelectionScreen extends Screen {

    private final String stationId;
    private final List<String> groupIds;
    private final List<String> types;
    private final List<Boolean> ons;
    private final List<Integer> intensities;
    private final List<Boolean> enabledList;

    private static final int BUTTON_WIDTH = 260;
    private static final int BUTTON_HEIGHT = 20;
    private static final int PAGE_SIZE = 6; // grupos por página

    private int currentPage = 0;

    public GroupSelectionScreen(String stationId,
                                List<String> groupIds,
                                List<String> types,
                                List<Boolean> ons,
                                List<Integer> intensities,
                                List<Boolean> enabledList) {
        super(Component.translatable("gui.metromadrid.group_select.title", stationId));
        this.stationId = stationId;
        this.groupIds = groupIds;
        this.types = types;
        this.ons = ons;
        this.intensities = intensities;
        this.enabledList = enabledList;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();

        int x = (this.width - BUTTON_WIDTH) / 2;
        int yStart = 40;

        int startIndex = currentPage * PAGE_SIZE;
        int endIndex = Math.min(startIndex + PAGE_SIZE, groupIds.size());

        for (int i = startIndex; i < endIndex; i++) {
            String groupId = groupIds.get(i);
            String type = types.get(i);
            boolean on = ons.get(i);
            int intensity = intensities.get(i);
            boolean enabled = enabledList.get(i);

            String status = on ? "ON" : "OFF";
            String enabledStr = enabled ? "" : " (disabled)";
            String line = groupId + " [" + type + " | " + status + " | " + intensity + "]" + enabledStr;

            final int index = i;
            Button button = Button.builder(
                    Component.literal(line),
                    b -> {
                        ClientPackets.requestOpenGroupControl(stationId, groupIds.get(index));
                        onClose();
                    }
            ).bounds(x, yStart, BUTTON_WIDTH, BUTTON_HEIGHT).build();

            this.addRenderableWidget(button);
            yStart += BUTTON_HEIGHT + 4;
        }

        // Botones de paginación
        int yPagination = this.height - 40;
        int btnWidth = 80;
        int spacing = 10;
        int totalWidth = btnWidth * 2 + spacing;
        int xStart = (this.width - totalWidth) / 2;

        int totalGroups = groupIds.size();

        // Botón Anterior
        Button prevButton = Button.builder(
                Component.literal("< Anterior"),
                b -> {
                    if (currentPage > 0) {
                        currentPage--;
                        this.init(this.minecraft, this.width, this.height);
                    }
                }
        ).bounds(xStart, yPagination, btnWidth, BUTTON_HEIGHT).build();
        prevButton.active = currentPage > 0;
        this.addRenderableWidget(prevButton);

        // Botón Siguiente
        boolean hasMore = endIndex < totalGroups;
        Button nextButton = Button.builder(
                Component.literal("Siguiente >"),
                b -> {
                    if (hasMore) {
                        currentPage++;
                        this.init(this.minecraft, this.width, this.height);
                    }
                }
        ).bounds(xStart + btnWidth + spacing, yPagination, btnWidth, BUTTON_HEIGHT).build();
        nextButton.active = hasMore;
        this.addRenderableWidget(nextButton);
    }

    public static void open(String stationId,
                            List<String> groupIds,
                            List<String> types,
                            List<Boolean> ons,
                            List<Integer> intensities,
                            List<Boolean> enabledList) {

        Minecraft.getInstance().setScreen(
                new GroupSelectionScreen(stationId, groupIds, types, ons, intensities, enabledList)
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
