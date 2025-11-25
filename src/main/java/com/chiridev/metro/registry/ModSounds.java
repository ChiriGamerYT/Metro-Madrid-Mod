package com.chiridev.metro.registry;

import com.chiridev.metro.MetroMadridMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public class ModSounds {

    public static final SoundEvent CARD_ACCEPT = register("card_accept");

    private static SoundEvent register(String name) {
        ResourceLocation id = new ResourceLocation(MetroMadridMod.MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {
        // Llamar en onInitialize para asegurar el classload
    }
}
