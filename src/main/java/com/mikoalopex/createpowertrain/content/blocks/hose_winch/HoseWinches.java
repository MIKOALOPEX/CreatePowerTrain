package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.*;

/** Registers the physical hose winch independently of Create's hose pulley. */
public final class HoseWinches {
    public static final DeferredBlock<HoseWinchBlock> BLOCK = CreatePowertrain.BLOCKS.register("physical_hose_winch",
        () -> new HoseWinchBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<BlockItem> ITEM = CreatePowertrain.ITEMS.register("physical_hose_winch",
        () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoseWinchBlockEntity>> BLOCK_ENTITY =
        CreatePowertrain.BLOCK_ENTITY_TYPES.register("physical_hose_winch", () -> BlockEntityType.Builder.of(
            HoseWinchBlockEntity::new, BLOCK.get()).build(null));
    public static void init() {}
    private HoseWinches() {}
}
