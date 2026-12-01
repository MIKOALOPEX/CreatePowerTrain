package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.List;
import java.util.Map;

import com.mikoalopex.createpowertrain.integration.computercraft.ControllerPeripheral;
import com.mikoalopex.createpowertrain.integration.synaxis.ControllerPlantPort;
import com.verr1.synaxis.foundation.cimulink.core.signal.SignalType;

import dan200.computercraft.api.lua.LuaException;
import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.LoadingModList;

/** Contract checks for the CC peripheral and Synaxis plant port. */
public final class ControllerIntegrationTest {
	public static void main(String[] args) throws Exception {
		bootstrap();
		FakeAccess access = new FakeAccess();
		ControllerPeripheral peripheral = new ControllerPeripheral(access);
		check(peripheral.getType().equals("createpowertrain:contraption_controller"), "Peripheral type");
		check(peripheral.setYawTarget(45.0), "Set yaw target");
		check(peripheral.setPitchTarget(-30.0), "Set pitch target");
		check(close(access.settings.yaw().target(), 45.0), "Peripheral yaw target stored");
		check(close(access.settings.pitch().target(), -30.0), "Peripheral pitch target stored");
		check(peripheral.setYawAngleMode(false), "Set yaw speed mode");
		check(peripheral.setPitchLock(true), "Set pitch lock");
		check(peripheral.setYawSmooth(true), "Set yaw smooth");
		check(peripheral.setPitchSmoothing(0.4), "Set pitch smoothing");
		check(!access.settings.yaw().angleMode(), "Peripheral yaw mode stored");
		check(close(access.settings.yaw().target(), 45.0), "Mode switch preserves yaw target");
		check(access.settings.pitch().locked(), "Peripheral pitch lock stored");
		check(access.settings.yaw().motionMode() == ControllerMotionMode.SMOOTH, "Peripheral yaw smooth stored");
		check(close(access.settings.pitch().smoothing(), 0.4), "Peripheral pitch smoothing stored");
		check(peripheral.assemble(), "Peripheral assemble");
		check(access.assembledCount == 1, "Assemble delegated");
		check(peripheral.disassemble(), "Peripheral disassemble");
		check(access.disassembledCount == 1, "Disassemble delegated");

		Map<String, Object> state = peripheral.getState();
		check(state.containsKey("yaw") && state.containsKey("pitch"), "State axes");
		@SuppressWarnings("unchecked")
		Map<String, Object> yaw = (Map<String, Object>) state.get("yaw");
		check(yaw.containsKey("angle") && yaw.containsKey("target"), "Yaw fields");
		check(close((double) yaw.get("target"), 45.0), "Yaw state target after mode switch");

		check(ControllerPlantPort.SCHEMA.hasInput(ControllerPlantPort.YAW_TARGET), "Synaxis yaw target input");
		check(ControllerPlantPort.SCHEMA.hasInput(ControllerPlantPort.PITCH_TARGET), "Synaxis pitch target input");
		check(ControllerPlantPort.SCHEMA.hasOutput(ControllerPlantPort.YAW_ANGLE), "Synaxis yaw angle output");
		check(ControllerPlantPort.SCHEMA.hasOutput(ControllerPlantPort.CONNECTED), "Synaxis connected output");
		check(ControllerPlantPort.SCHEMA.input(ControllerPlantPort.YAW_TARGET).type() == SignalType.REAL,
			"Synaxis yaw target type");
		check(ControllerPlantPort.SCHEMA.output(ControllerPlantPort.YAW_LOCKED).type() == SignalType.BOOLEAN,
			"Synaxis yaw locked type");

		ControllerPlantState plant = new ControllerPlantState();
		plant.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.SET_TARGET,
			ControllerAxis.YAW, 12.0, false));
		plant.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.SET_SMOOTH,
			ControllerAxis.PITCH, 0.0, true));
		plant.enqueue(new ControllerPlantState.Command(ControllerPlantState.Action.ASSEMBLE, null, 0.0, true));
		int applied = plant.drain(access);
		check(applied == 3, "Plant queue drained");
		check(close(access.settings.yaw().target(), 12.0), "Plant target applied");
		check(access.settings.pitch().motionMode() == ControllerMotionMode.SMOOTH, "Plant smooth applied");
		check(access.assembledCount == 2, "Plant assemble applied");

		access.available = false;
		try {
			peripheral.getState();
			throw new AssertionError("Unavailable peripheral must fail");
		} catch (LuaException expected) {
			// Expected.
		}
		System.out.println("ControllerIntegration: CC methods, Synaxis schema and queued input contract passed");
	}

	private static void bootstrap() {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < 1.0E-6;
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}

	private static final class FakeAccess implements ControllerAccess {
		private ControllerSettings settings = ControllerSettings.DEFAULT;
		private ControllerReadings readings = new ControllerReadings(
			new ControllerAxisReading(10.0, 20.0, false), new ControllerAxisReading(-10.0, -20.0, true),
			true, true, true, false, 32.0F, 8.0);
		private boolean available = true;
		private int assembledCount;
		private int disassembledCount;

		@Override
		public boolean available() {
			return available;
		}

		@Override
		public ControllerSettings settings() {
			return settings;
		}

		@Override
		public ControllerReadings readings() {
			return readings;
		}

		@Override
		public boolean applyAxisSettings(ControllerAxis axis, ControllerAxisSettings value) {
			settings = settings.withAxis(axis, value);
			return true;
		}

		@Override
		public boolean assemble() {
			assembledCount++;
			return true;
		}

		@Override
		public boolean disassemble() {
			disassembledCount++;
			return true;
		}
	}
}
