package com.mikoalopex.createpowertrain.integration.computercraft;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerAccess;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerAxis;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerAxisReading;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerAxisSettings;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerMotionMode;
import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ControllerReadings;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;

/** ComputerCraft adapter for the contraption controller. All methods run on the server thread. */
public final class ControllerPeripheral implements IPeripheral {
	public static final String TYPE = "createpowertrain:contraption_controller";

	private final ControllerAccess access;

	public ControllerPeripheral(ControllerAccess access) {
		this.access = access;
	}

	@Override
	public String getType() {
		return TYPE;
	}

	@Override
	public Object getTarget() {
		return access;
	}

	@Override
	public boolean equals(@Nullable IPeripheral other) {
		return other instanceof ControllerPeripheral peripheral && peripheral.access == access;
	}

	@LuaFunction(mainThread = true)
	public final Map<String, Object> getState() throws LuaException {
		ControllerReadings readings = requireReadings();
		Map<String, Object> state = new LinkedHashMap<>();
		state.put("assembled", readings.assembled());
		state.put("connected", readings.connected());
		state.put("powered", readings.powered());
		state.put("creative", readings.creative());
		state.put("inputRpm", readings.inputRpm());
		state.put("stressImpact", readings.stressImpact());
		state.put("yaw", axisTable(ControllerAxis.YAW));
		state.put("pitch", axisTable(ControllerAxis.PITCH));
		return state;
	}

	@LuaFunction(mainThread = true)
	public final double getYawAngle() throws LuaException {
		return requireReadings().yaw().angle();
	}

	@LuaFunction(mainThread = true)
	public final double getPitchAngle() throws LuaException {
		return requireReadings().pitch().angle();
	}

	@LuaFunction(mainThread = true)
	public final double getYawSpeed() throws LuaException {
		return requireReadings().yaw().speed();
	}

	@LuaFunction(mainThread = true)
	public final double getPitchSpeed() throws LuaException {
		return requireReadings().pitch().speed();
	}

	@LuaFunction(mainThread = true)
	public final boolean setYawTarget(double value) throws LuaException {
		return setTarget(ControllerAxis.YAW, value);
	}

	@LuaFunction(mainThread = true)
	public final boolean setPitchTarget(double value) throws LuaException {
		return setTarget(ControllerAxis.PITCH, value);
	}

	@LuaFunction(mainThread = true)
	public final boolean setYawAngleMode(boolean angleMode) throws LuaException {
		return update(ControllerAxis.YAW, settings -> settings.withAngleMode(angleMode));
	}

	@LuaFunction(mainThread = true)
	public final boolean setPitchAngleMode(boolean angleMode) throws LuaException {
		return update(ControllerAxis.PITCH, settings -> settings.withAngleMode(angleMode));
	}

	@LuaFunction(mainThread = true)
	public final boolean setYawLock(boolean locked) throws LuaException {
		return update(ControllerAxis.YAW, settings -> settings.withLocked(locked));
	}

	@LuaFunction(mainThread = true)
	public final boolean setPitchLock(boolean locked) throws LuaException {
		return update(ControllerAxis.PITCH, settings -> settings.withLocked(locked));
	}

	@LuaFunction(mainThread = true)
	public final boolean setYawSmooth(boolean smooth) throws LuaException {
		return update(ControllerAxis.YAW, settings -> settings.withMotionMode(
			smooth ? ControllerMotionMode.SMOOTH : ControllerMotionMode.CONSTANT));
	}

	@LuaFunction(mainThread = true)
	public final boolean setPitchSmooth(boolean smooth) throws LuaException {
		return update(ControllerAxis.PITCH, settings -> settings.withMotionMode(
			smooth ? ControllerMotionMode.SMOOTH : ControllerMotionMode.CONSTANT));
	}

	@LuaFunction(mainThread = true)
	public final boolean setYawSmoothing(double value) throws LuaException {
		return update(ControllerAxis.YAW, settings -> settings.withSmoothing(value));
	}

	@LuaFunction(mainThread = true)
	public final boolean setPitchSmoothing(double value) throws LuaException {
		return update(ControllerAxis.PITCH, settings -> settings.withSmoothing(value));
	}

	@LuaFunction(mainThread = true)
	public final boolean assemble() throws LuaException {
		require();
		return access.assemble();
	}

	@LuaFunction(mainThread = true)
	public final boolean disassemble() throws LuaException {
		require();
		return access.disassemble();
	}

	private boolean setTarget(ControllerAxis axis, double value) throws LuaException {
		if (!Double.isFinite(value))
			throw new LuaException("Target must be finite");
		return update(axis, settings -> settings.withTarget(value));
	}

	private boolean update(ControllerAxis axis, UnaryOperator<ControllerAxisSettings> operation) throws LuaException {
		require();
		ControllerAxisSettings current = access.settings().axis(axis);
		return access.applyAxisSettings(axis, operation.apply(current));
	}

	private Map<String, Object> axisTable(ControllerAxis axis) throws LuaException {
		ControllerAxisSettings settings = access.settings().axis(axis);
		ControllerAxisReading reading = requireReadings().axis(axis);
		Map<String, Object> table = new LinkedHashMap<>();
		table.put("angle", reading.angle());
		table.put("speed", reading.speed());
		table.put("locked", reading.locked());
		table.put("target", settings.target());
		table.put("angleMode", settings.angleMode());
		table.put("motion", settings.motionMode().name().toLowerCase(java.util.Locale.ROOT));
		table.put("smoothing", settings.smoothing());
		return table;
	}

	private ControllerReadings requireReadings() throws LuaException {
		require();
		return access.readings();
	}

	private void require() throws LuaException {
		if (!access.available())
			throw new LuaException("Contraption controller is no longer available");
	}
}
