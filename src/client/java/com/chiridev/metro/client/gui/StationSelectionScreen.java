package com.chiridev.metro.client.gui;

import com.chiridev.metro.networking.ClientPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class StationSelectionScreen extends Screen {

    private final List<String> stations;
    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    private static final int PAGE_SIZE = 6; // estaciones por página

    private int currentPage = 0;

    public StationSelectionScreen(List<String> stations) {
        super(Component.translatable("gui.metromadrid.station_select.title"));
        this.stations = stations;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();

        int x = (this.width - BUTTON_WIDTH) / 2;
        int yStart = 40;

        int startIndex = currentPage * PAGE_SIZE;
        int endIndex = Math.min(startIndex + PAGE_SIZE, stations.size());

        // Botones de estaciones de la página actual
        for (int i = startIndex; i < endIndex; i++) {
            String station = stations.get(i);
            Button button = Button.builder(
                    Component.literal(station),
                    b -> {
                        ClientPackets.requestOpenGroups(station);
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
        boolean hasMore = endIndex < stations.size();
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

    public static void open(List<String> stations) {
        Minecraft.getInstance().setScreen(new StationSelectionScreen(stations));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
