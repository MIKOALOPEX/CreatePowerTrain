package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

/** One consistent controller snapshot used by the GUI and both peripheral adapters. */
public record ControllerReadings(ControllerAxisReading yaw, ControllerAxisReading pitch,
		boolean assembled, boolean connected, boolean powered, boolean creative,
		float inputRpm, double stressImpact) {

	public static final ControllerReadings EMPTY = new ControllerReadings(
		ControllerAxisReading.EMPTY, ControllerAxisReading.EMPTY, false, false, false, false, 0.0F, 0.0);

	public ControllerReadings {
		yaw = yaw == null ? ControllerAxisReading.EMPTY : yaw;
		pitch = pitch == null ? ControllerAxisReading.EMPTY : pitch;
		inputRpm = Float.isFinite(inputRpm) ? inputRpm : 0.0F;
		stressImpact = Double.isFinite(stressImpact) ? stressImpact : 0.0;
	}

	public ControllerAxisReading axis(ControllerAxis axis) {
		return axis == ControllerAxis.PITCH ? pitch : yaw;
	}
}
