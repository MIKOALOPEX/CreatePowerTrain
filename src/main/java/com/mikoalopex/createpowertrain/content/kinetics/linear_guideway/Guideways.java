package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.simibubi.create.AllBlocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Guideways {
    public static final DeferredBlock<GuidewayBlock> BLOCK =
        CreatePowertrain.BLOCKS.register("linear_guideway", () -> new GuidewayBlock(properties()));
    public static final DeferredBlock<GuidewaySliderBlock> SLIDER =
        CreatePowertrain.BLOCKS.register("guideway_slider", () -> new GuidewaySliderBlock(properties().noLootTable()));
    public static final DeferredItem<BlockItem> ITEM =
        CreatePowertrain.ITEMS.registerSimpleBlockItem("linear_guideway", BLOCK, new Item.Properties());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GuidewayBlockEntity>> TRACK_ENTITY =
        CreatePowertrain.BLOCK_ENTITY_TYPES.register("linear_guideway",
            () -> BlockEntityType.Builder.of(GuidewayBlockEntity::new, BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GuidewaySliderEntity>> SLIDER_ENTITY =
        CreatePowertrain.BLOCK_ENTITY_TYPES.register("guideway_slider",
            () -> BlockEntityType.Builder.of(GuidewaySliderEntity::new, SLIDER.get()).build(null));

    private Guideways() {}

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.ofFullCopy(AllBlocks.ANDESITE_CASING.get()).noOcclusion();
    }

    public static void init() {}
}
