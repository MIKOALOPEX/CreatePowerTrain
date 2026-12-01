package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import net.minecraft.nbt.CompoundTag;

/**
 * Immutable configuration of one controller axis. In angle mode the target is a
 * wrapped angle in degrees; in speed mode it is an angular speed in degrees per
 * second. Both interpretations are finite and range-checked here so the motion
 * policy never receives invalid input.
 */
public record ControllerAxisSettings(boolean angleMode, double target, ControllerMotionMode motionMode,
		double smoothing, boolean locked) {

	public static final double MAX_TARGET_SPEED = 3600.0;
	public static final ControllerAxisSettings DEFAULT = new ControllerAxisSettings(true, 0.0,
		ControllerMotionMode.CONSTANT, 0.0, false);

	public ControllerAxisSettings {
		double safeTarget = Double.isFinite(target) ? target : 0.0;
		safeTarget = angleMode ? ControllerMotion.wrapDegrees(safeTarget)
			: Math.clamp(safeTarget, -MAX_TARGET_SPEED, MAX_TARGET_SPEED);
		target = safeTarget;
		motionMode = motionMode == null ? ControllerMotionMode.CONSTANT : motionMode;
		smoothing = Double.isFinite(smoothing) ? Math.clamp(smoothing, 0.0, 1.0) : 0.0;
	}

	public ControllerAxisSettings withTarget(double value) {
		return new ControllerAxisSettings(angleMode, value, motionMode, smoothing, locked);
	}

	public ControllerAxisSettings withAngleMode(boolean value) {
		if (value == angleMode)
			return this;
		return new ControllerAxisSettings(value, target, motionMode, smoothing, locked);
	}

	public ControllerAxisSettings withMotionMode(ControllerMotionMode value) {
		return new ControllerAxisSettings(angleMode, target, value, smoothing, locked);
	}

	public ControllerAxisSettings withSmoothing(double value) {
		return new ControllerAxisSettings(angleMode, target, motionMode, value, locked);
	}

	public ControllerAxisSettings withLocked(boolean value) {
		return new ControllerAxisSettings(angleMode, target, motionMode, smoothing, value);
	}

	public void save(CompoundTag tag, String prefix) {
		String key = prefix.isEmpty() ? "" : prefix + ".";
		tag.putBoolean(key + "AngleMode", angleMode);
		tag.putDouble(key + "Target", target);
		tag.putString(key + "MotionMode", motionMode.name());
		tag.putDouble(key + "Smoothing", smoothing);
		tag.putBoolean(key + "Locked", locked);
	}

	public static ControllerAxisSettings load(CompoundTag tag, String prefix) {
		String key = prefix.isEmpty() ? "" : prefix + ".";
		boolean angleMode = !tag.contains(key + "AngleMode") || tag.getBoolean(key + "AngleMode");
		double target = tag.contains(key + "Target") ? tag.getDouble(key + "Target") : 0.0;
		ControllerMotionMode mode = ControllerMotionMode.byName(tag.getString(key + "MotionMode"));
		double smoothing = tag.contains(key + "Smoothing") ? tag.getDouble(key + "Smoothing") : 0.0;
		boolean locked = tag.contains(key + "Locked") && tag.getBoolean(key + "Locked");
		return new ControllerAxisSettings(angleMode, target, mode, smoothing, locked);
	}
}
