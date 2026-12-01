package com.mikoalopex.createpowertrain.integration.computercraft;

import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ContraptionControllerBlockEntity;

import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Loaded only when ComputerCraft is present. */
public final class ComputerCraftControllerCompat {
	private ComputerCraftControllerCompat() {
	}

	public static void register(RegisterCapabilitiesEvent event,
			BlockEntityType<ContraptionControllerBlockEntity> type) {
		event.registerBlockEntity(PeripheralCapability.get(), type,
			(controller, side) -> new ControllerPeripheral(controller));
	}
}
