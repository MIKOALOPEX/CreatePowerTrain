package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.IControlContraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity.ContraptionRotationState;
import com.mikoalopex.createpowertrain.CreatePowertrain;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * Create contraption entity for the controller. It shares one quaternion with
 * rendering, actor motion and the collision rotation state, and replaces the
 * native axis-aligned bounding box with the rotated extent.
 */
public final class ContraptionControllerEntity extends ControlledContraptionEntity {
	private static final String CONTROLLER_TAG = "ControllerBlockPosition";
	private static final String ANCHOR_TAG = "ControllerAssemblyAnchor";
	private static final String FACING_TAG = "ControllerFacing";
	private static final String YAW_TAG = "ControllerYaw";
	private static final String PITCH_TAG = "ControllerPitch";

	private BlockPos assemblyAnchor = BlockPos.ZERO;
	private Direction facing = Direction.UP;
	private double yaw;
	private double pitch;
	private double previousYaw;
	private double previousPitch;
	private double lastTickYaw;
	private double lastTickPitch;
	private boolean poseInitialized;
	private boolean captureInitialized;
	private RotationCache currentRotation;
	private RotationCache interpolatedRotation;
	private AABB rotatedBounds;
	private AABB boundsSource;
	private ControllerOrientation.Rotation boundsRotation;

	public ContraptionControllerEntity(EntityType<?> type, Level level) {
		super(type, level);
		noCulling = true;
	}

	public static ContraptionControllerEntity create(Level level, IControlContraption controller,
			Contraption contraption, Direction facing) {
		ContraptionControllerEntity entity = new ContraptionControllerEntity(
			CreatePowertrain.CONTROLLER_CONTRAPTION.get(), level);
		entity.controllerPos = controller.getBlockPosition().immutable();
		entity.assemblyAnchor = contraption.anchor.immutable();
		entity.facing = facing == null ? Direction.UP : facing;
		entity.setContraption(contraption);
		entity.setPos(entity.assemblyAnchor.getX(), entity.assemblyAnchor.getY(), entity.assemblyAnchor.getZ());
		entity.setRotationAxis(entity.facing.getAxis());
		return entity;
	}

	public void rollbackAssembly() {
		if (level() instanceof ServerLevel && getContraption() != null) {
			if (isRemoved())
				unsetRemoved();
			setPose(facing, 0.0, 0.0);
			contraptionInitialize();
			disassemble();
		}
	}

	public void initializeCapturedContraption() {
		if (captureInitialized)
			return;
		captureInitialized = true;
		Direction savedFacing = facing;
		double savedYaw = yaw;
		double savedPitch = pitch;
		setPose(facing, 0.0, 0.0);
		contraptionInitialize();
		setPose(savedFacing, savedYaw, savedPitch);
		previousYaw = lastTickYaw = yaw;
		previousPitch = lastTickPitch = pitch;
		prevAngle = angle;
	}

	public void setPose(Direction nextFacing, double nextYaw, double nextPitch) {
		Direction safeFacing = nextFacing == null ? Direction.UP : nextFacing;
		double safeYaw = ControllerMotion.wrapDegrees(nextYaw);
		double safePitch = ControllerMotion.wrapDegrees(nextPitch);
		boolean changed = facing != safeFacing || yaw != safeYaw || pitch != safePitch;
		boolean wasInitialized = poseInitialized;
		facing = safeFacing;
		yaw = safeYaw;
		pitch = safePitch;
		angle = (float) safeYaw;
		if (!poseInitialized) {
			previousYaw = lastTickYaw = yaw;
			previousPitch = lastTickPitch = pitch;
			prevAngle = angle;
			poseInitialized = true;
		}
		if (changed || !wasInitialized) {
			invalidateBounds();
			if (getContraption() != null)
				updateRotatedBounds(getX(), getY(), getZ());
		}
	}

	public Direction facing() {
		return facing;
	}

	public double yawDegrees() {
		return yaw;
	}

	public double pitchDegrees() {
		return pitch;
	}

	public double yawDegrees(float partialTicks) {
		return interpolate(previousYaw, yaw, partialTicks);
	}

