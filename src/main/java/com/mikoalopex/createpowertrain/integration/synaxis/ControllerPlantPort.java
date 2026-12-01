package com.mikoalopex.createpowertrain.integration.synaxis;

import java.util.List;

import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerAccess;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerAxis;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerPlantState;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerReadings;
import com.verr1.synaxis.foundation.cimulink.core.component.ComponentSchema;
import com.verr1.synaxis.foundation.cimulink.core.component.ComponentTypeId;
import com.verr1.synaxis.foundation.cimulink.core.component.ExecutionDomain;
import com.verr1.synaxis.foundation.cimulink.core.signal.PortDef;
import com.verr1.synaxis.foundation.cimulink.core.signal.SignalType;
import com.verr1.synaxis.foundation.cimulink.core.signal.SignalValue;
import com.verr1.synaxis.foundation.cimulink.game.body.GameThreadPlantPort;
import com.verr1.synaxis.foundation.cimulink.game.endpoint.EndpointAddress;
import com.verr1.synaxis.foundation.cimulink.game.endpoint.EndpointId;
import com.verr1.synaxis.foundation.physics.SynaxisPhysics;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Synaxis external-device adapter. Inputs are queued for the block entity; only
 * a volatile output snapshot is read from the port. The port never touches the
 * world or the block entity state off the server thread.
 */
public final class ControllerPlantPort implements GameThreadPlantPort {
	public static final String YAW_TARGET = "yaw_target";
	public static final String PITCH_TARGET = "pitch_target";
	public static final String YAW_ANGLE_MODE = "yaw_angle_mode";
	public static final String PITCH_ANGLE_MODE = "pitch_angle_mode";
	public static final String YAW_LOCK = "yaw_lock";
	public static final String PITCH_LOCK = "pitch_lock";
	public static final String YAW_SMOOTH = "yaw_smooth";
	public static final String PITCH_SMOOTH = "pitch_smooth";
	public static final String YAW_SMOOTHING = "yaw_smoothing";
	public static final String PITCH_SMOOTHING = "pitch_smoothing";
	public static final String ASSEMBLE = "assemble";
	public static final String DISASSEMBLE = "disassemble";

	public static final String YAW_ANGLE = "yaw_angle";
	public static final String PITCH_ANGLE = "pitch_angle";
	public static final String YAW_SPEED = "yaw_speed";
	public static final String PITCH_SPEED = "pitch_speed";
	public static final String YAW_LOCKED = "yaw_locked";
	public static final String PITCH_LOCKED = "pitch_locked";
	public static final String CONNECTED = "connected";
	public static final String ASSEMBLED = "assembled";
	public static final String POWERED = "powered";
	public static final String CREATIVE = "creative";
	public static final String INPUT_RPM = "input_rpm";

	public static final ComponentTypeId TYPE = ComponentTypeId.of("createpowertrain:contraption_controller");
	public static final ComponentSchema SCHEMA = ComponentSchema.of(
		List.of(
			PortDef.input(YAW_TARGET, SignalType.REAL),
			PortDef.input(PITCH_TARGET, SignalType.REAL),
			PortDef.input(YAW_ANGLE_MODE, SignalType.BOOLEAN),
			PortDef.input(PITCH_ANGLE_MODE, SignalType.BOOLEAN),
			PortDef.input(YAW_LOCK, SignalType.BOOLEAN),
			PortDef.input(PITCH_LOCK, SignalType.BOOLEAN),
			PortDef.input(YAW_SMOOTH, SignalType.BOOLEAN),
			PortDef.input(PITCH_SMOOTH, SignalType.BOOLEAN),
			PortDef.input(YAW_SMOOTHING, SignalType.REAL),
			PortDef.input(PITCH_SMOOTHING, SignalType.REAL),
			PortDef.input(ASSEMBLE, SignalType.BOOLEAN),
			PortDef.input(DISASSEMBLE, SignalType.BOOLEAN)),
		List.of(
			PortDef.output(YAW_ANGLE, SignalType.REAL),
			PortDef.output(PITCH_ANGLE, SignalType.REAL),
			PortDef.output(YAW_SPEED, SignalType.REAL),
			PortDef.output(PITCH_SPEED, SignalType.REAL),
			PortDef.output(YAW_LOCKED, SignalType.BOOLEAN),
			PortDef.output(PITCH_LOCKED, SignalType.BOOLEAN),
			PortDef.output(CONNECTED, SignalType.BOOLEAN),
			PortDef.output(ASSEMBLED, SignalType.BOOLEAN),
			PortDef.output(POWERED, SignalType.BOOLEAN),
			PortDef.output(CREATIVE, SignalType.BOOLEAN),
			PortDef.output(INPUT_RPM, SignalType.REAL)));

	private final BlockEntity owner;
	private final ControllerAccess access;
	private final ControllerPlantState state;
	private final EndpointId endpoint;
	private final String name;
	private boolean assembleHigh;
	private boolean disassembleHigh;

