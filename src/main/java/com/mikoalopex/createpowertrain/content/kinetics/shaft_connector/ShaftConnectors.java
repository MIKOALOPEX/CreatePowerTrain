package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.simibubi.create.AllBlocks;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Registration for the paired shaft connector block, item, and block entity. */
public final class ShaftConnectors {

    public static final DeferredBlock<ShaftConnectorBlock> BLOCK = CreatePowertrain.BLOCKS.register("shaft_connector",
        () -> new ShaftConnectorBlock(BlockBehaviour.Properties.ofFullCopy(AllBlocks.SHAFT.get())));

    public static final DeferredItem<ShaftConnectorItem> ITEM = CreatePowertrain.ITEMS.register("shaft_connector",
        () -> new ShaftConnectorItem(BLOCK.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShaftConnectorBlockEntity>> BLOCK_ENTITY =
        CreatePowertrain.BLOCK_ENTITY_TYPES.register("shaft_connector",
            () -> BlockEntityType.Builder.of(ShaftConnectorBlockEntity::new, BLOCK.get()).build(null));

    public static void init() {
    }

    private ShaftConnectors() {
    }
}