	public double pitchDegrees(float partialTicks) {
		return interpolate(previousPitch, pitch, partialTicks);
	}

	@Override
	protected void tickContraption() {
		beginPoseTick();
		if (getContraption() == null) {
			finishPoseTick();
			return;
		}
		// Supply the wrapped yaw delta; Create owns actors, attachment and removal.
		prevAngle = angle - (float) ControllerMotion.shortestDelta(lastTickYaw, yaw);
		super.tickContraption();
		finishPoseTick();
	}

	public void applyControllerPose(ContraptionControllerBlockEntity controller) {
		setPose(controller.facing(), controller.pose().yaw(), controller.pose().pitch());
		Vec3 shift = controller.anchorTranslation(yaw, pitch);
		setPos(assemblyAnchor.getX() + shift.x, assemblyAnchor.getY() + shift.y,
			assemblyAnchor.getZ() + shift.z);
	}

	void beginPoseTick() {
		// Snapshot the current pose, like Create snapshots angle into prevAngle.
		previousYaw = yaw;
		previousPitch = pitch;
	}

	void finishPoseTick() {
		angleDelta = (float) ControllerMotion.shortestDelta(lastTickYaw, yaw);
		lastTickYaw = yaw;
		lastTickPitch = pitch;
		prevAngle = angle;
	}

	float angleDeltaForTest() {
		return angleDelta;
	}

	@Override
	public float getAngle(float partialTicks) {
		return (float) yawDegrees(partialTicks);
	}

	public double getPitch(float partialTicks) {
		return pitchDegrees(partialTicks);
	}

	@Override
	public Vec3 applyRotation(Vec3 position, float partialTicks) {
		// AbstractContraptionEntity.toGlobalVector/toLocalVector already remove and
		// restore the 0.5 rotation offset around this call.
		Vector3d rotated = rotation(partialTicks).apply(new Vector3d(position.x, position.y, position.z));
		return new Vec3(rotated.x, rotated.y, rotated.z);
	}

	@Override
	public Vec3 reverseRotation(Vec3 position, float partialTicks) {
		Vector3d rotated = rotation(partialTicks).reverse(new Vector3d(position.x, position.y, position.z));
		return new Vec3(rotated.x, rotated.y, rotated.z);
	}

	@Override
	public ContraptionRotationState getRotationState() {
		ControllerOrientation.Rotation rotation = rotation(1.0F);
		Vector3d euler = rotation.eulerZYX();
		double upY = rotation.yy() - 1.0;
		boolean vertical = rotation.xy() * rotation.xy() + upY * upY + rotation.zy() * rotation.zy() > 1.0E-16;
		ContraptionRotationState state = new ContraptionRotationState() {
			@Override
			public boolean hasVerticalRotation() {
				return vertical;
			}
		};
		state.xRotation = (float) euler.x;
		state.yRotation = (float) euler.y;
		state.zRotation = (float) euler.z;
		return state;
	}

	@Override
	public void applyLocalTransforms(PoseStack poseStack, float partialTicks) {
		TransformStack.of(poseStack).nudge(getId());
		TransformStack.of(poseStack).center();
		poseStack.mulPose(new Quaternionf(rotation(partialTicks).quaternion()));
		TransformStack.of(poseStack).uncenter();
	}

	@Override
	public void setPos(double x, double y, double z) {
		super.setPos(x, y, z);
		updateRotatedBounds(x, y, z);
	}

	// Updating orientation must not reposition passengers with the previous anchor.
	private void updateRotatedBounds(double x, double y, double z) {
		Contraption contraption = getContraption();
		if (contraption == null || contraption.bounds == null)
			return;
		AABB source = contraption.bounds;
		ControllerOrientation.Rotation rotation = rotation(1.0F);
		if (rotatedBounds != null && boundsSource == source && boundsRotation == rotation) {
			setBoundingBox(rotatedBounds.move(x, y, z));
			return;
		}
		ControllerOrientation.Bounds bounds = rotation.bounds(
			new Vector3d(source.minX - 0.5, source.minY - 0.5, source.minZ - 0.5),
			new Vector3d(source.maxX - 0.5, source.maxY - 0.5, source.maxZ - 0.5));
		rotatedBounds = new AABB(
			bounds.min().x + 0.5, bounds.min().y + 0.5, bounds.min().z + 0.5,
			bounds.max().x + 0.5, bounds.max().y + 0.5, bounds.max().z + 0.5);
		boundsSource = source;
		boundsRotation = rotation;
		setBoundingBox(rotatedBounds.move(x, y, z));
	}

