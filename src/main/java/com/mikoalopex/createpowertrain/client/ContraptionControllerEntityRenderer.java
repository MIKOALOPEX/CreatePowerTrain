package com.mikoalopex.createpowertrain.client;

import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;

import com.mikoalopex.createpowertrain.content.kinetics.contraption_controller.ContraptionControllerEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;

/** Vanilla/Flywheel fallback renderer for the two-axis controller contraption. */
public class ContraptionControllerEntityRenderer extends ContraptionEntityRenderer<ContraptionControllerEntity> {
	public ContraptionControllerEntityRenderer(Context context) {
		super(context);
	}
}
