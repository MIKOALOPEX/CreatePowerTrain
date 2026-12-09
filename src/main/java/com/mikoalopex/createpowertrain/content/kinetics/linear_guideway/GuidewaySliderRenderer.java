package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.IRotate;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public final class GuidewaySliderRenderer extends KineticBlockEntityRenderer<GuidewaySliderEntity> {
    public GuidewaySliderRenderer(BlockEntityRendererProvider.Context context) { super(context); }

    @Override
    protected void renderSafe(GuidewaySliderEntity be, float partial, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.getValue(GuidewaySliderBlock.HEAD_SHAFT)) return;
        Direction top = GuidewaySliderBlock.headDirection(state);
        renderHead(state, top, getAngleForBe(be, be.getBlockPos(), top.getAxis()), pose, buffers, light, overlay);
    }

    static void renderEmbeddedHead(GuidewayBlockEntity be, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        BlockState state = be.getBlockState();
        if (state.getValue(GuidewayBlock.SLIDER) != GuidewayBlock.SHAFT_SLIDER) return;
        Direction top = GuidewaySliderBlock.headDirection(state);
        float angle = 0;
        var adjacent = be.getBlockPos().relative(top);
        if (be.getLevel().getBlockEntity(adjacent) instanceof KineticBlockEntity input
                && input.getBlockState().getBlock() instanceof IRotate rotating
                && rotating.getRotationAxis(input.getBlockState()) == top.getAxis()
                && rotating.hasShaftTowards(be.getLevel(), adjacent, input.getBlockState(), top.getOpposite()))
            angle = getAngleForBe(input, adjacent, top.getAxis());
        renderHead(state, top, angle, pose, buffers, light, overlay);
    }

    private static void renderHead(BlockState state, Direction top, float angle, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(.5, .5, .5);
        switch (top) {
            case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
            case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
            case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
            case UP -> pose.mulPose(Axis.XP.rotationDegrees(-90));
            case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        pose.mulPose(Axis.ZP.rotation(angle * top.getAxisDirection().getStep()));
        pose.translate(-.5, -.5, -.5);
        CachedBuffers.partial(AllPartialModels.SHAFT_HALF, state).light(light).overlay(overlay)
            .renderInto(pose, buffers.getBuffer(RenderType.cutoutMipped()));
        pose.popPose();
    }
}
