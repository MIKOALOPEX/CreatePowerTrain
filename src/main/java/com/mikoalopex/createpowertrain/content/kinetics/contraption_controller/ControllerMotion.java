package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

/**
 * Kinematic motion policy shared by the server and the client prediction. The
 * policy knows nothing about the contraption pivot: it only moves two
 * independent angles towards their configured targets.
 */
public final class ControllerMotion {
	public static final double TICKS_PER_SECOND = 20.0;
	public static final double STEP_SECONDS = 1.0 / TICKS_PER_SECOND;
	public static final double MAX_STEP_SECONDS = 0.25;

	private ControllerMotion() {
	}

	public record Pose(double yaw, double pitch) {
		public static final Pose ZERO = new Pose(0.0, 0.0);

		public Pose {
			yaw = wrapDegrees(yaw);
			pitch = wrapDegrees(pitch);
		}
	}

	public record AxisSpeed(double yaw, double pitch) {
		public static final AxisSpeed ZERO = new AxisSpeed(0.0, 0.0);
	}

	/**
	 * Resolves the speed available to both axes. A creative controller uses its
	 * configured fallback only when the kinetic network provides no rotation;
	 * otherwise it uses the native Create RPM conversion unchanged.
	 */
	public record SpeedPolicy(boolean creative, float inputRpm, double creativeRpm) {
		public static final double DEFAULT_CREATIVE_RPM = 32.0;
		public static final double MAX_CREATIVE_RPM = 1024.0;

		public SpeedPolicy {
			if (!Float.isFinite(inputRpm))
				inputRpm = 0.0F;
			creativeRpm = Double.isFinite(creativeRpm)
				? Math.clamp(creativeRpm, 0.0, MAX_CREATIVE_RPM) : DEFAULT_CREATIVE_RPM;
		}

		public double effectiveRpm() {
			double input = Math.abs(inputRpm);
			return creative && input < 1.0E-4 ? creativeRpm : input;
		}

		public double maxDegreesPerSecond() {
			return ControllerStress.degreesPerSecond(effectiveRpm());
		}

		public static SpeedPolicy survival(float inputRpm) {
			return new SpeedPolicy(false, inputRpm, 0.0);
		}

		public static SpeedPolicy creative(float inputRpm) {
			return new SpeedPolicy(true, inputRpm, DEFAULT_CREATIVE_RPM);
		}
	}

	public static Pose step(Pose current, ControllerSettings settings, SpeedPolicy policy, double dtSeconds) {
		if (current == null)
			current = Pose.ZERO;
		if (settings == null)
			settings = ControllerSettings.DEFAULT;
		if (policy == null)
			return current;

		double dt = Double.isFinite(dtSeconds) ? Math.clamp(dtSeconds, 0.0, MAX_STEP_SECONDS) : 0.0;
		if (dt <= 0.0)
			return current;

		double maxDegrees = policy.maxDegreesPerSecond();
		if (!(maxDegrees > 0.0))
			return current;
		double maxStep = maxDegrees * dt;

		return new Pose(
			advance(current.yaw(), settings.yaw(), maxStep, dt),
			advance(current.pitch(), settings.pitch(), maxStep, dt));
	}

	private static double advance(double current, ControllerAxisSettings settings, double maxStep, double dt) {
		if (settings.locked())
			return wrapDegrees(current);
		if (settings.angleMode()) {
			double delta = shortestDelta(current, settings.target());
			if (Math.abs(delta) < 1.0E-9)
				return wrapDegrees(settings.target());
			double proposed;
			if (settings.motionMode() == ControllerMotionMode.SMOOTH && settings.smoothing() > 0.0) {
				double alpha = 1.0 - Math.exp(-settings.smoothing() * TICKS_PER_SECOND * dt);
				proposed = delta * alpha;
			} else {
				proposed = Math.copySign(maxStep, delta);
			}
			proposed = Math.clamp(proposed, -maxStep, maxStep);
			if (Math.abs(proposed) > Math.abs(delta))
				proposed = delta;
			return wrapDegrees(current + proposed);
		}

		double targetSpeed = Math.clamp(settings.target(), -maxStep / dt, maxStep / dt);
		return wrapDegrees(current + targetSpeed * dt);
	}

	public static AxisSpeed speed(Pose previous, Pose current, double dtSeconds) {
		if (previous == null || current == null || !(dtSeconds > 0.0))
			return AxisSpeed.ZERO;
		return new AxisSpeed(
			shortestDelta(previous.yaw(), current.yaw()) / dtSeconds,
			shortestDelta(previous.pitch(), current.pitch()) / dtSeconds);
	}

	/** Wraps to [-180, 180) and normalizes the negative zero produced by modulo. */
	public static double wrapDegrees(double degrees) {
		if (!Double.isFinite(degrees))
			return 0.0;
		double wrapped = degrees % 360.0;
		if (wrapped >= 180.0)
			wrapped -= 360.0;
		if (wrapped < -180.0)
			wrapped += 360.0;
		return wrapped == 0.0 ? 0.0 : wrapped;
	}

	public static double shortestDelta(double current, double target) {
		return wrapDegrees(wrapDegrees(target) - wrapDegrees(current));
	}
}
