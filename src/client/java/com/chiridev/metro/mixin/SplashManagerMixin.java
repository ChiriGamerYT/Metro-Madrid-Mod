package com.chiridev.metro.mixin;

import net.minecraft.client.resources.SplashManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mixin(SplashManager.class)
public class SplashManagerMixin {

    @Shadow @Final private List<String> splashes;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void metromadrid$addCustomSplashes(ResourceManager resourceManager, CallbackInfo ci) {
        ResourceLocation extra = new ResourceLocation("metromadrid", "texts/splashes.txt");
        resourceManager.getResource(extra).ifPresent(res -> loadSplashes(res));
    }

    private void loadSplashes(Resource resource) {
        Set<String> existing = new HashSet<>(splashes);
        try (BufferedReader reader = resource.openAsReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty() && !existing.contains(line)) {
                    splashes.add(line);
                }
            }
        } catch (IOException ignored) {
            // Si falla, simplemente no añadimos las extra
        }
    }
}
