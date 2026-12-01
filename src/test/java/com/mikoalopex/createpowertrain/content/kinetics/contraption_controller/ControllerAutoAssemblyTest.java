package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.LoadingModList;
import sun.misc.Unsafe;

/** Speed-change activation checks for automatic controller assembly. */
public final class ControllerAutoAssemblyTest {
	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();

		ContraptionControllerBlockEntity controller = allocateController();
		controller.setSpeed(32.0F);
		controller.onSpeedChanged(0.0F);
		check(controller.shouldAutoAssembleNow(), "Positive speed requests assembly");
		controller.setSpeed(0.0F);
		controller.onSpeedChanged(32.0F);
		check(!controller.shouldAutoAssembleNow(), "Zero speed does not assemble");
		controller.setSpeed(-32.0F);
		controller.onSpeedChanged(0.0F);
		check(controller.shouldAutoAssembleNow(), "Negative speed requests assembly");
		System.out.println("ControllerAutoAssembly: actual BE onSpeedChanged gates assembly and zero speed holds");
	}

	private static ContraptionControllerBlockEntity allocateController() throws Exception {
		Field field = Unsafe.class.getDeclaredField("theUnsafe");
		field.setAccessible(true);
		Unsafe unsafe = (Unsafe) field.get(null);
		return (ContraptionControllerBlockEntity) unsafe.allocateInstance(ContraptionControllerBlockEntity.class);
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}
}
