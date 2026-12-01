package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import com.mikoalopex.createpowertrain.PartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;

/** Renders the moving head and the variable-length bellows boot. */
public final class ContraptionControllerRenderer extends SmartBlockEntityRenderer<ContraptionControllerBlockEntity> {
	public ContraptionControllerRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(ContraptionControllerBlockEntity blockEntity, float partialTicks, PoseStack pose,
			MultiBufferSource buffers, int light, int overlay) {
		ControllerMotion.Pose current = blockEntity.attachedContraption()
			.map(entity -> new ControllerMotion.Pose(entity.yawDegrees(partialTicks), entity.pitchDegrees(partialTicks)))
			.orElseGet(() -> blockEntity.renderPose(partialTicks));
		ControllerOrientation.Basis basis = ControllerOrientation.basis(blockEntity.facing());
		ControllerOrientation.HeadTransform transform = ControllerOrientation.headTransform(basis,
			current.yaw(), current.pitch());
		Vec3 shift = blockEntity.anchorTranslation(current.yaw(),current.pitch());
		transform = new ControllerOrientation.HeadTransform(transform.translation().add(shift.x,shift.y,shift.z),transform.rotation());
		pose.pushPose();
		apply(pose, transform);
		CachedBuffers.partial(PartialModels.CONTROLLER_HEAD, blockEntity.getBlockState())
			.light(light).overlay(overlay)
			.renderInto(pose, buffers.getBuffer(RenderType.cutoutMipped()));
		pose.popPose();

		int limit = com.mikoalopex.createpowertrain.ClientConfig.controllerBellowsMaxOffset;
		if (!blockEntity.offsetsWithinBellowsRange(limit)
			|| Math.max(Math.abs(shift.x), Math.max(Math.abs(shift.y), Math.abs(shift.z))) > limit)
			return;
		ControllerBellowsRenderer.renderConnected(pose, buffers,
			ControllerOrientation.basePoint(), transform.apply(ControllerOrientation.headBottomSource()),
			basis.rotation(), transform.rotation(), light, 0xFFFFFFFF);
	}

	private static void apply(PoseStack pose, ControllerOrientation.HeadTransform transform) {
		ControllerOrientation.Rotation rotation = transform.rotation();
		Vector3d translation = transform.translation();
		pose.mulPose(new Matrix4f(
			(float) rotation.xx(), (float) rotation.yx(), (float) rotation.zx(), 0.0F,
			(float) rotation.xy(), (float) rotation.yy(), (float) rotation.zy(), 0.0F,
			(float) rotation.xz(), (float) rotation.yz(), (float) rotation.zz(), 0.0F,
			(float) translation.x, (float) translation.y, (float) translation.z, 1.0F));
	}

	private static Vec3 toVec(Vector3d value) {
		return new Vec3(value.x, value.y, value.z);
	}

	@Override
	public AABB getRenderBoundingBox(ContraptionControllerBlockEntity blockEntity) {
		return blockEntity.getRenderBoundingBox();
	}

	@Override
	public boolean shouldRenderOffScreen(ContraptionControllerBlockEntity blockEntity) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}
