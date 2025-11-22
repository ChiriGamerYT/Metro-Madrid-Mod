package com.chiridev.metro.client.gui;

import com.chiridev.metro.networking.ClientPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class GroupControlScreen extends Screen {

    private final String stationId;
    private final String groupId;
    private final String type;
    private boolean on;
    private int intensity;
    private final boolean enabled;

    private Button onOffButton;
    private Button intensityMinusButton;
    private Button intensityPlusButton;

    public GroupControlScreen(String stationId,
                              String groupId,
                              String type,
                              boolean on,
                              int intensity,
                              boolean enabled) {
        super(Component.translatable("gui.metromadrid.group_control.title", stationId, groupId));
        this.stationId = stationId;
        this.groupId = groupId;
        this.type = type;
        this.on = on;
        this.intensity = intensity;
        this.enabled = enabled;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();

        int centerX = this.width / 2;
        int y = 40;

        // Tipo
        this.addRenderableWidget(
                Button.builder(
                        Component.translatable("gui.metromadrid.group_control.type", type),
                        b -> {}
                ).bounds(centerX - 100, y, 200, 20).build()
        );
        y += 30;

        // Botón ON/OFF
        onOffButton = Button.builder(
                getOnOffComponent(),
                b -> {
                    on = !on;
                    onOffButton.setMessage(getOnOffComponent());
                }
        ).bounds(centerX - 100, y, 200, 20).build();
        this.addRenderableWidget(onOffButton);
        y += 30;

        // Controles de intensidad solo si es luz
        if ("light".equals(type)) {
            // Etiqueta intensidad (simulada con botón desactivado)
            Button label = Button.builder(
                    Component.translatable("gui.metromadrid.group_control.intensity")
                            .append(Component.literal(": " + intensity)),
                    b -> {}
            ).bounds(centerX - 100, y, 200, 20).build();
            label.active = false;
            this.addRenderableWidget(label);
            y += 25;

            intensityMinusButton = Button.builder(
                    Component.literal("-"),
                    b -> {
                        if (intensity > 0) {
                            intensity--;
                            label.setMessage(
                                    Component.translatable("gui.metromadrid.group_control.intensity")
                                            .append(Component.literal(": " + intensity))
                            );
                        }
                    }
            ).bounds(centerX - 60, y, 40, 20).build();
            this.addRenderableWidget(intensityMinusButton);

            intensityPlusButton = Button.builder(
                    Component.literal("+"),
                    b -> {
                        if (intensity < 15) {
                            intensity++;
                            label.setMessage(
                                    Component.translatable("gui.metromadrid.group_control.intensity")
                                            .append(Component.literal(": " + intensity))
                            );
                        }
                    }
            ).bounds(centerX + 20, y, 40, 20).build();
            this.addRenderableWidget(intensityPlusButton);

            y += 30;
        }

        // Botón aplicar
        Button apply = Button.builder(
                Component.translatable("gui.metromadrid.group_control.apply"),
                b -> {
                    int sendIntensity = "light".equals(type) ? intensity : 15;
                    ClientPackets.sendUpdateGroupState(stationId, groupId, on, sendIntensity);
                    Minecraft.getInstance().setScreen(null);
                }
        ).bounds(centerX - 100, y, 200, 20).build();
        this.addRenderableWidget(apply);
        y += 30;

        // Indicador disabled
        if (!enabled) {
            Button disabledBtn = Button.builder(
                    Component.translatable("gui.metromadrid.group_control.disabled"),
                    b -> {}
            ).bounds(centerX - 100, y, 200, 20).build();
            disabledBtn.active = false;
            this.addRenderableWidget(disabledBtn);
        }
    }

    private Component getOnOffComponent() {
        return Component.translatable("gui.metromadrid.group_control.on")
                .append(Component.literal(": " + (on ? "ON" : "OFF")));
    }

    public static void open(String stationId,
                            String groupId,
                            String type,
                            boolean on,
                            int intensity,
                            boolean enabled) {

        Minecraft.getInstance().setScreen(
                new GroupControlScreen(stationId, groupId, type, on, intensity, enabled)
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
