package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import static com.mikoalopex.createpowertrain.content.kinetics.linear_guideway.GuidewayBlock.*;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCallbacks;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import com.verr1.synaxis.foundation.physics.BodyId;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.world.phys.Vec3;
import com.verr1.synaxis.foundation.physics.SynaxisPhysics;
import com.verr1.synaxis.foundation.physics.assembly.AssemblyRequest;
import com.verr1.synaxis.foundation.physics.assembly.AssemblyGatherOptions;
import com.verr1.synaxis.foundation.physics.constraint.ConstraintAxis;
import com.verr1.synaxis.foundation.physics.constraint.ConstraintConfiguration;
import com.verr1.synaxis.foundation.physics.constraint.ConstraintKey;
import com.verr1.synaxis.foundation.physics.constraint.command.ClearDesiredConstraintCommand;
import com.verr1.synaxis.foundation.physics.constraint.command.GenericMotorCommand;
import com.verr1.synaxis.foundation.physics.constraint.owner.SystemConstraintOwner;
import com.verr1.synaxis.foundation.physics.constraint.spec.FixedConstraintSpec;
import com.verr1.synaxis.foundation.physics.constraint.spec.GenericConstraintSpecs;
import com.verr1.synaxis.foundation.physics.constraint.spec.ConstraintSpec;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;

public final class GuidewaySliderEntity extends KineticBlockEntity implements BlockEntitySubLevelActor {
    private UUID identity = UUID.randomUUID();
    private BlockPos reference;
    private UUID host;
    private Direction direction;
    private BlockPos rail;
    private boolean locked;
    private double lockedOffset;
    private double automaticLockOffset = Double.NaN;
    private double offset;
    private long revision = Long.MIN_VALUE;
    private GuidewayTopology.Segment section;
    private boolean closedLow, closedHigh;
    private double lowEdge, highEdge;
    private GuidewayBlockEntity railEntity;
    private ConstraintSpec appliedSpec;
    private ConstraintConfiguration appliedConfig;
    private BodyId drivenBody;
    private long brakeUntil;
    private double brakePosition;
    private ConstraintKey constraintKey;
    private BlockPos appliedReference;
    private Direction appliedDirection;
    private double appliedMin, appliedMax, appliedLock;
    private double lastTarget = Double.NaN, lastMass, lastSpeed = Double.NaN;
    private double progressOffset, holdPosition;
    private long progressTick, retryTick;

