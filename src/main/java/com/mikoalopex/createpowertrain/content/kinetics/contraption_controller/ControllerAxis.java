package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

/** The two independent rotational axes of a contraption controller. */
public enum ControllerAxis {
	YAW("yaw"),
	PITCH("pitch");

	private final String id;

	ControllerAxis(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public static ControllerAxis byId(String id) {
		return PITCH.id.equals(id) ? PITCH : YAW;
	}
}
