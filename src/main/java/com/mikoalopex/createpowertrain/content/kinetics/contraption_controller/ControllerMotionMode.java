package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

/** Motion policy for one controller axis. */
public enum ControllerMotionMode {
	CONSTANT,
	SMOOTH;

	public static ControllerMotionMode byName(String name) {
		return SMOOTH.name().equals(name) ? SMOOTH : CONSTANT;
	}
}
