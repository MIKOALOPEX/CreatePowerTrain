package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Thread-safe input queue and output snapshot for the Synaxis plant port. The
 * port may be called from a different thread than the server tick; commands are
 * queued and only applied by the block entity on the game thread.
 */
public final class ControllerPlantState {
	public enum Action {
		SET_TARGET,
		SET_ANGLE_MODE,
		SET_LOCKED,
		SET_SMOOTH,
		SET_SMOOTHING,
		ASSEMBLE,
		DISASSEMBLE
	}

	public record Command(Action action, ControllerAxis axis, double value, boolean flag) {
		public Command {
			Objects.requireNonNull(action, "action");
		}
	}

	private final ConcurrentLinkedQueue<Command> pending = new ConcurrentLinkedQueue<>();
	private volatile ControllerReadings readings = ControllerReadings.EMPTY;

	public void enqueue(Command command) {
		if (command == null)
			return;
		if ((command.action() == Action.SET_TARGET || command.action() == Action.SET_SMOOTHING)
			&& !Double.isFinite(command.value()))
			return;
		pending.add(command);
	}

	public int drain(ControllerAccess access) {
		if (access == null)
			return 0;
		int applied = 0;
		Command command;
		while ((command = pending.poll()) != null) {
			ControllerSettings settings = access.settings();
			ControllerAxis axis = command.axis() == null ? ControllerAxis.YAW : command.axis();
			ControllerAxisSettings axisSettings = settings.axis(axis);
			boolean changed = switch (command.action()) {
				case SET_TARGET -> access.applyAxisSettings(axis, axisSettings.withTarget(command.value()));
				case SET_ANGLE_MODE -> access.applyAxisSettings(axis, axisSettings.withAngleMode(command.flag()));
				case SET_LOCKED -> access.applyAxisSettings(axis, axisSettings.withLocked(command.flag()));
				case SET_SMOOTH -> access.applyAxisSettings(axis, axisSettings.withMotionMode(
					command.flag() ? ControllerMotionMode.SMOOTH : ControllerMotionMode.CONSTANT));
				case SET_SMOOTHING -> access.applyAxisSettings(axis, axisSettings.withSmoothing(command.value()));
				case ASSEMBLE -> access.assemble();
				case DISASSEMBLE -> access.disassemble();
			};
			if (changed)
				applied++;
		}
		return applied;
	}

	public void publish(ControllerReadings value) {
		readings = value == null ? ControllerReadings.EMPTY : value;
	}

	public ControllerReadings readings() {
		return readings;
	}

	public void clear() {
		pending.clear();
		readings = ControllerReadings.EMPTY;
	}
}
