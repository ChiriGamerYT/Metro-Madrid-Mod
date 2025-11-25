package com.chiridev.metro.registry;

import com.chiridev.metro.MetroMadridMod;
import com.chiridev.metro.blockentity.LightBlockEntity;
import com.chiridev.metro.blockentity.RedstoneBlockEntity;
import com.chiridev.metro.blockentity.OperatorButtonBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class ModBlockEntities {

    public static BlockEntityType<LightBlockEntity> LIGHT_BLOCK_ENTITY;
    public static BlockEntityType<RedstoneBlockEntity> REDSTONE_BLOCK_ENTITY;
    public static BlockEntityType<OperatorButtonBlockEntity> OPERATOR_BUTTON_BLOCK_ENTITY;

    public static void registerBlockEntities() {
        LIGHT_BLOCK_ENTITY = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation(MetroMadridMod.MOD_ID, "light_block_entity"),
                FabricBlockEntityTypeBuilder.create(LightBlockEntity::new, ModBlocks.LIGHT_BLOCK).build(null)
        );

        REDSTONE_BLOCK_ENTITY = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation(MetroMadridMod.MOD_ID, "redstone_block_entity"),
                FabricBlockEntityTypeBuilder.create(RedstoneBlockEntity::new, ModBlocks.REDSTONE_BLOCK).build(null)
        );

        OPERATOR_BUTTON_BLOCK_ENTITY = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                new ResourceLocation(MetroMadridMod.MOD_ID, "operator_button_block_entity"),
                FabricBlockEntityTypeBuilder.create(OperatorButtonBlockEntity::new, ModBlocks.OPERATOR_BUTTON).build(null)
        );

        System.out.println("[MetroMadrid] BlockEntities registrados.");
    }
}
