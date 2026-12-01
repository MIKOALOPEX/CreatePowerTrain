package com.mikoalopex.createpowertrain.integration.synaxis;

import java.util.Optional;

import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ContraptionControllerBlockEntity;
import com.verr1.synaxis.foundation.cimulink.game.body.PlantPortProviders;

import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registers the controller with Synaxis's native external-device provider. */
public final class ControllerPlantIntegration {
	private ControllerPlantIntegration() {
	}

	public static void register(BlockEntityType<ContraptionControllerBlockEntity> type) {
		PlantPortProviders.register(type, (blockEntity, endpoint, name) ->
			blockEntity instanceof ContraptionControllerBlockEntity controller
				? Optional.of(new ControllerPlantPort(controller, controller, controller.plantState(), endpoint, name))
				: Optional.empty());
	}
}
