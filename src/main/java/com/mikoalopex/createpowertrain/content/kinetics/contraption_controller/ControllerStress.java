package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

/** Stress and speed rules for the contraption controller. */
public final class ControllerStress {
	/** Create's mechanical bearing impact in SU/RPM. */
	public static final double MECHANICAL_BEARING_IMPACT = 4.0;
	/** The controller has two independent axes, so it draws twice the bearing impact. */
	public static final double CONTROLLER_IMPACT = 2.0 * MECHANICAL_BEARING_IMPACT;
	public static final double DEFAULT_CREATIVE_RPM = ControllerMotion.SpeedPolicy.DEFAULT_CREATIVE_RPM;
	public static final double MAX_CREATIVE_RPM = ControllerMotion.SpeedPolicy.MAX_CREATIVE_RPM;

	private ControllerStress() {
	}

	public static double impact(boolean creative) {
		return creative ? 0.0 : CONTROLLER_IMPACT;
	}

	/**
	 * Converts RPM to degrees per second with Create's own angular conversion,
	 * including the 20 ticks per second factor used by kinetic block entities.
	 */
	public static double degreesPerSecond(double rpm) {
		if (!Double.isFinite(rpm))
			return 0.0;
		return Math.abs((double) KineticBlockEntity.convertToAngular((float) rpm) * ControllerMotion.TICKS_PER_SECOND);
	}

	public static double effectiveRpm(boolean creative, float inputRpm, double creativeRpm) {
		return new ControllerMotion.SpeedPolicy(creative, inputRpm, creativeRpm).effectiveRpm();
	}
}