	@Override
	protected StructureTransform makeStructureTransform() {
		// Create's transform is single-axis; restoring at the assembly anchor is exact
		// for the original block positions and orientations.
		return new StructureTransform(assemblyAnchor, 0.0F, 0.0F, 0.0F);
	}

	@Override
	protected float getStalledAngle() {
		return (float) yaw;
	}

	@Override
	protected void handleStallInformation(double x, double y, double z, float angle) {
		this.angle = this.prevAngle = angle;
		yaw = previousYaw = lastTickYaw = ControllerMotion.wrapDegrees(angle);
		previousPitch = lastTickPitch = pitch;
		poseInitialized = true;
		invalidateBounds();
		setPos(x, y, z);
	}

	@Override
	protected void writeAdditional(CompoundTag tag, Provider registries, boolean spawnPacket) {
		super.writeAdditional(tag, registries, spawnPacket);
		tag.putLong(ANCHOR_TAG, assemblyAnchor.asLong());
		if (controllerPos != null)
			tag.putLong(CONTROLLER_TAG, controllerPos.asLong());
		tag.putInt(FACING_TAG, facing.get3DDataValue());
		tag.putDouble(YAW_TAG, yaw);
		tag.putDouble(PITCH_TAG, pitch);
	}

	@Override
	protected void readAdditional(CompoundTag tag, boolean spawnPacket) {
		super.readAdditional(tag, spawnPacket);
		captureInitialized = true;
		assemblyAnchor = tag.contains(ANCHOR_TAG) ? BlockPos.of(tag.getLong(ANCHOR_TAG))
			: getContraption() != null ? getContraption().anchor.immutable() : blockPosition();
		facing = tag.contains(FACING_TAG) ? Direction.from3DDataValue(tag.getInt(FACING_TAG)) : Direction.UP;
		// The controller is fixed while this entity can translate between tracking updates.
		// Resolve legacy saves from the original bearing anchor, not the moving position.
		controllerPos = tag.contains(CONTROLLER_TAG) ? BlockPos.of(tag.getLong(CONTROLLER_TAG))
			: assemblyAnchor.relative(facing.getOpposite());
		poseInitialized = false;
		setPose(facing, tag.getDouble(YAW_TAG), tag.getDouble(PITCH_TAG));
		previousYaw = lastTickYaw = yaw;
		previousPitch = lastTickPitch = pitch;
		prevAngle = angle;
		invalidateBounds();
	}

	private ControllerOrientation.Rotation rotation(float partialTicks) {
		double renderYaw = yawDegrees(partialTicks);
		double renderPitch = pitchDegrees(partialTicks);
		if (partialTicks == 1.0F) {
			if (currentRotation == null || !currentRotation.matches(facing, yaw, pitch))
				currentRotation = new RotationCache(facing, yaw, pitch);
			return currentRotation.rotation;
		}
		if (interpolatedRotation == null || !interpolatedRotation.matches(facing, renderYaw, renderPitch))
			interpolatedRotation = new RotationCache(facing, renderYaw, renderPitch);
		return interpolatedRotation.rotation;
	}

	private void invalidateBounds() {
		rotatedBounds = null;
		boundsSource = null;
		boundsRotation = null;
	}

	private static double interpolate(double previous, double current, float partialTicks) {
		double delta = ControllerMotion.shortestDelta(previous, current);
		return previous + partialTicks * delta;
	}

	private record RotationCache(Direction facing, double yaw, double pitch, ControllerOrientation.Rotation rotation) {
		private RotationCache(Direction facing, double yaw, double pitch) {
			this(facing, yaw, pitch, ControllerOrientation.worldRotation(facing, yaw, pitch));
		}

		private boolean matches(Direction facing, double yaw, double pitch) {
			return this.facing == facing && this.yaw == yaw && this.pitch == pitch;
		}
	}
}