	public ControllerPlantPort(BlockEntity owner, ControllerAccess access, ControllerPlantState state,
			EndpointId endpoint, String name) {
		this.owner = owner;
		this.access = access;
		this.state = state;
		this.endpoint = endpoint;
		this.name = name == null || name.isBlank() ? "Contraption Controller" : name;
	}

	@Override
	public EndpointId endpointId() {
		return endpoint;
	}

	@Override
	public EndpointAddress address() {
		Level level = owner.getLevel();
		return level == null ? EndpointAddress.of(Level.OVERWORLD, owner.getBlockPos())
			: EndpointAddress.of(level, owner.getBlockPos())
				.withBody(SynaxisPhysics.bodyAt(level, owner.getBlockPos()));
	}

	@Override
	public String deviceName() {
		return name;
	}

	@Override
	public ComponentTypeId componentType() {
		return TYPE;
	}

	@Override
	public ComponentSchema schema() {
		return SCHEMA;
	}

	@Override
	public boolean supportsDomain(ExecutionDomain domain) {
		return domain == ExecutionDomain.GAME_TICK;
	}

	@Override
	public void applyInput(String port, SignalValue value) {
		if (port == null || value == null)
			return;
		switch (port) {
			case YAW_TARGET -> enqueueTarget(ControllerAxis.YAW, value);
			case PITCH_TARGET -> enqueueTarget(ControllerAxis.PITCH, value);
			case YAW_ANGLE_MODE -> enqueueBoolean(ControllerPlantState.Action.SET_ANGLE_MODE, ControllerAxis.YAW, value);
			case PITCH_ANGLE_MODE -> enqueueBoolean(ControllerPlantState.Action.SET_ANGLE_MODE, ControllerAxis.PITCH, value);
			case YAW_LOCK -> enqueueBoolean(ControllerPlantState.Action.SET_LOCKED, ControllerAxis.YAW, value);
			case PITCH_LOCK -> enqueueBoolean(ControllerPlantState.Action.SET_LOCKED, ControllerAxis.PITCH, value);
			case YAW_SMOOTH -> enqueueBoolean(ControllerPlantState.Action.SET_SMOOTH, ControllerAxis.YAW, value);
			case PITCH_SMOOTH -> enqueueBoolean(ControllerPlantState.Action.SET_SMOOTH, ControllerAxis.PITCH, value);
			case YAW_SMOOTHING -> enqueueSmoothing(ControllerAxis.YAW, value);
			case PITCH_SMOOTHING -> enqueueSmoothing(ControllerAxis.PITCH, value);
			case ASSEMBLE -> {
				boolean high = booleanValue(value);
				if (high && !assembleHigh)
					state.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.ASSEMBLE, null, 0.0, true));
				assembleHigh = high;
			}
			case DISASSEMBLE -> {
				boolean high = booleanValue(value);
				if (high && !disassembleHigh)
					state.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.DISASSEMBLE, null, 0.0, true));
				disassembleHigh = high;
			}
			default -> {
			}
		}
	}

	@Override
	public SignalValue readOutput(String port) {
		ControllerReadings readings = state.readings();
		return switch (port) {
			case YAW_ANGLE -> new SignalValue.Real(readings.yaw().angle());
			case PITCH_ANGLE -> new SignalValue.Real(readings.pitch().angle());
			case YAW_SPEED -> new SignalValue.Real(readings.yaw().speed());
			case PITCH_SPEED -> new SignalValue.Real(readings.pitch().speed());
			case YAW_LOCKED -> new SignalValue.Bool(readings.yaw().locked());
			case PITCH_LOCKED -> new SignalValue.Bool(readings.pitch().locked());
			case CONNECTED -> new SignalValue.Bool(readings.connected());
			case ASSEMBLED -> new SignalValue.Bool(readings.assembled());
			case POWERED -> new SignalValue.Bool(readings.powered());
			case CREATIVE -> new SignalValue.Bool(readings.creative());
			case INPUT_RPM -> new SignalValue.Real(readings.inputRpm());
			default -> null;
		};
	}

	private void enqueueTarget(ControllerAxis axis, SignalValue value) {
		if (value instanceof SignalValue.Real real && Double.isFinite(real.value()))
			state.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.SET_TARGET, axis, real.value(), false));
	}

	private void enqueueSmoothing(ControllerAxis axis, SignalValue value) {
		if (value instanceof SignalValue.Real real && Double.isFinite(real.value()))
			state.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.SET_SMOOTHING, axis, real.value(), false));
	}

	private void enqueueBoolean(ControllerPlantState.Action action, ControllerAxis axis, SignalValue value) {
		if (value instanceof SignalValue.Bool bool)
			state.enqueue(new ControllerPlantState.Command(action, axis, 0.0, bool.value()));
	}

	private static boolean booleanValue(SignalValue value) {
		if (value instanceof SignalValue.Bool bool)
			return bool.value();
		return value instanceof SignalValue.Real real && real.value() > 0.5;
	}
}
