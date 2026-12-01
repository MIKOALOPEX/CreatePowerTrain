package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.mikoalopex.createpowertrain.client.ControllerVisualRegistration;

import dev.engine_room.flywheel.api.visual.EntityVisual;
import dev.engine_room.flywheel.api.visualization.EntityVisualizer;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.minecraft.SharedConstants;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.loading.LoadingModList;
import sun.misc.Unsafe;

/** Verifies the real Flywheel visualizer registration seam for the contraption entity. */
public final class ControllerVisualRegistrationTest {
	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();

		if (!EntityVisual.class.isAssignableFrom(
			com.simibubi.create.content.contraptions.render.ContraptionVisual.class))
			throw new AssertionError("ContraptionVisual is not a Flywheel entity visual");

		AtomicReference<EntityType<?>> capturedType = new AtomicReference<>();
		AtomicReference<EntityVisualizer<?>> capturedVisualizer = new AtomicReference<>();
		ControllerVisualRegistration.registerUnchecked(EntityType.ARMOR_STAND,
			new ControllerVisualRegistration.Registrar() {
				@Override
				public <T extends Entity> void set(EntityType<T> type, EntityVisualizer<? super T> visualizer) {
					capturedType.set(type);
					capturedVisualizer.set(visualizer);
				}
			});

		if (capturedType.get() != EntityType.ARMOR_STAND)
			throw new AssertionError("registration did not receive the exact entity type");
		EntityVisualizer<?> visualizer = capturedVisualizer.get();
		if (!(visualizer instanceof SimpleEntityVisualizer<?>))
			throw new AssertionError("registration did not receive SimpleEntityVisualizer");
		ContraptionControllerEntity probe = allocateController();
		if (((SimpleEntityVisualizer) visualizer).skipVanillaRender(probe))
			throw new AssertionError("Contraption visual must preserve the vanilla fallback renderer");
		System.out.println("ControllerVisualRegistration: exact entity type, SimpleEntityVisualizer and vanilla fallback captured");
	}

	private static ContraptionControllerEntity allocateController() throws Exception {
		Field field = Unsafe.class.getDeclaredField("theUnsafe");
		field.setAccessible(true);
		Unsafe unsafe = (Unsafe) field.get(null);
		return (ContraptionControllerEntity) unsafe.allocateInstance(ContraptionControllerEntity.class);
	}
}
