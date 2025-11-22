package com.chiridev.metro;

import com.chiridev.metro.client.HudOverlay;
import com.chiridev.metro.networking.ClientPackets;
import net.fabricmc.api.ClientModInitializer;

public class MetroMadridClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientPackets.register();
        HudOverlay.register();
        System.out.println("[MetroMadrid] Cliente inicializado.");
    }
}
