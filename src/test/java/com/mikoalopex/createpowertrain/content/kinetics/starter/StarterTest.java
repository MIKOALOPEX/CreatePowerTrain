package com.mikoalopex.createpowertrain.content.kinetics.starter;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.LoadingModList;

public final class StarterTest {
 public static void main(String[] args) throws Exception {
  SharedConstants.tryDetectVersion();
  LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
  net.minecraft.server.Bootstrap.bootStrap();
  check(-1, 500, StarterBlockEntity.State.IDLE);
  check(1000, 1000, StarterBlockEntity.State.ACTIVE);
  check(1000, 1099, StarterBlockEntity.State.ACTIVE);
  check(1000, 1100, StarterBlockEntity.State.COOLDOWN);
  check(1000, 1699, StarterBlockEntity.State.COOLDOWN);
  check(1000, 1700, StarterBlockEntity.State.IDLE);
  check(1000, 10000, StarterBlockEntity.State.IDLE);
  var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
  unsafeField.setAccessible(true);
  var block = (StarterBlock) ((sun.misc.Unsafe) unsafeField.get(null)).allocateInstance(StarterBlock.class);
  var transform = new StarterBlockEntity.StarterValueBoxTransform();
  for (var facing : net.minecraft.core.Direction.values()) {
   var state = net.minecraft.world.level.block.Blocks.DISPENSER.defaultBlockState().setValue(StarterBlock.FACING, facing);
   var bounds = block.getShape(state, null, net.minecraft.core.BlockPos.ZERO,
     net.minecraft.world.phys.shapes.CollisionContext.empty()).bounds();
   for (var axis : net.minecraft.core.Direction.Axis.values()) {
    double expected = axis == facing.getAxis() ? 1 : 10.0 / 16;
    if (Math.abs(bounds.max(axis) - bounds.min(axis) - expected) > 1e-8)
     throw new AssertionError("Starter collision dimensions: " + facing);
   }
   int panels = 0;
   for (var side : net.minecraft.core.Direction.values()) {
    if (!transform.isSideActive(state, side)) continue;
    panels++;
    var offset = transform.getLocalOffset(null, net.minecraft.core.BlockPos.ZERO, state);
    double surface = offset.get(side.getAxis());
    double expected = side.getAxisDirection() == net.minecraft.core.Direction.AxisDirection.POSITIVE
      ? 13.01 / 16 : 1 - 13.01 / 16;
    if (Math.abs(surface - expected) > 1e-6)
     throw new AssertionError("Control does not align with panel: " + facing);
   }
   if (panels != 1) throw new AssertionError("Expected one starter control");
  }
  System.out.println("Starter activation/cooldown and unloaded-time boundaries passed");
 }
 private static void check(long start,long now,StarterBlockEntity.State expected) {
  if(StarterBlockEntity.phaseAt(start,now)!=expected) throw new AssertionError("Incorrect starter phase at "+now);
 }
}
