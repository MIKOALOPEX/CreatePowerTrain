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
  var models = java.nio.file.Path.of("src/main/resources/assets/createpowertrain/models");
  var item = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(models.resolve("item/starter.json"))).getAsJsonObject();
  var body = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(models.resolve("block/starter/block.json"))).getAsJsonObject();
  var bodyElements = body.getAsJsonArray("elements");
  int bodyIndex = 0;
  for (var element : item.getAsJsonArray("elements")) {
   var cube = element.getAsJsonObject();
   if (cube.has("name") && cube.get("name").getAsString().equals("shaft")) continue;
   if (!element.equals(bodyElements.get(bodyIndex++)))
    throw new AssertionError("World and item starter geometry differ");
  }
  if (bodyIndex != bodyElements.size()) throw new AssertionError("Unexpected world geometry");
  if (!body.get("render_type").getAsString().equals("minecraft:cutout"))
   throw new AssertionError("Starter recess requires alpha cutout");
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
   var variants = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
       java.nio.file.Path.of("src/main/resources/assets/createpowertrain/blockstates/starter.json")))
       .getAsJsonObject().getAsJsonObject("variants");
   var variant = variants.getAsJsonObject("facing=" + facing.getSerializedName());
   int rx = variant.has("x") ? variant.get("x").getAsInt() : 0;
   int ry = variant.has("y") ? variant.get("y").getAsInt() : 0;
   var modelDirection = new org.joml.Vector3f(0, 0, 1);
   net.minecraft.client.resources.model.BlockModelRotation.by(rx, ry).getRotation().getLeftRotation().transform(modelDirection);
   if (modelDirection.distance(facing.getStepX(), facing.getStepY(), facing.getStepZ()) > 1e-5)
    throw new AssertionError("Starter body/output facing mismatch: " + facing);
   for (var side : net.minecraft.core.Direction.values())
    if (block.hasShaftTowards(null, net.minecraft.core.BlockPos.ZERO, state, side) != (side == facing))
     throw new AssertionError("Starter output on wrong side: " + facing);
   int panels = 0;
   for (var side : net.minecraft.core.Direction.values()) {
    if (!transform.isSideActive(state, side)) continue;
    panels++;
    var offset = transform.getLocalOffset(null, net.minecraft.core.BlockPos.ZERO, state);
    double surface = offset.get(side.getAxis());
    double expected = side.getAxisDirection() == net.minecraft.core.Direction.AxisDirection.POSITIVE
      ? 14.01 / 16 : 1 - 14.01 / 16;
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
