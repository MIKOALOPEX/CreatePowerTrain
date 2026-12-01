package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

/** One consistent per-axis sample for the GUI and external APIs. */
public record ControllerAxisReading(double angle, double speed, boolean locked) {
	public static final ControllerAxisReading EMPTY = new ControllerAxisReading(0.0, 0.0, false);

	public ControllerAxisReading {
		angle = Double.isFinite(angle) ? ControllerMotion.wrapDegrees(angle) : 0.0;
		speed = Double.isFinite(speed) ? speed : 0.0;
	}
}
