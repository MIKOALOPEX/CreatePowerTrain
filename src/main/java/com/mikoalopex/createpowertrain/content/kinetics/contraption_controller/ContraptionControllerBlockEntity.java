package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.IControlContraption;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.verr1.synaxis.foundation.blockentity.NetworkBlockEntityAccess;
import com.verr1.synaxis.foundation.blockentity.NetworkBlockEntitySupport;
import com.verr1.synaxis.foundation.command.CommandKey;
import com.verr1.synaxis.foundation.command.CommandRegistry;
import com.verr1.synaxis.foundation.permission.PermissionPolicy;
import com.verr1.synaxis.foundation.state.StateKey;
import com.verr1.synaxis.foundation.state.SyncTarget;
import com.verr1.synaxis.foundation.state.SynaxisCodecs;
import com.verr1.synaxis.foundation.ui.SynaxisUiText;
import com.verr1.synaxis.foundation.ui.UiSchema;
import com.verr1.synaxis.foundation.ui.Unit;

/**
 * Stress-driven two-axis controller block entity. The block entity owns the
 * authoritative configuration and predicted pose; the contraption entity only
 * owns the moving structure and its persisted pose.
 */
public final class ContraptionControllerBlockEntity extends KineticBlockEntity
		implements ControllerAccess, IControlContraption, NetworkBlockEntityAccess {
	private static final String CONTRAPTION_ID_TAG = "ControllerContraption";
	private static final String CREATIVE_RPM_TAG = "ControllerCreativeRpm";

	public static final StateKey<Double> YAW_TARGET = numberKey("yaw_target", 0.0);
	public static final StateKey<Double> PITCH_TARGET = numberKey("pitch_target", 0.0);
	public static final StateKey<Boolean> YAW_ANGLE_MODE = boolKey("yaw_angle_mode", true);
	public static final StateKey<Boolean> PITCH_ANGLE_MODE = boolKey("pitch_angle_mode", true);
	public static final StateKey<ControllerMotionMode> YAW_MOTION_MODE = motionKey("yaw_motion_mode");
	public static final StateKey<ControllerMotionMode> PITCH_MOTION_MODE = motionKey("pitch_motion_mode");
	public static final StateKey<Double> YAW_SMOOTHING = numberKey("yaw_smoothing", 0.0);
	public static final StateKey<Double> PITCH_SMOOTHING = numberKey("pitch_smoothing", 0.0);
	public static final StateKey<Boolean> YAW_LOCKED = boolKey("yaw_locked", false);
	public static final StateKey<Boolean> PITCH_LOCKED = boolKey("pitch_locked", false);
	public static final StateKey<Double> CURRENT_YAW = numberKey("current_yaw", 0.0);
	public static final StateKey<Double> CURRENT_PITCH = numberKey("current_pitch", 0.0);
	public static final StateKey<Double> CURRENT_YAW_SPEED = numberKey("current_yaw_speed", 0.0);
	public static final StateKey<Double> CURRENT_PITCH_SPEED = numberKey("current_pitch_speed", 0.0);
	public static final StateKey<Boolean> ASSEMBLED = boolKey("assembled", false);
	public static final StateKey<Boolean> CONNECTED = boolKey("connected", false);
	public static final StateKey<Boolean> POWERED = boolKey("powered", false);
	public static final StateKey<Boolean> CREATIVE = boolKey("creative", false);
	public static final StateKey<Double> INPUT_RPM = numberKey("input_rpm", 0.0);
	public static final StateKey<Double> STRESS_IMPACT = numberKey("stress_impact", 0.0);

	public static final CommandKey<Double> SET_YAW_TARGET = command("set_yaw_target", YAW_TARGET);
	public static final CommandKey<Double> SET_PITCH_TARGET = command("set_pitch_target", PITCH_TARGET);
	public static final CommandKey<Boolean> SET_YAW_ANGLE_MODE = command("set_yaw_angle_mode", YAW_ANGLE_MODE);
	public static final CommandKey<Boolean> SET_PITCH_ANGLE_MODE = command("set_pitch_angle_mode", PITCH_ANGLE_MODE);
	public static final CommandKey<ControllerMotionMode> SET_YAW_MOTION_MODE = command("set_yaw_motion_mode", YAW_MOTION_MODE);
	public static final CommandKey<ControllerMotionMode> SET_PITCH_MOTION_MODE = command("set_pitch_motion_mode", PITCH_MOTION_MODE);
	public static final CommandKey<Double> SET_YAW_SMOOTHING = command("set_yaw_smoothing", YAW_SMOOTHING);
	public static final CommandKey<Double> SET_PITCH_SMOOTHING = command("set_pitch_smoothing", PITCH_SMOOTHING);
	public static final CommandKey<Boolean> SET_YAW_LOCKED = command("set_yaw_locked", YAW_LOCKED);
	public static final CommandKey<Boolean> SET_PITCH_LOCKED = command("set_pitch_locked", PITCH_LOCKED);
	public static final CommandKey<Unit> ASSEMBLE_ACTION = CommandKey.of(CreatePowertrain.path("contraption_controller/assemble"), SynaxisCodecs.UNIT);
	public static final CommandKey<Unit> DISASSEMBLE_ACTION = CommandKey.of(CreatePowertrain.path("contraption_controller/disassemble"), SynaxisCodecs.UNIT);

	private static StateKey<Double> numberKey(String path, double fallback) {
		return StateKey.doubleKey(CreatePowertrain.path("contraption_controller/" + path), fallback);
	}

	private static StateKey<Boolean> boolKey(String path, boolean fallback) {
		return StateKey.bool(CreatePowertrain.path("contraption_controller/" + path), fallback);
	}

	private static StateKey<ControllerMotionMode> motionKey(String path) {
		return StateKey.codec(CreatePowertrain.path("contraption_controller/" + path),
			Codec.STRING.comapFlatMap(value -> {
				try {
					return DataResult.success(ControllerMotionMode.valueOf(value));
				} catch (IllegalArgumentException exception) {
					return DataResult.error(() -> "Unknown controller motion mode: " + value);
				}
			}, ControllerMotionMode::name), ControllerMotionMode.CONSTANT);
	}

	private static <T> CommandKey<T> command(String path, StateKey<T> key) {
		return CommandKey.fromState(CreatePowertrain.path("contraption_controller/" + path), key);
	}

	private final double[] anchorOffsets = new double[6];
	private static final String[] OFFSET_NAMES={"self_offset_x","self_offset_y","self_offset_z","yaw_offset_x","yaw_offset_y","yaw_offset_z"};
	private static final java.util.List<StateKey<Double>> OFFSET_KEYS=java.util.Arrays.stream(OFFSET_NAMES).map(n -> numberKey(n,0)).toList();
	private static final java.util.List<CommandKey<Double>> OFFSET_COMMANDS=java.util.stream.IntStream.range(0,OFFSET_NAMES.length).mapToObj(i -> command("set_"+OFFSET_NAMES[i], OFFSET_KEYS.get(i))).toList();
	/**
	 * World-space offset of the moving head. Only an assembled structure has an
	 * anchor to offset, so the unassembled head stays at its neutral origin while
	 * an assembled one re-reads the live configuration on every call.
	 */
	public Vec3 anchorTranslation(double yaw, double pitch) {
		if (!isAssembled())
			return Vec3.ZERO;
		var displacement = ControllerOrientation.anchorDisplacement(facing(), yaw, pitch,
			new org.joml.Vector3d(anchorOffsets[0], anchorOffsets[1], anchorOffsets[2]),
			new org.joml.Vector3d(anchorOffsets[3], anchorOffsets[4], anchorOffsets[5]),
			new org.joml.Vector3d());
		return new Vec3(displacement.x, displacement.y, displacement.z);
	}

	/**
	 * The configured offsets only gate the assembled bellows boot; while
	 * unassembled there is nothing for them to distort.
	 */
	public boolean offsetsWithinBellowsRange(int limit) {
		if (limit <= 0)
			return false;
		if (!isAssembled())
			return true;
		for (double offset : anchorOffsets)
			if (Math.abs(offset) > limit)
				return false;
		return true;
	}

	private ControllerSettings settings = ControllerSettings.DEFAULT;
	private ControllerMotion.Pose pose = ControllerMotion.Pose.ZERO;
	private ControllerMotion.Pose previousPose = ControllerMotion.Pose.ZERO;
	private ControllerMotion.Pose receivedPose = ControllerMotion.Pose.ZERO;
	private double clientYawDiff, clientPitchDiff;
	private ControllerMotion.Pose lastPublishedPose;
	private ControllerMotion.AxisSpeed lastPublishedSpeed;
	private Boolean lastPublishedAssembled;
	private Boolean lastPublishedConnected;
	private Boolean lastPublishedPowered;
	private Boolean lastPublishedCreative;
	private double lastPublishedInputRpm = Double.NaN;
	private double lastPublishedStress = Double.NaN;
	@Nullable
	private UUID contraptionId;
	@Nullable
	private ContraptionControllerEntity contraption;
	private int missingContraptionTicks;
	private boolean lastCreative;
	private double creativeRpm = ControllerStress.DEFAULT_CREATIVE_RPM;
	private boolean assembleNextTick;
	private Boolean redstoneAssemblyRequest;
	private final ControllerPlantState plantState = new ControllerPlantState();
	private final NetworkBlockEntitySupport networkSupport = new NetworkBlockEntitySupport(this,
		new NetworkBlockEntitySupport.Hooks() {
			@Override
			public void defineState(com.verr1.synaxis.foundation.state.StateSchema.Builder builder) {
				ContraptionControllerBlockEntity.this.defineState(builder);
			}

			@Override
			public void defineCommands(CommandRegistry commands) {
				ContraptionControllerBlockEntity.this.defineCommands(commands);
			}

			@Override
			public void defineUi(UiSchema.Builder ui) {
				ContraptionControllerBlockEntity.this.defineUi(ui);
			}

			@Override
			public void defineRedstone(com.verr1.synaxis.foundation.redstone.RedstoneControlProxy.Builder redstone) {
				ContraptionControllerBlockEntity.this.defineRedstone(redstone);
			}

			@Override
			public PermissionPolicy definePermissions() {
				return com.verr1.synaxis.foundation.permission.Permissions.allowAll();
			}
		});

	public ContraptionControllerBlockEntity(BlockPos pos, BlockState state) {
		this(CreatePowertrain.CONTROLLER_BE.get(), pos, state);
	}

	public ContraptionControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		lastCreative = state.hasProperty(ContraptionControllerBlock.CREATIVE)
			&& state.getValue(ContraptionControllerBlock.CREATIVE);
	}

	private void requestRedstoneAssembly(boolean requested) {
		if (Boolean.valueOf(requested).equals(redstoneAssemblyRequest)) return;
		redstoneAssemblyRequest = requested;
		// Neighbor notifications can be reentrant during block capture/restoration.
		plantState.enqueue(new ControllerPlantState.Command(requested
			? ControllerPlantState.Action.ASSEMBLE : ControllerPlantState.Action.DISASSEMBLE, null, 0, requested));
	}

	void defineRedstone(com.verr1.synaxis.foundation.redstone.RedstoneControlProxy.Builder redstone) {
		redstone.doubleSlot("yaw_target", YAW_TARGET, v -> applyAxisSettings(ControllerAxis.YAW,settings.yaw().withTarget(v)))
			.label(Component.literal("Yaw")).suggestedRange(-180,180);
		redstone.doubleSlot("pitch_target", PITCH_TARGET, v -> applyAxisSettings(ControllerAxis.PITCH,settings.pitch().withTarget(v)))
			.label(Component.literal("Pitch")).suggestedRange(-180,180);
		redstone.booleanSlot("yaw_lock", YAW_LOCKED, v -> applyAxisSettings(ControllerAxis.YAW,settings.yaw().withLocked(v))).label(Component.translatable("gui.createpowertrain.controller.yaw_lock"));
		redstone.booleanSlot("pitch_lock", PITCH_LOCKED, v -> applyAxisSettings(ControllerAxis.PITCH,settings.pitch().withLocked(v))).label(Component.translatable("gui.createpowertrain.controller.pitch_lock"));
		redstone.booleanSlot("assemble", ASSEMBLED, this::requestRedstoneAssembly).label(Component.translatable("gui.createpowertrain.controller.assemble"));
		redstone.booleanSlot("yaw_angle_mode", YAW_ANGLE_MODE, v -> applyAxisSettings(ControllerAxis.YAW,settings.yaw().withAngleMode(v))).label(Component.translatable("gui.createpowertrain.controller.yaw_angle_mode"));
		redstone.booleanSlot("pitch_angle_mode", PITCH_ANGLE_MODE, v -> applyAxisSettings(ControllerAxis.PITCH,settings.pitch().withAngleMode(v))).label(Component.translatable("gui.createpowertrain.controller.pitch_angle_mode"));
		for (int i = 0; i < OFFSET_NAMES.length; i++) {
			final int axis = i;
			redstone.doubleSlot(OFFSET_NAMES[i], OFFSET_KEYS.get(i), value -> {
				if (Double.isFinite(value)) {
					anchorOffsets[axis] = value;
					setChanged();
					markStateDirty(OFFSET_KEYS.get(axis));
				}
			}).label(Component.translatable("gui.createpowertrain.controller." + OFFSET_NAMES[i])).suggestedRange(-1, 1);
		}
	}

    void defineState(com.verr1.synaxis.foundation.state.StateSchema.Builder builder) {
        for (int i = 0; i < OFFSET_NAMES.length; ++i) {
            int axis = i;
            builder.field(OFFSET_KEYS.get(i)).persistent().editable().sync(SyncTarget.UI, SyncTarget.RENDER).validate(v -> v != null && Double.isFinite(v)).bind(() -> anchorOffsets[axis], v -> {
                anchorOffsets[axis] = v;
                setChanged();
            });
        }
        defineAxisState(builder, ControllerAxis.YAW, YAW_TARGET, YAW_ANGLE_MODE, YAW_MOTION_MODE, YAW_SMOOTHING, YAW_LOCKED);
        defineAxisState(builder, ControllerAxis.PITCH, PITCH_TARGET, PITCH_ANGLE_MODE, PITCH_MOTION_MODE, PITCH_SMOOTHING, PITCH_LOCKED);
        builder.field(CURRENT_YAW).persistent().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(10).validate(value -> value != null && Double.isFinite(value)).bind(() -> pose.yaw(), value -> setSyncedPose(value, receivedPose.pitch()));
        builder.field(CURRENT_PITCH).persistent().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(10).validate(value -> value != null && Double.isFinite(value)).bind(() -> pose.pitch(), value -> setSyncedPose(receivedPose.yaw(), value));
        builder.field(CURRENT_YAW_SPEED).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(2).readOnly(() -> readings().yaw().speed());
        builder.field(CURRENT_PITCH_SPEED).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(2).readOnly(() -> readings().pitch().speed());
        builder.field(ASSEMBLED).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(5).readOnly(this::isAssembled);
        builder.field(CONNECTED).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(5).readOnly(() -> readings().connected());
        builder.field(POWERED).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(5).readOnly(() -> isPowered(isCreative()));
        builder.field(CREATIVE).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(5).readOnly(this::isCreative);
        builder.field(INPUT_RPM).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(5).readOnly(() -> (double) (isCreative() ? getTheoreticalSpeed() : getSpeed()));
        builder.field(STRESS_IMPACT).runtime().sync(SyncTarget.UI, SyncTarget.RENDER).throttle(5).readOnly(() -> ControllerStress.impact(isCreative()));
    }

    private void defineAxisState(com.verr1.synaxis.foundation.state.StateSchema.Builder builder, ControllerAxis axis, StateKey<Double> targetKey, StateKey<Boolean> angleModeKey, StateKey<ControllerMotionMode> motionKey, StateKey<Double> smoothingKey, StateKey<Boolean> lockKey) {
        builder.field(targetKey).persistent().editable().sync(SyncTarget.UI, SyncTarget.RENDER).validate(value -> value != null && Double.isFinite(value) && Math.abs(value) <= 1.0E7).bind(() -> settings.axis(axis).target(), value -> setAxisSettings(axis, settings.axis(axis).withTarget(value.doubleValue())));
        builder.field(angleModeKey).persistent().editable().sync(SyncTarget.UI, SyncTarget.RENDER).validate(value -> value != null).bind(() -> settings.axis(axis).angleMode(), value -> setAxisSettings(axis, settings.axis(axis).withAngleMode(value.booleanValue())));
        builder.field(motionKey).persistent().editable().sync(SyncTarget.UI, SyncTarget.RENDER).validate(value -> value != null).bind(() -> settings.axis(axis).motionMode(), value -> setAxisSettings(axis, settings.axis(axis).withMotionMode(value)));
        builder.field(smoothingKey).persistent().editable().sync(SyncTarget.UI, SyncTarget.RENDER).validate(value -> value != null && Double.isFinite(value) && value >= 0.0 && value <= 1.0).bind(() -> settings.axis(axis).smoothing(), value -> setAxisSettings(axis, settings.axis(axis).withSmoothing(value.doubleValue())));
        builder.field(lockKey).persistent().editable().sync(SyncTarget.UI, SyncTarget.RENDER).validate(value -> value != null).bind(() -> settings.axis(axis).locked(), value -> setAxisSettings(axis, settings.axis(axis).withLocked(value.booleanValue())));
    }

    private void setAxisSettings(ControllerAxis axis, ControllerAxisSettings value) {
        settings = settings.withAxis(axis, value);
        setChanged();
        publishSettingsState();
    }

    private void publishSettingsState() {
        markStateDirty(YAW_TARGET);
        markStateDirty(PITCH_TARGET);
        markStateDirty(YAW_ANGLE_MODE);
        markStateDirty(PITCH_ANGLE_MODE);
        markStateDirty(YAW_MOTION_MODE);
        markStateDirty(PITCH_MOTION_MODE);
        markStateDirty(YAW_SMOOTHING);
        markStateDirty(PITCH_SMOOTHING);
        markStateDirty(YAW_LOCKED);
        markStateDirty(PITCH_LOCKED);
    }

    private void publishUiState(ControllerReadings readings) {
        ControllerMotion.AxisSpeed speed;
        if (!pose.equals(lastPublishedPose)) {
            lastPublishedPose = pose;
            markStateDirty(CURRENT_YAW);
            markStateDirty(CURRENT_PITCH);
        }
        if (!(speed = new ControllerMotion.AxisSpeed(readings.yaw().speed(), readings.pitch().speed())).equals(lastPublishedSpeed)) {
            lastPublishedSpeed = speed;
            markStateDirty(CURRENT_YAW_SPEED);
            markStateDirty(CURRENT_PITCH_SPEED);
        }
        if (!Boolean.valueOf(readings.assembled()).equals(lastPublishedAssembled)) {
            lastPublishedAssembled = readings.assembled();
            markStateDirty(ASSEMBLED);
        }
        if (!Boolean.valueOf(readings.connected()).equals(lastPublishedConnected)) {
            lastPublishedConnected = readings.connected();
            markStateDirty(CONNECTED);
        }
        if (!Boolean.valueOf(readings.powered()).equals(lastPublishedPowered)) {
            lastPublishedPowered = readings.powered();
            markStateDirty(POWERED);
        }
        if (!Boolean.valueOf(readings.creative()).equals(lastPublishedCreative)) {
            lastPublishedCreative = readings.creative();
            markStateDirty(CREATIVE);
        }
        if (Double.compare(readings.inputRpm(), lastPublishedInputRpm) != 0) {
            lastPublishedInputRpm = readings.inputRpm();
            markStateDirty(INPUT_RPM);
        }
        if (Double.compare(readings.stressImpact(), lastPublishedStress) != 0) {
            lastPublishedStress = readings.stressImpact();
            markStateDirty(STRESS_IMPACT);
        }
    }

    private void setSyncedPose(double yaw, double pitch) {
        receivedPose = new ControllerMotion.Pose(yaw, pitch);
        if (level != null && level.isClientSide() && isAssembled() && !attachedContraption().map(ContraptionControllerEntity::isStalled).orElse(false).booleanValue()) {
            clientYawDiff = ControllerMotion.shortestDelta(pose.yaw(), yaw);
            clientPitchDiff = ControllerMotion.shortestDelta(pose.pitch(), pitch);
        } else {
            previousPose = pose = receivedPose;
            clientPitchDiff = 0.0;
            clientYawDiff = 0.0;
        }
    }

    void defineCommands(CommandRegistry commands) {
        for (int i = 0; i < OFFSET_NAMES.length; ++i) {
            commands.registerSetField(OFFSET_COMMANDS.get(i), OFFSET_KEYS.get(i));
        }
        commands.registerSetField(SET_YAW_TARGET, YAW_TARGET);
        commands.registerSetField(SET_PITCH_TARGET, PITCH_TARGET);
        commands.registerSetField(SET_YAW_ANGLE_MODE, YAW_ANGLE_MODE);
        commands.registerSetField(SET_PITCH_ANGLE_MODE, PITCH_ANGLE_MODE);
        commands.registerSetField(SET_YAW_MOTION_MODE, YAW_MOTION_MODE);
        commands.registerSetField(SET_PITCH_MOTION_MODE, PITCH_MOTION_MODE);
        commands.registerSetField(SET_YAW_SMOOTHING, YAW_SMOOTHING);
        commands.registerSetField(SET_PITCH_SMOOTHING, PITCH_SMOOTHING);
        commands.registerSetField(SET_YAW_LOCKED, YAW_LOCKED);
        commands.registerSetField(SET_PITCH_LOCKED, PITCH_LOCKED);
        commands.register(ASSEMBLE_ACTION, (context, ignored) -> {
            if (!assemble()) {
                throw new IllegalStateException("Could not assemble the contraption");
            }
        });
        commands.register(DISASSEMBLE_ACTION, (context, ignored) -> {
            if (!disassemble()) {
                throw new IllegalStateException("Could not disassemble the contraption");
            }
        });
    }

	void defineUi(UiSchema.Builder ui) {
		ui.page("anchors", Component.translatable("gui.createpowertrain.controller.anchors"));
		for (int i = 0; i < OFFSET_NAMES.length; i++) {
			boolean selfSide = i < 3;
			String side = selfSide ? "self_offset" : "companion_offset";
			String axis = new String[]{"x", "y", "z"}[i % 3];
			if (i % 3 == 0)
				ui.group(side, SynaxisUiText.text("dynamic_motor.group." + side));
			String tooltip = "dynamic_motor.field." + side + "_" + axis;
			ui.number(OFFSET_KEYS.get(i)).id(OFFSET_NAMES[i])
				.label(SynaxisUiText.text("dynamic_motor.field." + (selfSide ? "self_" : "companion_") + axis))
				.labelTooltipKey(tooltip + ".label_tooltip").valueTooltipKey(tooltip + ".value_tooltip")
				.format("%.3f").command(OFFSET_COMMANDS.get(i));
		}

		ui.page("yaw", Component.translatable("gui.createpowertrain.contraption_controller.tab.yaw"));
		defineAxisUi(ui, "yaw", "Yaw", YAW_TARGET, SET_YAW_TARGET, YAW_ANGLE_MODE,
			SET_YAW_ANGLE_MODE, YAW_MOTION_MODE, SET_YAW_MOTION_MODE, YAW_SMOOTHING,
			SET_YAW_SMOOTHING, YAW_LOCKED, SET_YAW_LOCKED, CURRENT_YAW, CURRENT_YAW_SPEED);
		ui.page("pitch", Component.translatable("gui.createpowertrain.contraption_controller.tab.pitch"));
		defineAxisUi(ui, "pitch", "Pitch", PITCH_TARGET, SET_PITCH_TARGET, PITCH_ANGLE_MODE,
			SET_PITCH_ANGLE_MODE, PITCH_MOTION_MODE, SET_PITCH_MOTION_MODE, PITCH_SMOOTHING,
			SET_PITCH_SMOOTHING, PITCH_LOCKED, SET_PITCH_LOCKED, CURRENT_PITCH, CURRENT_PITCH_SPEED);
		ui.page("status", Component.translatable("gui.createpowertrain.contraption_controller.tab.status"))
			.group("state", Component.translatable("gui.createpowertrain.contraption_controller.tab.status"));
		ui.readonly(ASSEMBLED).id("assembled").label(Component.translatable("gui.createpowertrain.contraption_controller.status.assembled"));
		ui.readonly(CONNECTED).id("connected").label(Component.translatable("gui.createpowertrain.contraption_controller.status.connected"));
		ui.readonly(POWERED).id("powered").label(Component.translatable("gui.createpowertrain.contraption_controller.status.powered"));
		ui.readonly(CREATIVE).id("creative").label(Component.translatable("gui.createpowertrain.contraption_controller.status.creative"));
		ui.readonly(INPUT_RPM).id("input_rpm").label(Component.translatable("gui.createpowertrain.contraption_controller.status.input_rpm")).format("%.1f");
		ui.readonly(STRESS_IMPACT).id("stress_impact").label(Component.translatable("gui.createpowertrain.contraption_controller.status.stress_impact")).format("%.1f");
		ui.group("actions", Component.translatable("gui.createpowertrain.contraption_controller.tab.status"));
		ui.action("assemble").label(Component.translatable("gui.createpowertrain.contraption_controller.assemble"))
			.labelTooltipKey("compact_flap.action.assemble.label_tooltip")
			.valueTooltipKey("compact_flap.action.assemble.value_tooltip").command(ASSEMBLE_ACTION);
		ui.action("disassemble").label(Component.translatable("gui.createpowertrain.contraption_controller.disassemble"))
			.labelTooltipKey("compact_flap.action.disassemble.label_tooltip")
			.valueTooltipKey("compact_flap.action.disassemble.value_tooltip").command(DISASSEMBLE_ACTION);
	}

	private void defineAxisUi(UiSchema.Builder ui, String page, String labelPrefix, StateKey<Double> targetKey,
			CommandKey<Double> targetCommand, StateKey<Boolean> angleModeKey,
			CommandKey<Boolean> angleModeCommand, StateKey<ControllerMotionMode> motionKey,
			CommandKey<ControllerMotionMode> motionCommand, StateKey<Double> smoothingKey,
			CommandKey<Double> smoothingCommand, StateKey<Boolean> lockKey, CommandKey<Boolean> lockCommand,
			StateKey<Double> angleKey, StateKey<Double> speedKey) {
		ui.group("control", Component.translatable("gui.createpowertrain.contraption_controller.group.control"));
		ui.number(targetKey).id(page + "_target")
			.label(Component.translatable("gui.createpowertrain.contraption_controller.target"))
			.labelTooltipKey("dynamic_motor.field.target.label_tooltip")
			.valueTooltipKey("dynamic_motor.field.target.value_tooltip")
			.range(-3600.0, 3600.0).format("%.2f").unit("\u00b0 / \u00b0/s").command(targetCommand);
		ui.toggle(angleModeKey).id(page + "_angle_mode")
			.label(Component.translatable("gui.synaxis.dynamic_motor.field.angle_mode"))
			.labelTooltipKey("dynamic_motor.field.angle_mode.label_tooltip")
			.valueTooltipKey("dynamic_motor.field.angle_mode.value_tooltip").command(angleModeCommand);
		ui.group("state", Component.translatable("gui.createpowertrain.contraption_controller.group.state"));
		ui.readonly(angleKey).id(page + "_angle")
			.label(Component.translatable("gui.createpowertrain.contraption_controller.angle"))
			.format("%.2f").unit("\u00b0");
		ui.readonly(speedKey).id(page + "_speed")
			.label(Component.translatable("gui.createpowertrain.contraption_controller.speed"))
			.format("%.2f").unit("\u00b0/s");
	}

	@Override
	public void onSpeedChanged(float previousSpeed) {
		super.onSpeedChanged(previousSpeed);
		assembleNextTick = true;
	}

	@Override
	public void initialize() {
		networkSupport.ensureDefined();
		super.initialize();
		networkSupport.afterInitialize();
		if (level != null && !level.isClientSide()) redstone().refreshDirectInputs();
	}

	@Override
	public void tick() {
		networkSupport.ensureDefined();
		super.tick();
		if (level == null)
			return;
		if (level.isClientSide())
			clientTick();
		else
			serverTick();
		// Match Create bearings: publish the pose immediately after advancing it.
		attachedContraption().ifPresent(this::syncContraptionPose);
	}

	private void serverTick() {
		if (creativeRpm != Config.controllerCreativeRpm) {
			creativeRpm = Math.clamp(Config.controllerCreativeRpm, 0.0, ControllerStress.MAX_CREATIVE_RPM);
			sendData();
		}
		boolean creative = isCreative();
		if (creative != lastCreative) {
			lastCreative = creative;
			updateSpeed = true;
			networkDirty = true;
			sendData();
		}
		if (assembleNextTick) {
			assembleNextTick = false;
			if (!isAssembled() && Math.abs(getSpeed()) > 1.0E-4F)
				assemble();
		}
		plantState.drain(this);
		stepPose(creative);
		ControllerReadings readings = readings();
		plantState.publish(readings);
		if (!readings.assembled())
			contraption = null;

		publishUiState(readings);
		networkSupport.afterServerTick();
	}

	private void clientTick() {
		clientYawDiff *= 0.5;
		clientPitchDiff *= 0.5;
		stepPose(isCreative());
	}

	private void stepPose(boolean creative) {
		previousPose = pose;
		if (!isAssembled())
			return;
		if (attachedContraption().map(ContraptionControllerEntity::isStalled).orElse(false))
			return;
		float inputRpm = creative ? getTheoreticalSpeed() : getSpeed();
		ControllerMotion.SpeedPolicy policy = new ControllerMotion.SpeedPolicy(creative, inputRpm, creativeRpm);
		double dt = ControllerMotion.STEP_SECONDS;
		if (level.isClientSide())
			dt *= com.simibubi.create.foundation.utility.ServerSpeedProvider.get();
		if (isPowered(creative))
			pose = ControllerMotion.step(pose, settings, policy, dt);
		// Reconcile the final server pose even after kinetic power stops.
		if (level.isClientSide())
			pose = new ControllerMotion.Pose(pose.yaw() + clientYawDiff / 3, pose.pitch() + clientPitchDiff / 3);
	}

	private boolean isCreative() {
		BlockState state = getBlockState();
		return state.hasProperty(ContraptionControllerBlock.CREATIVE)
			&& state.getValue(ContraptionControllerBlock.CREATIVE);
	}

	private boolean isPowered(boolean creative) {
		return creative || Math.abs(getSpeed()) > 1.0E-4F;
	}

	public boolean isAssembled() {
		attachedContraption();
		return contraption != null || contraptionId != null;
	}

	public Optional<ContraptionControllerEntity> attachedContraption() {
		if (contraption != null && !contraption.isAliveOrStale()) {
			contraption = null;
			if (contraptionId != null && level instanceof ServerLevel server
				&& server.getEntity(contraptionId) == null) {
				contraptionId = null;
				setChanged();
			}
		}
		if (contraption == null)
			resolveContraption();
		return Optional.ofNullable(contraption);
	}

	private void resolveContraption() {
		if (contraptionId == null || !(level instanceof ServerLevel server))
			return;
		Entity entity = server.getEntity(contraptionId);
		if (entity instanceof ContraptionControllerEntity controller) {
			contraption = controller;
			missingContraptionTicks = 0;
		} else if (server.isLoaded(worldPosition) && ++missingContraptionTicks > 100) {
			// The anchor is loaded but the entity has been gone for five seconds.
			// Do not keep the UI claiming an assembled structure forever.
			contraptionId = null;
			missingContraptionTicks = 0;
			setChanged();
		}
	}

	public boolean hasAttachedContraptionOtherThan(ControlledContraptionEntity entity) {
		return contraptionId != null && !contraptionId.equals(entity.getUUID());
	}

	@Override
	public boolean isAttachedTo(AbstractContraptionEntity entity) {
		return contraption != null && contraption == entity;
	}

	@Override
	public void attach(ControlledContraptionEntity entity) {
		if (entity instanceof ContraptionControllerEntity controller
			&& controller.getContraption() instanceof BearingContraption) {
			contraption = controller;
			contraptionId = controller.getUUID();
			missingContraptionTicks = 0;
			setChanged();
			controller.setPose(facing(), pose.yaw(), pose.pitch());
		}
	}

	public void syncContraptionPose(ContraptionControllerEntity entity) {
		entity.applyControllerPose(this);
	}

	@Override
	public void onStall() {
		if (level != null && !level.isClientSide())
			setChanged();
	}

	@Override
	public boolean isValid() {
		return !isRemoved();
	}

	@Override
	public BlockPos getBlockPosition() {
		return worldPosition;
	}

	public Direction facing() {
		BlockState state = getBlockState();
		return state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING)
			: Direction.UP;
	}

	public boolean assemble() {
		if (!(level instanceof ServerLevel server) || isAssembled())
			return false;
		Direction facing = facing();
		BearingContraption captured = new BearingContraption(false, facing);
		try {
			if (!captured.assemble(server, worldPosition))
				return false;
		} catch (AssemblyException exception) {
			CreatePowertrain.LOGGER.debug("Could not assemble contraption controller at {}", worldPosition, exception);
			return false;
		}

		pose = ControllerMotion.Pose.ZERO;
		previousPose = ControllerMotion.Pose.ZERO;
		ContraptionControllerEntity entity = ContraptionControllerEntity.create(server, this, captured, facing);
		entity.setRotationAxis(facing.getAxis());
		entity.setPose(facing, 0.0, 0.0);
		captured.removeBlocksFromWorld(server, BlockPos.ZERO);
		entity.initializeCapturedContraption();
		if (!server.addFreshEntity(entity)) {
			entity.rollbackAssembly();
			return false;
		}
		attach(entity);
		AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(server, worldPosition);
		sendData();
		return true;
	}

	public boolean disassemble() {
		if (!(level instanceof ServerLevel server))
			return false;
		ContraptionControllerEntity entity = attachedContraption().orElse(null);
		if (entity == null) {
			if (contraptionId != null) {
				contraptionId = null;
				setChanged();
			}
			return false;
		}
		entity.disassemble();
		contraption = null;
		contraptionId = null;
		pose = ControllerMotion.Pose.ZERO;
		previousPose = ControllerMotion.Pose.ZERO;
		setChanged();
		plantState.publish(readings());
		sendData();
		AllSoundEvents.CONTRAPTION_DISASSEMBLE.playOnServer(server, worldPosition);
		return true;
	}

	public void toggleAssembly(Player player) {
		if (!canPlayerUse(player))
			return;
		if (isAssembled())
			disassemble();
		else
			assemble();
	}

	@Override
	public NetworkBlockEntitySupport networkSupport() {
		return networkSupport;
	}

	public boolean canPlayerUse(Player player) {
		return level != null && !isRemoved() && player.level() == level
			&& player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64.0
			&& player.mayBuild() && level.mayInteract(player, worldPosition);
	}

	@Override
	public boolean available() {
		return !isRemoved() && level != null;
	}

	@Override
	public ControllerSettings settings() {
		return settings;
	}

	@Override
	public ControllerReadings readings() {
		boolean creative = isCreative();
		boolean assembled = isAssembled();
		boolean connected = assembled
			&& attachedContraption().map(entity -> entity.isAliveOrStale()).orElse(false);
		float inputRpm = creative ? getTheoreticalSpeed() : getSpeed();
		ControllerMotion.AxisSpeed speed = ControllerMotion.speed(previousPose, pose, ControllerMotion.STEP_SECONDS);
		return new ControllerReadings(
			new ControllerAxisReading(pose.yaw(), speed.yaw(), settings.yaw().locked()),
			new ControllerAxisReading(pose.pitch(), speed.pitch(), settings.pitch().locked()),
			assembled, connected, isPowered(creative), creative, inputRpm,
			ControllerStress.impact(creative));
	}

	@Override
	public boolean applyAxisSettings(ControllerAxis axis, ControllerAxisSettings value) {
		if (axis == null || value == null)
			return false;
		ControllerSettings next = settings.withAxis(axis, value);
		if (next.equals(settings))
			return false;
		settings = next;
		setChanged();
		publishSettingsState();
		if (level != null && !level.isClientSide())
			sendData();
		return true;
	}

	public ControllerMotion.Pose renderPose(float partialTicks) {
		if (!isAssembled())
			return ControllerMotion.Pose.ZERO;
		return new ControllerMotion.Pose(
			previousPose.yaw() + ControllerMotion.shortestDelta(previousPose.yaw(), pose.yaw()) * partialTicks,
			previousPose.pitch() + ControllerMotion.shortestDelta(previousPose.pitch(), pose.pitch()) * partialTicks);
	}

	public ControllerMotion.Pose pose() {
		return pose;
	}

	boolean shouldAutoAssembleNow() {
		return assembleNextTick && !isAssembled() && Math.abs(getSpeed()) > 1.0E-4F;
	}

	@Override
	public float calculateStressApplied() {
		if (isCreative()) {
			lastStressApplied = 0.0F;
			return 0.0F;
		}
		return super.calculateStressApplied();
	}

	@Override
	public float calculateAddedStressCapacity() {
		return 0.0F;
	}

	@Override
	public AABB getRenderBoundingBox() {
		double inflate = 2.5;
		if (isAssembled())
			inflate += java.util.Arrays.stream(anchorOffsets).map(Math::abs).sum();
		return new AABB(worldPosition).inflate(inflate).expandTowards(0.0, 1.5, 0.0);
	}

	@Override
	protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
		super.write(tag, registries, clientPacket);
		networkSupport.writeAfterSuper(tag, registries, clientPacket);
		tag.putDouble(CREATIVE_RPM_TAG, creativeRpm);
		if (contraptionId != null)
			tag.putUUID(CONTRAPTION_ID_TAG, contraptionId);
	}

	@Override
	public void writeSafe(CompoundTag tag, Provider registries) {
		networkSupport.ensureDefined();
		super.writeSafe(tag, registries);
		networkSupport.writeSafeAfterSuper(tag, registries, key -> true);
	}

	@Override
	protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
		super.read(tag, registries, clientPacket);
		networkSupport.readAfterSuper(tag, registries, clientPacket);
		previousPose = pose;
		lastPublishedPose = null;
		lastPublishedSpeed = null;
		creativeRpm = tag.contains(CREATIVE_RPM_TAG)
			? Math.clamp(tag.getDouble(CREATIVE_RPM_TAG), 0.0, ControllerStress.MAX_CREATIVE_RPM)
			: ControllerStress.DEFAULT_CREATIVE_RPM;
		contraptionId = tag.hasUUID(CONTRAPTION_ID_TAG) ? tag.getUUID(CONTRAPTION_ID_TAG) : null;
		contraption = null;
		missingContraptionTicks = 0;
		lastCreative = isCreative();
	}

	@Override
	public void destroy() {
		try {
			disassemble();
		} finally {
			plantState.clear();
			networkSupport.clearRuntimeLinksAndSessions();
			contraption = null;
			contraptionId = null;
			super.destroy();
		}
	}

	@Override
	public void remove() {
		disassemble();
		plantState.clear();
		networkSupport.clearRuntimeLinksAndSessions();
		super.remove();
	}

	@Override
	public void invalidate() {
		plantState.clear();
		networkSupport.clearRuntimeLinksAndSessions();
		super.invalidate();
	}

	public ControllerPlantState plantState() {
		return plantState;
	}
}
