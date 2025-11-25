package com.chiridev.metro.registry;

import com.chiridev.metro.MetroMadridMod;
import com.chiridev.metro.item.MetroCustomizerItem;
import com.chiridev.metro.item.MetroPanelItem;
import com.chiridev.metro.item.OperatorKeyItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;

public class ModItems {

    public static final Item METRO_CUSTOMIZER = registerItem("metro_customizer",
            new MetroCustomizerItem(new Item.Properties().stacksTo(1)));

    public static final Item METRO_PANEL = registerItem("metro_panel",
            new MetroPanelItem(new Item.Properties().stacksTo(1)));

    public static final Item OPERATOR_KEY = registerItem("operator_key",
            new OperatorKeyItem(new Item.Properties().stacksTo(1)));

    private static Item registerItem(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM,
                new ResourceLocation(MetroMadridMod.MOD_ID, name),
                item);
    }

    public static final ResourceKey<CreativeModeTab> METRO_TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            new ResourceLocation(MetroMadridMod.MOD_ID, "metro_tab"));

    public static final CreativeModeTab METRO_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            METRO_TAB_KEY.location(),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(METRO_PANEL))
                    .title(Component.translatable("itemGroup.metromadrid.metro_tab"))
                    .build());

    private static void populateItemGroup() {
        ItemGroupEvents.modifyEntriesEvent(METRO_TAB_KEY).register(entries -> {
            entries.accept(ModBlocks.LIGHT_BLOCK);
            entries.accept(ModBlocks.REDSTONE_BLOCK);
            entries.accept(ModBlocks.OPERATOR_BUTTON);
            entries.accept(METRO_PANEL);
            entries.accept(METRO_CUSTOMIZER);
            entries.accept(OPERATOR_KEY);
        });
    }

    public static void registerModItems() {
        System.out.println("[MetroMadrid] Items registrados.");
        populateItemGroup();
    }
}
