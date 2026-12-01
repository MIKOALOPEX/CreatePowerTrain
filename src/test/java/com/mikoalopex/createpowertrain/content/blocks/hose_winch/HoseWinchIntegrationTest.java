package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.PhysicalHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.items.hose_wrench.HoseWrenchTargets;

/** Checks drive isolation and the model's shaft, fluid and hose frames. */
public final class HoseWinchIntegrationTest {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.minecraft.server.Bootstrap.bootStrap();
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) field.get(null);
        for (var type : List.of(FireHoseBlockEntity.class, PhysicalHoseBlockEntity.class)) {
            var hose = (FireHoseBlockEntity) unsafe.allocateInstance(type);
            hose.updateSpeed = true;
            hose.attachKinetics(); // No world is available: ordinary ports must not touch a network.
            hose.detachKinetics();
            check(!hose.updateSpeed && !hose.hasNetwork(), "Ordinary endpoint remains outside kinetic networks");
            check(hose.calculateStressApplied() == 0 && hose.calculateAddedStressCapacity() == 0, "No endpoint stress");
        }
        var block = (HoseWinchBlock) unsafe.allocateInstance(HoseWinchBlock.class);
        check(!HoseWrenchTargets.isPortType(block), "Winch cannot be relocated as a portable hose endpoint");
        var be = (HoseWinchBlockEntity) unsafe.allocateInstance(HoseWinchBlockEntity.class);
        var stateField = net.minecraft.world.level.block.entity.BlockEntity.class.getDeclaredField("blockState");
        stateField.setAccessible(true);
        for (Direction shaft : Direction.values()) {
            var state = net.minecraft.world.level.block.Blocks.DISPENSER.defaultBlockState().setValue(HoseWinchBlock.FACING, shaft);
            stateField.set(be, state);
            var shape = block.getShape(state, null, net.minecraft.core.BlockPos.ZERO,
                net.minecraft.world.phys.shapes.CollisionContext.empty());
            check(shape.bounds().equals(block.getSubLevelCollisionShape(null, state).bounds()), "World and sublevel share the collider");
            var bounds = shape.bounds();
            for (var axis : Direction.Axis.values()) {
                double expected = axis == shaft.getAxis() ? 1 : 14.0 / 16;
                check(Math.abs(bounds.max(axis) - bounds.min(axis) - expected) < 1e-8, "14x14x16 collision dimensions");
                check(Math.abs(bounds.max(axis) + bounds.min(axis) - 1) < 1e-8, "Centered collision box");
            }
            Vec3 rotatedShaft = HoseWinchBlockEntity.orient(new Vec3(0,0,-1), shaft);
            Vec3 fluid = HoseWinchBlockEntity.orient(new Vec3(0,0,1), shaft);
            check(rotatedShaft.distanceTo(Vec3.atLowerCornerOf(shaft.getNormal())) < 1e-6, "Shaft frame " + shaft);
            check(rotatedShaft.add(fluid).length() < 1e-6, "Opposite fluid face");
            check(Math.abs(be.hoseNormal().dot(fluid)) < 1e-6, "Hose exits perpendicular to axle");
            for (Direction side : Direction.values()) {
                check(block.hasShaftTowards(null, net.minecraft.core.BlockPos.ZERO, state, side) == (side == shaft), "Single shaft");
                check((be.getFluidHandler(side) != null) == (side == shaft.getOpposite()), "Single fluid capability");
            }
            check(be.getFluidHandler(null) == null, "Unsided access cannot bypass fluid face");
            var point = be.getAttachmentPoint(net.minecraft.core.BlockPos.ZERO,state);
            check(Math.abs(point.subtract(new Vec3(.5,.5,.5)).length() - .375) < 1e-6, "Hose meets drum surface");
            check(point.subtract(new Vec3(.5,.5,.5)).normalize().distanceTo(be.hoseNormal()) < 1e-6, "Hose normal points out of the drum");
        }
        System.out.println("HoseWinchIntegration: six model orientations, fluid/shaft isolation, ordinary endpoint isolation passed");
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
