package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.List;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.loading.LoadingModList;

/** Configuration and NBT checks for both independent axes. */
public final class ControllerSettingsTest {
	public static void main(String[] args) {
		bootstrap();
		ControllerAxisSettings defaults = ControllerAxisSettings.DEFAULT;
		check(defaults.angleMode(), "Angle mode default");
		check(close(defaults.target(), 0.0), "Default target");
		check(defaults.motionMode() == ControllerMotionMode.CONSTANT, "Default motion mode");
		check(close(defaults.smoothing(), 0.0), "Default smoothing");

		ControllerAxisSettings wrapped = defaults.withTarget(190.0);
		check(close(wrapped.target(), -170.0), "Angle target wraps");
		ControllerAxisSettings speed = defaults.withAngleMode(false).withTarget(5000.0);
		check(close(speed.target(), ControllerAxisSettings.MAX_TARGET_SPEED), "Speed target clamps");
		check(close(defaults.withSmoothing(-2.0).smoothing(), 0.0), "Smoothing lower clamp");
		check(close(defaults.withSmoothing(2.0).smoothing(), 1.0), "Smoothing upper clamp");
		check(close(defaults.withTarget(45.0).withAngleMode(false).target(), 45.0),
			"Mode switch preserves target");

		ControllerSettings both = new ControllerSettings(
			new ControllerAxisSettings(true, 45.0, ControllerMotionMode.SMOOTH, 0.5, false),
			new ControllerAxisSettings(false, -120.0, ControllerMotionMode.CONSTANT, 0.0, true));
		check(close(both.yaw().target(), 45.0), "Yaw target");
		check(close(both.pitch().target(), -120.0), "Pitch target");
		check(both.pitch().locked(), "Pitch lock");

		CompoundTag tag = new CompoundTag();
		both.save(tag);
		ControllerSettings loaded = ControllerSettings.load(tag);
		check(loaded.equals(both), "Settings NBT round trip");

		CompoundTag corrupt = new CompoundTag();
		corrupt.putDouble("ControllerYaw.Target", Double.NaN);
		corrupt.putDouble("ControllerPitch.Smoothing", Double.POSITIVE_INFINITY);
		ControllerSettings safe = ControllerSettings.load(corrupt);
		check(Double.isFinite(safe.yaw().target()), "Corrupt target sanitized");
		check(close(safe.pitch().smoothing(), 0.0), "Corrupt smoothing sanitized");

		check(ControllerAxis.byId("pitch") == ControllerAxis.PITCH, "Axis id");
		check(close(ControllerAxisSettings.load(new CompoundTag(), "missing").target(), 0.0), "Missing axis defaults");
		System.out.println("ControllerSettings: defaults, wrapping, clamping, independent axes and NBT passed");
	}

	private static void bootstrap() {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < 1.0E-6;
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}
}
