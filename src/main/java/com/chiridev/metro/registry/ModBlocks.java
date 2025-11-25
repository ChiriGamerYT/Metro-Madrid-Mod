package com.chiridev.metro.registry;

import com.chiridev.metro.MetroMadridMod;
import com.chiridev.metro.block.BaseLightBlock;
import com.chiridev.metro.block.RedstoneBlockControlled;
import com.chiridev.metro.block.OperatorButtonBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Supplier;

public class ModBlocks {

    public static final Block LIGHT_BLOCK = registerBlock("light_block", () ->
            new BaseLightBlock(BlockBehaviour.Properties.of()
                    .strength(1.0f)
                    .lightLevel(state -> state.hasProperty(BaseLightBlock.INTENSITY)
                            ? state.getValue(BaseLightBlock.INTENSITY)
                            : 0)
            ));

    public static final Block REDSTONE_BLOCK = registerBlock("redstone_block", () ->
            new RedstoneBlockControlled(BlockBehaviour.Properties.of()
                    .strength(1.0f))
    );

    public static final Block OPERATOR_BUTTON = registerBlock("operator_button", () ->
            new OperatorButtonBlock(BlockBehaviour.Properties.of()
                    .strength(1.0f)
                    .noOcclusion()
                    .lightLevel(state -> state.hasProperty(OperatorButtonBlock.LIT) && state.getValue(OperatorButtonBlock.LIT) ? 1 : 0))
    );

    private static Block registerBlock(String name, Supplier<Block> blockFactory) {
        ResourceLocation id = new ResourceLocation(MetroMadridMod.MOD_ID, name);
        Block block = blockFactory.get();
        registerBlockItem(id, block);
        return Registry.register(BuiltInRegistries.BLOCK, id, block);
    }

    private static void registerBlockItem(ResourceLocation id, Block block) {
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, new Item.Properties()));
    }

    public static void registerModBlocks() {
        System.out.println("[MetroMadrid] Registrando bloques...");
    }
}
