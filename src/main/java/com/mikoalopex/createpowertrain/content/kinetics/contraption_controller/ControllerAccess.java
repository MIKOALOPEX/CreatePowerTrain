package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

/**
 * Narrow adapter implemented by the block entity. Peripheral and GUI code use
 * this interface instead of reaching into the block entity internals.
 */
public interface ControllerAccess {
	boolean available();

	ControllerSettings settings();

	ControllerReadings readings();

	boolean applyAxisSettings(ControllerAxis axis, ControllerAxisSettings settings);

	boolean assemble();

	boolean disassemble();
}
