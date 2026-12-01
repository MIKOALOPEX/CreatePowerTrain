package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.List;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.LoadingModList;

/** Motion policy checks for both axes, full-angle wrapping and creative/Kinetic speed. */
public final class ControllerMotionTest {
	private static final double EPS = 1.0E-4;

	public static void main(String[] args) {
		bootstrap();
		check(close(ControllerStress.degreesPerSecond(32.0), 192.0), "32 RPM native conversion");
		check(close(ControllerStress.degreesPerSecond(16.0), 96.0), "16 RPM native conversion");
		check(close(ControllerStress.impact(false), 8.0), "Survival impact is two bearings");
		check(close(ControllerStress.impact(true), 0.0), "Creative impact is zero");
		check(close(ControllerStress.MECHANICAL_BEARING_IMPACT, 4.0), "Native bearing impact");

		ControllerMotion.SpeedPolicy creative = ControllerMotion.SpeedPolicy.creative(0.0F);
		check(close(creative.effectiveRpm(), 32.0), "Creative fallback RPM");
		check(close(creative.maxDegreesPerSecond(), 192.0), "Creative fallback speed");
		ControllerMotion.SpeedPolicy survivalIdle = ControllerMotion.SpeedPolicy.survival(0.0F);
		check(close(survivalIdle.maxDegreesPerSecond(), 0.0), "Survival idle speed");
		ControllerMotion.SpeedPolicy creativeInput = ControllerMotion.SpeedPolicy.creative(16.0F);
		check(close(creativeInput.effectiveRpm(), 16.0), "Creative follows input");
		ControllerMotion.SpeedPolicy configurable = new ControllerMotion.SpeedPolicy(true, 0.0F, 64.0);
		check(close(configurable.maxDegreesPerSecond(), 384.0), "Creative RPM configurable");

		ControllerAxisSettings angleYaw = new ControllerAxisSettings(true, 90.0,
			ControllerMotionMode.CONSTANT, 0.0, false);
		ControllerSettings settings = new ControllerSettings(angleYaw, angleYaw);
		ControllerMotion.Pose first = ControllerMotion.step(ControllerMotion.Pose.ZERO, settings, creative,
			ControllerMotion.STEP_SECONDS);
		check(close(first.yaw(), 9.6), "One tick at 32 RPM");
		check(close(first.pitch(), 9.6), "Both axes step independently");
		ControllerMotion.Pose arrived = first;
		for (int i = 0; i < 9; i++)
			arrived = ControllerMotion.step(arrived, settings, creative, ControllerMotion.STEP_SECONDS);
		check(close(arrived.yaw(), 90.0), "Angle target reached");
		check(close(arrived.pitch(), 90.0), "Pitch target reached");

		ControllerAxisSettings target180 = new ControllerAxisSettings(true, 180.0,
			ControllerMotionMode.CONSTANT, 0.0, false);
		ControllerMotion.Pose wrapped = ControllerMotion.step(ControllerMotion.Pose.ZERO,
			new ControllerSettings(target180, target180), creative, ControllerMotion.STEP_SECONDS);
		check(close(wrapped.yaw(), -9.6), "Angle half-turn uses shortest path");

		ControllerAxisSettings speedYaw = new ControllerAxisSettings(false, 100.0,
			ControllerMotionMode.CONSTANT, 0.0, false);
		ControllerMotion.Pose speedStep = ControllerMotion.step(ControllerMotion.Pose.ZERO,
			new ControllerSettings(speedYaw, speedYaw), creative, ControllerMotion.STEP_SECONDS);
		check(close(speedStep.yaw(), 5.0), "Speed target is degrees per second");

		ControllerAxisSettings locked = angleYaw.withLocked(true);
		ControllerMotion.Pose lockedStep = ControllerMotion.step(new ControllerMotion.Pose(20.0, -20.0),
			new ControllerSettings(locked, locked), creative, ControllerMotion.STEP_SECONDS);
		check(close(lockedStep.yaw(), 20.0), "Lock holds yaw");
		check(close(lockedStep.pitch(), -20.0), "Lock holds pitch");

		ControllerAxisSettings smooth = new ControllerAxisSettings(true, 90.0,
			ControllerMotionMode.SMOOTH, 0.05, false);
		ControllerMotion.Pose smoothStep = ControllerMotion.step(ControllerMotion.Pose.ZERO,
			new ControllerSettings(smooth, smooth), creative, ControllerMotion.STEP_SECONDS);
		check(smoothStep.yaw() > 0.0 && smoothStep.yaw() < 9.6, "Smooth mode is slower than constant");

		ControllerMotion.Pose noPower = ControllerMotion.step(new ControllerMotion.Pose(12.0, 34.0),
			settings, survivalIdle, ControllerMotion.STEP_SECONDS);
		check(close(noPower.yaw(), 12.0), "Unpowered holds yaw");
		check(close(noPower.pitch(), 34.0), "Unpowered holds pitch");

		ControllerMotion.AxisSpeed measured = ControllerMotion.speed(ControllerMotion.Pose.ZERO,
			new ControllerMotion.Pose(9.6, -9.6), ControllerMotion.STEP_SECONDS);
		check(close(measured.yaw(), 192.0), "Measured yaw speed");
		check(close(measured.pitch(), -192.0), "Measured pitch speed");
		check(close(ControllerMotion.wrapDegrees(190.0), -170.0), "Wrap positive");
		check(close(ControllerMotion.wrapDegrees(-190.0), 170.0), "Wrap negative");
		check(close(ControllerMotion.wrapDegrees(180.0), -180.0), "Half-turn canonical");
		System.out.println("ControllerMotion: RPM conversion, stress, both axes, full-angle wrap, lock, smooth and idle passed");
	}

	private static void bootstrap() {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < EPS;
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}
}
