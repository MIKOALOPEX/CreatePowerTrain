package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.integration.simulated.SimulatedPhysicalHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.PhysicalHoseBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.joml.Vector3d;

/** Native strand owner with kinetic length control and the hose transport pipeline. */
public final class HoseWinchBlockEntity extends SimulatedPhysicalHoseBlockEntity {
    public HoseWinchBlockEntity(BlockPos pos, BlockState state) { super(HoseWinches.BLOCK_ENTITY.get(), pos, state); }
    @Override protected boolean kineticHose() { return true; }
    @Override public float calculateStressApplied() {
        lastStressApplied = 4;
        return lastStressApplied;
    }
    @Override public IFluidHandler getFluidHandler(Direction side) {
        return side == getBlockState().getValue(HoseWinchBlock.FACING).getOpposite() ? super.getFluidHandler(side) : null;
    }
    public static Vec3 orient(Vec3 vector, Direction shaft) {
        Direction modelFacing = shaft.getOpposite();
        return VecHelper.rotate(VecHelper.rotate(vector, AngleHelper.verticalAngle(modelFacing), Direction.Axis.X),
            AngleHelper.horizontalAngle(modelFacing), Direction.Axis.Y);
    }
    public Vec3 hoseNormal() { return orient(new Vec3(0, -1, 0), getBlockState().getValue(HoseWinchBlock.FACING)); }
    @Override public Vec3 getAttachmentPoint(BlockPos pos, BlockState state) {
        return pos.getCenter().add(orient(new Vec3(0, -6.0 / 16, 0), state.getValue(HoseWinchBlock.FACING)));
    }
    @Override public Vector3d getCenter() {
        Vec3 point = getAttachmentPoint(worldPosition, getBlockState());
        return new Vector3d(point.x, point.y, point.z);
    }
    @Override public boolean connectPhysical(PhysicalHoseBlockEntity target) {
        // One native strand has one motorized owner.
        if (target instanceof HoseWinchBlockEntity || target.isCopycat()) return false;
        return super.connectPhysical(target);
    }
    @Override public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || getSpeed() == 0 || !getBehavior().ownsRope()) return;
        var rope = getBehavior().getAttachedStrand();
        if (rope == null || !rope.isActive() || !rope.areAttachmentsLoaded(server) || !anchors.isEmpty() || anchorsDirty) return;
        rope.updatePose();
        int count = rope.getPoints().size();
        double extension = rope.getExtension();
        if (count < 2 || extension + count - 2 < 1) return;
        var motion = HoseWinchMotion.compute(extension, count, rope.getCurrentExtension(), getSpeed(),
            Math.max(1, Config.hoseMaxLength),
            dev.simulated_team.simulated.service.SimConfigService.INSTANCE.server().blocks.maxRopeStretchAllowed.get(), false);
        if (motion.unchanged()) return;
        for (int i = 0; i < motion.pointsToRemove(); i++) rope.removeFirstPoint();
        Vec3 world = Sable.HELPER.projectOutOfSubLevel(level, getAttachmentPoint(worldPosition, getBlockState()));
        for (int i = 0; i < motion.pointsToAdd(); i++) rope.addPoint(new Vector3d(world.x, world.y, world.z));
        rope.updateFirstSegmentExtension(motion.firstSegmentExtension());
        setChanged();
    }
}
