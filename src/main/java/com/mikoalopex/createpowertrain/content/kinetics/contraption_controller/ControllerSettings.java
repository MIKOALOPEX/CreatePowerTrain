package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import net.minecraft.nbt.CompoundTag;

/** Immutable per-axis configuration for both controller axes. */
public record ControllerSettings(ControllerAxisSettings yaw, ControllerAxisSettings pitch) {

	public static final ControllerSettings DEFAULT = new ControllerSettings(
		ControllerAxisSettings.DEFAULT, ControllerAxisSettings.DEFAULT);

	public ControllerSettings {
		yaw = yaw == null ? ControllerAxisSettings.DEFAULT : yaw;
		pitch = pitch == null ? ControllerAxisSettings.DEFAULT : pitch;
	}

	public ControllerAxisSettings axis(ControllerAxis axis) {
		return axis == ControllerAxis.PITCH ? pitch : yaw;
	}

	public ControllerSettings withAxis(ControllerAxis axis, ControllerAxisSettings value) {
		ControllerAxisSettings next = value == null ? ControllerAxisSettings.DEFAULT : value;
		return axis == ControllerAxis.PITCH ? new ControllerSettings(yaw, next) : new ControllerSettings(next, pitch);
	}

	public void save(CompoundTag tag) {
		CompoundTag yawTag = new CompoundTag();
		yaw.save(yawTag, "");
		CompoundTag pitchTag = new CompoundTag();
		pitch.save(pitchTag, "");
		tag.put("ControllerYaw", yawTag);
		tag.put("ControllerPitch", pitchTag);
	}

	public static ControllerSettings load(CompoundTag tag) {
		return new ControllerSettings(
			ControllerAxisSettings.load(tag.getCompound("ControllerYaw"), ""),
			ControllerAxisSettings.load(tag.getCompound("ControllerPitch"), ""));
	}
}
