package com.mikoalopex.createpowertrain.client;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import dev.engine_room.flywheel.api.visualization.EntityVisualizer;
import dev.engine_room.flywheel.api.visualization.VisualizerRegistry;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** Registers Create's native Flywheel contraption visual for our entity type. */
public final class ControllerVisualRegistration {
	/**
	 * Test seam: production supplies VisualizerRegistry::setVisualizer. A fake
	 * registrar lets the regression assert the exact entity type and visualizer
	 * without booting Flywheel's mixin-based EntityType extension.
	 */
	@FunctionalInterface
	public interface Registrar {
		<T extends Entity> void set(EntityType<T> type, EntityVisualizer<? super T> visualizer);
	}

	private ControllerVisualRegistration() {
	}

	public static void register(EntityType<? extends AbstractContraptionEntity> type) {
		registerTyped(type, VisualizerRegistry::setVisualizer);
	}

	static <T extends AbstractContraptionEntity> void registerTyped(EntityType<T> type, Registrar registrar) {
		SimpleEntityVisualizer<T> visualizer =
			new SimpleEntityVisualizer<>(com.simibubi.create.content.contraptions.render.ContraptionVisual::new, entity -> false);
		registrar.set(type, visualizer);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public static void registerUnchecked(EntityType<?> type, Registrar registrar) {
		registerTyped((EntityType) type, registrar);
	}
}
