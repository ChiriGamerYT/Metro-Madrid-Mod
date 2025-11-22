package com.chiridev.metro.client.gui;

import com.chiridev.metro.networking.ClientPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class AssignBlockScreen extends Screen {

    private final BlockPos pos;
    private final String blockType;
    private final List<Entry> entries;
    private static final int PAGE_SIZE = 7;
    private int currentPage = 0;
    private EditBox searchBox;
    private String filter = "";

    public AssignBlockScreen(BlockPos pos, String blockType, List<Entry> entries) {
        super(Component.translatable("gui.metromadrid.assign_block.title"));
        this.pos = pos;
        this.blockType = blockType;
        this.entries = new ArrayList<>(entries);
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();

        if (searchBox == null) {
            searchBox = new EditBox(this.font, this.width / 2 - 120, 15, 240, 20, Component.literal("search"));
            searchBox.setSuggestion("Buscar estación o grupo...");
            searchBox.setResponder(text -> {
                filter = text != null ? text.trim().toUpperCase() : "";
                currentPage = 0;
                this.init();
            });
        } else {
            searchBox.setX(this.width / 2 - 120);
        }
        this.addRenderableWidget(searchBox);

        List<Entry> filtered = entries.stream()
                .filter(e -> blockType == null || blockType.isEmpty() || Objects.equals(e.type(), blockType))
                .filter(e -> filter.isEmpty() ||
                        e.station().toUpperCase().contains(filter) ||
                        e.group().toUpperCase().contains(filter))
                .collect(Collectors.toList());

        int startIndex = currentPage * PAGE_SIZE;
        int endIndex = Math.min(startIndex + PAGE_SIZE, filtered.size());

        int x = this.width / 2 - 120;
        int y = 40;

        if (filtered.isEmpty()) {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.metromadrid.assign_block.no_groups"),
                    b -> onClose()).bounds(x, y, 240, 20).build());
            return;
        }

        for (int i = startIndex; i < endIndex; i++) {
            Entry e = filtered.get(i);
            String line = e.station() + " / " + e.group() + " [" + e.type() + "]";
            this.addRenderableWidget(Button.builder(
                    Component.literal(line),
                    b -> {
                        ClientPackets.sendAssignBlock(pos, e.station(), e.group());
                        onClose();
                    }).bounds(x, y, 240, 20).build());
            y += 24;
        }

        int total = filtered.size();
        int yPagination = this.height - 40;
        int btnW = 80;
        int gap = 10;
        int totalW = btnW * 2 + gap;
        int xStart = (this.width - totalW) / 2;

        Button prev = Button.builder(Component.literal("< Anterior"), b -> {
            if (currentPage > 0) {
                currentPage--;
                this.init();
            }
        }).bounds(xStart, yPagination, btnW, 20).build();
        prev.active = currentPage > 0;
        this.addRenderableWidget(prev);

        boolean hasMore = endIndex < total;
        Button next = Button.builder(Component.literal("Siguiente >"), b -> {
            if (hasMore) {
                currentPage++;
                this.init();
            }
        }).bounds(xStart + btnW + gap, yPagination, btnW, 20).build();
        next.active = hasMore;
        this.addRenderableWidget(next);
    }

    public static void open(BlockPos pos, String blockType, List<Entry> entries) {
        Minecraft.getInstance().setScreen(new AssignBlockScreen(pos, blockType, entries));
    }

    public record Entry(String station, String group, String type) {}

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