    public GuidewaySliderEntity(BlockPos pos, BlockState state) { super(Guideways.SLIDER_ENTITY.get(), pos, state); }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = getBlockState().getValue(GuidewaySliderBlock.HEAD_SHAFT)
            ? (float) BlockStressValues.getImpact(AllBlocks.GANTRY_CARRIAGE.get()) : 0;
        return lastStressApplied;
    }

    static void assemble(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        GuidewayTopology.Segment section = GuidewayTopology.segment(level, pos, state);
        if (!section.complete()) { GuidewayTopology.message(player, "unloaded"); return; }
        if (GuidewayTopology.lockWouldOverlap(level, pos)) { GuidewayTopology.message(player, "occupied"); return; }
        BodyId railBody = SynaxisPhysics.bodyLookup().bodyOrGroundAt(level, pos);
        Set<BlockPos> blocks = gatherLoad(level, pos, section, railBody, player);
        if (blocks == null) { GuidewayTopology.message(player, "assemble_failed"); return; }
        GuidewayTopology.beforeMove(level, pos, pos);
        boolean moved = false;
        try {
            BlockState slider = Guideways.SLIDER.get().defaultBlockState().setValue(GuidewaySliderBlock.FACING, section.forward()).setValue(ROLL, state.getValue(ROLL))
                .setValue(GuidewaySliderBlock.HEAD_SHAFT, state.getValue(SLIDER) == SHAFT_SLIDER);
            if (level.setBlock(pos, slider, Block.UPDATE_CLIENTS)
                    && GuidewayTopology.blockEntity(level, pos) instanceof GuidewaySliderEntity entity) {
                entity.reference = pos.immutable();
                entity.rail = pos.immutable();
                entity.host = railBody.id();
                entity.direction = section.forward();
                entity.setChanged();
                moved = SynaxisPhysics.assembly().assemble(level,
                    AssemblyRequest.of(pos, blocks)).isPresent();
            }
        } finally {
            BlockState restored = moved ? state.setValue(SLIDER, EMPTY) : state;
            level.setBlock(pos, refresh(restored, level, pos), Block.UPDATE_ALL);
            GuidewayTopology.endTransfer(level, pos);
        }
        if (!moved) GuidewayTopology.message(player, "assemble_failed");
    }

    private static Set<BlockPos> gatherLoad(ServerLevel level, BlockPos pos, GuidewayTopology.Segment section,
            BodyId host, Player player) {
        Set<BlockPos> result = new LinkedHashSet<>();
        Map<SectionPos, List<SuperGlueEntity>> glue = new HashMap<>();
        Direction top = GuidewayShapes.top(section.forward(), level.getBlockState(pos).getValue(ROLL));
        ArrayDeque<BlockPos> work = new ArrayDeque<>();
        result.add(pos.immutable());
        work.add(pos.immutable());
        int max = AssemblyGatherOptions.defaults().maxBlocks();
        while (!work.isEmpty()) {
            BlockPos from = work.removeFirst();
            for (Direction side : Direction.values()) {
                BlockPos next = from.relative(side);
                if (section.contains(next) || result.contains(next) || !GuidewayTopology.loaded(level, next)) continue;
                BlockState nextState = level.getBlockState(next);
                if (nextState.isAir()) continue;
                boolean onTop = from.equals(pos) && side == top;
                if (!onTop) {
                    var nearby = glue.computeIfAbsent(SectionPos.of(from), key -> level.getEntitiesOfClass(
                        SuperGlueEntity.class, new AABB(key.origin()).expandTowards(15, 15, 15).inflate(17)));
                    if (nearby.stream().noneMatch(entity -> entity.contains(from) && entity.contains(next))) continue;
                }
                if (!SynaxisPhysics.bodyLookup().bodyOrGroundAt(level, next).equals(host)
                        || !BlockMovementChecks.isMovementNecessary(nextState, level, next)) continue;
                if (!BlockMovementChecks.isMovementAllowed(nextState, level, next)) return null;
                if (nextState.is(Guideways.SLIDER.get()) || !level.mayInteract(player, next) || result.size() >= max)
                    return null;
                result.add(next);
                work.addLast(next);
            }
        }
        return result;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server && reference != null) GuidewayTopology.track(server, this);
    }

    BlockPos hostPosition() { return rail; }

    boolean overlaps(BlockPos pos) {
        if (reference == null || rail == null) return false;
        int along = GuidewayTopology.along(reference, pos, direction);
        return reference.relative(direction, along).equals(pos) && Math.abs(offset - along) < .5 + GuidewayShapes.HALF_SLIDER;
    }

    boolean crosses(BlockPos pos, Direction side) {
        if (reference == null || direction.getAxis() != side.getAxis()) return false;
        int along = GuidewayTopology.along(reference, pos, direction);
        return reference.relative(direction, along).equals(pos)
            && Math.abs(offset - (along + (direction == side ? .5 : -.5))) < GuidewayShapes.HALF_SLIDER + GuidewayShapes.STOP_DEPTH;
    }

    void hostMoved(BlockPos oldPos, ServerLevel newLevel, BlockPos newPos) {
        if (!oldPos.equals(rail) || reference == null) return;
        reference = reference.offset(newPos.subtract(oldPos));
        rail = newPos.immutable();
        host = SynaxisPhysics.bodyLookup().bodyOrGroundAt(newLevel, newPos).id();
        revision = Long.MIN_VALUE;
        section = null;
        setChanged();
    }

    void toggleLock() {
        if (reference == null) return;
        locked = !locked;
        lockedOffset = offset;
        setChanged();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || reference == null) return;
        if (!(Sable.HELPER.getContaining(this) instanceof ServerSubLevel body) || host.equals(body.getUniqueId())) {
            detach(server);
            return;
        }
        BodyId self = new BodyId(server.dimension(), body.getUniqueId());
        BodyId parent = new BodyId(server.dimension(), host);
        Vec3 local = body.logicalPose().transformPosition(Vec3.atCenterOf(worldPosition));
        if (!parent.isGround()) {
            var container = SubLevelContainer.getContainer(server);
            var hostBody = container == null ? null : container.getSubLevel(host);
            if (hostBody == null) { suspendDrive(server); return; }
            local = hostBody.logicalPose().transformPositionInverse(local);
        }
        offset = (local.get(direction.getAxis()) - reference.get(direction.getAxis()) - .5)
            * direction.getAxisDirection().getStep();
        if (!Double.isFinite(offset)) { detach(server); return; }

        BlockPos cell = reference.relative(direction, Mth.floor(offset + .5));
        if (!GuidewayTopology.loaded(server, cell)) { suspendDrive(server); return; }
        long topologyRevision = GuidewayTopology.revision(server);
        GuidewayTopology.Segment previous = section;
        if (previous == null || revision != topologyRevision) {
            if (rail != null && !GuidewayTopology.loaded(server, rail)) { suspendDrive(server); return; }
            if (validRail(server, cell, parent) && (previous == null || previous.contains(cell))) {
                section = GuidewayTopology.segment(server, cell, server.getBlockState(cell));
            } else if (rail != null && validRail(server, rail, parent)) {
                section = GuidewayTopology.segment(server, rail, server.getBlockState(rail));
            } else {
                detach(server);
                return;
            }
            closedLow = closed(server.getBlockState(section.first()), direction.getOpposite());
            closedHigh = closed(server.getBlockState(section.last()), direction);
            lowEdge = GuidewayTopology.along(reference, section.first(), direction) - .5;
            highEdge = GuidewayTopology.along(reference, section.last(), direction) + .5;
            railEntity = null;
            revision = topologyRevision;
        }
        if (!section.contains(cell)) {
            boolean beyondEnd = GuidewayTopology.along(section.first(), cell, direction) >= section.cells().size();
            BlockPos end = beyondEnd ? section.last() : section.first();
            Direction side = beyondEnd ? direction : direction.getOpposite();
            double edge = GuidewayTopology.along(reference, end, direction) + (beyondEnd ? .5 : -.5);
            if (!validRail(server, end, parent) || closed(server.getBlockState(end), side)
                    || Math.abs(offset - edge) >= GuidewayShapes.HALF_SLIDER) {
                detach(server);
                return;
            }
            cell = end;
        }
        boolean movedCell = !cell.equals(rail);
        if (movedCell || railEntity == null || railEntity.isRemoved()) {
            if (!validRail(server, cell, parent)) { detach(server); return; }
            var previousRail = railEntity;
            railEntity = GuidewayTopology.blockEntity(server, cell) instanceof GuidewayBlockEntity track ? track : null;
            if (movedCell) {
                if (previousRail == null || railEntity == null || rail.distManhattan(cell) != 1
                        || previousRail.getBlockState().getValue(SHAFT) != railEntity.getBlockState().getValue(SHAFT))
                    GuidewayTopology.occupancyChanged(server);
                rail = cell;
                setChanged();
            }
        }
        if (!section.complete()) { revision = Long.MIN_VALUE; suspendDrive(server); return; }
        BlockState state = railEntity == null ? server.getBlockState(cell) : railEntity.getBlockState();
        double half = GuidewayShapes.HALF_SLIDER;
        double min = lowEdge + (closedLow ? half + GuidewayShapes.STOP_DEPTH : -half - 1);
        double max = highEdge - (closedHigh ? half + GuidewayShapes.STOP_DEPTH : -half - 1);
        if (closedLow && offset < min - .125 || closedHigh && offset > max + .125
                || !closedLow && offset <= lowEdge - half || !closedHigh && offset >= highEdge + half) {
            detach(server);
            return;
        }
        int[] stops = obstructions(server);
        int nextStop = java.util.Arrays.binarySearch(stops, Mth.ceil(offset));
        if (nextStop < 0) nextStop = -nextStop - 1;
        if (nextStop > 0) min = Math.max(min, stops[nextStop - 1] + 2 * half);
        if (nextStop < stops.length) max = Math.min(max, stops[nextStop] - 2 * half);
        if (min > max || offset < min - .125 || offset > max + .125) { detach(server); return; }

        ConstraintKey key = key(server);
        var constraints = SynaxisPhysics.constraints();
        boolean powered = !locked && state.getValue(SHAFT);
        double speed = 0;
        if (powered) {
            float rpm = (railEntity == null ? 0 : railEntity.getSpeed())
                + (getBlockState().getValue(GuidewaySliderBlock.HEAD_SHAFT) ? getSpeed() : 0);
            speed = GuidewayDriveInputs.targetSpeed(server, cell,
                20 * Mth.clamp(-KineticBlockEntity.convertToLinear(rpm), -.49f, .49f)
                    * direction.getAxisDirection().getStep());
        }
        boolean automaticLock = powered && speed == 0;
        if (automaticLock != Double.isFinite(automaticLockOffset)) {
            automaticLockOffset = automaticLock ? offset : Double.NaN;
            setChanged();
        }
        boolean fixed = locked || automaticLock;
        double lockAt = fixed ? Mth.clamp(locked ? lockedOffset : automaticLockOffset, min, max) : 0;
        boolean limitsChanged = appliedMin != min || appliedMax != max;
        boolean rebuild = appliedSpec == null || !parent.equals(appliedSpec.bodyA()) || !self.equals(appliedSpec.bodyB())
            || !reference.equals(appliedReference) || appliedDirection != direction
            || fixed != (appliedSpec instanceof FixedConstraintSpec) || lockAt != appliedLock
            || (!powered && drivenBody != null);
        if (rebuild || limitsChanged) {
            var configuration = ConstraintConfiguration.builder().contactsEnabled(false);
            if (!fixed) configuration.genericLimit(ConstraintAxis.LINEAR_X, min, max);
            appliedConfig = configuration.build();
            appliedMin = min;
            appliedMax = max;
            if (rebuild) {
                resetDrive();
                Vector3d anchor = center(reference), part = center(worldPosition), axis = axis(direction);
                if (fixed) {
                    appliedSpec = new FixedConstraintSpec(parent, self, anchor.fma(lockAt, axis), part, new Quaterniond());
                } else {
                    Quaterniond frame = new Quaterniond().rotationTo(new Vector3d(1, 0, 0), axis);
                    appliedSpec = GenericConstraintSpecs.singleLinearX(parent, self, anchor, part, frame, frame);
                }
                appliedReference = reference;
                appliedDirection = direction;
                appliedLock = lockAt;
                constraints.command(key, new ClearDesiredConstraintCommand());
                constraints.replace(key, appliedSpec, appliedConfig);
            } else {
                constraints.configure(key, appliedConfig);
            }
            SynaxisPhysics.runtime().wakeUp(self);
        }
        if (!powered || fixed) return;
        long tick = server.getGameTime();
        if (drivenBody == null) {
            brakeUntil = tick + 4;
            brakePosition = offset;
            drivenBody = self;
        }
        boolean changed = speed != lastSpeed || limitsChanged;
        if (changed) {
            lastSpeed = speed;
            holdPosition = offset;
            progressTick = tick;
            progressOffset = offset;
            retryTick = 0;
        }
        boolean retrying = retryTick != 0 && tick >= retryTick;
        double target;
        if (tick < brakeUntil) {
            target = brakePosition;
        } else {
            double lead = speed * (50.0 / 1200 + .025);
            double end = speed > 0 ? max : min;
            if (Math.abs(end - offset) <= Math.abs(lead)) {
                target = end;
                retryTick = 0;
                progressTick = tick;
                progressOffset = offset;
            } else if (tick < retryTick) {
                target = holdPosition;
            } else {
                if (retryTick != 0 || Math.abs(offset - progressOffset) > Math.min(.005, Math.abs(speed) * .05)) {
                    retryTick = 0;
                    progressTick = tick;
                    progressOffset = offset;
                }
                target = offset + lead;
                if (tick - progressTick >= 10) {
                    holdPosition = target = offset;
                    retryTick = tick + 20;
                }
            }
        }
        target = Mth.clamp(target, min, max);
        double mass = Math.max(1, body.getMassTracker().getMass());
        if (!changed && mass == lastMass && Math.abs(target - lastTarget) < 1e-7) return;
        var result = constraints.command(key, new GenericMotorCommand(ConstraintAxis.LINEAR_X,
            target, 1200 * mass, 50 * mass, true, 120 * mass));
        switch (result) {
            case APPLIED, QUEUED, STORED_DESIRED -> {
                if (changed || retrying || tick == brakeUntil || Double.isNaN(lastTarget))
                    SynaxisPhysics.runtime().wakeUp(self);
                lastTarget = target;
                lastMass = mass;
            }
            default -> lastTarget = Double.NaN;
        }
    }

    private boolean validRail(ServerLevel level, BlockPos pos, BodyId parent) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof GuidewayBlock && state.getValue(FACING) == direction
            && SynaxisPhysics.bodyLookup().bodyOrGroundAt(level, pos).equals(parent);
    }

    private GuidewayTopology.Segment obstacleSection;
    private int[] obstacleSlots = new int[0];

    private int[] obstructions(ServerLevel level) {
        if (obstacleSection != section) {
            obstacleSection = section;
            obstacleSlots = section.cells().stream()
                .filter(pos -> level.getBlockState(pos).getValue(SLIDER) != EMPTY)
                .mapToInt(pos -> GuidewayTopology.along(reference, pos, direction)).toArray();
        }
        return obstacleSlots;
    }

    private void suspendDrive(ServerLevel level) {
        if (drivenBody == null) return;
        resetDrive();
        var access = SynaxisPhysics.constraints();
        ConstraintKey key = key(level);
        access.command(key, new ClearDesiredConstraintCommand());
        if (appliedSpec != null) access.replace(key, appliedSpec, appliedConfig);
    }

    private void resetDrive() {
        drivenBody = null;
        lastTarget = Double.NaN;
        lastSpeed = Double.NaN;
        retryTick = 0;
    }

    private void detach(ServerLevel level) {
        resetDrive();
        SynaxisPhysics.constraints().remove(key(level));
        GuidewayTopology.forget(level, this);
        reference = rail = null;
        section = null;
        setChanged();
    }

    private ConstraintKey key(ServerLevel level) {
        if (constraintKey == null)
            constraintKey = new ConstraintKey(new SystemConstraintOwner(level.dimension(), CreatePowertrain.path("guideway"),
                CreatePowertrain.path(identity.toString())), CreatePowertrain.path("linear"));
        return constraintKey;
    }

    private static Vector3d center(BlockPos pos) { return new Vector3d(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5); }
    private static Vector3d axis(Direction facing) { return new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ()); }

    @Override
    public void invalidate() {
        resetDrive();
        if (level instanceof ServerLevel server) GuidewayTopology.forget(server, this);
        super.invalidate();
    }

    @Override
    public void destroy() {
        if (level instanceof ServerLevel server && reference != null) detach(server);
        super.destroy();
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double step) {}

    @Override
    public Iterable<SubLevel> sable$getConnectionDependencies() {
        return reference != null && host != null && !host.equals(BodyId.GROUND_UUID)
            ? SableStructureCallbacks.connectionDependencies(level, host) : List.of();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putUUID("GuidewaySliderId", identity);
        if (reference == null) return;
        tag.putLong("GuidewayReference", reference.asLong());
        tag.putLong("GuidewayRail", rail.asLong());
        tag.putUUID("GuidewayHost", host);
        tag.putInt("GuidewayDirection", direction.ordinal());
        tag.putBoolean("GuidewayLocked", locked);
        tag.putDouble("GuidewayLockedOffset", lockedOffset);
        if (Double.isFinite(automaticLockOffset)) tag.putDouble("GuidewayAutoLockOffset", automaticLockOffset);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.hasUUID("GuidewaySliderId")) identity = tag.getUUID("GuidewaySliderId");
        if (!tag.contains("GuidewayReference") || !tag.hasUUID("GuidewayHost")) { reference = rail = null; return; }
        reference = BlockPos.of(tag.getLong("GuidewayReference"));
        rail = BlockPos.of(tag.getLong("GuidewayRail"));
        host = tag.getUUID("GuidewayHost");
        direction = Direction.from3DDataValue(tag.getInt("GuidewayDirection"));
        locked = tag.getBoolean("GuidewayLocked");
        lockedOffset = tag.getDouble("GuidewayLockedOffset");
        automaticLockOffset = tag.contains("GuidewayAutoLockOffset") ? tag.getDouble("GuidewayAutoLockOffset") : Double.NaN;
    }
}
