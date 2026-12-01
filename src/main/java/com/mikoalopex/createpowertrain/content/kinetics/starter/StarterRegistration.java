package com.mikoalopex.createpowertrain.content.kinetics.starter;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.neoforge.registries.*;

public final class StarterRegistration {
 public static final DeferredBlock<StarterBlock> BLOCK = CreatePowertrain.BLOCKS.register("starter",
  () -> new StarterBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredItem<BlockItem> ITEM = CreatePowertrain.ITEMS.register("starter", () -> new BlockItem(BLOCK.get(), new Item.Properties()));
 public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StarterBlockEntity>> BLOCK_ENTITY =
  CreatePowertrain.BLOCK_ENTITY_TYPES.register("starter", () -> BlockEntityType.Builder.of(
   (pos,state) -> new StarterBlockEntity(StarterRegistration.BLOCK_ENTITY.get(),pos,state), BLOCK.get()).build(null));
 public static void registerArm(net.neoforged.neoforge.registries.RegisterEvent event) {
  var registry = com.simibubi.create.api.registry.CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE;
  if (event.getRegistryKey().equals(registry.key()))
   net.minecraft.core.Registry.register(registry, CreatePowertrain.path("starter"), new StarterArmInteractionPointType());
 }
 public static void init() {}
 private StarterRegistration() {}
}
