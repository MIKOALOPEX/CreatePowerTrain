package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class GuidewayShaftRenderer extends KineticBlockEntityRenderer<GuidewayBlockEntity> {
    private static final PartialModel[] SHAFTS = {shaft("mid"), shaft("left"), shaft("right"), shaft("both")};

    public GuidewayShaftRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    private static PartialModel shaft(String variant) {
        return PartialModel.of(CreatePowertrain.path("block/linear_guideway/shaft_" + variant));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        for (PartialModel model : SHAFTS) event.register(ModelResourceLocation.standalone(model.modelLocation()));
    }

    @Override
    protected void renderSafe(GuidewayBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        GuidewaySliderRenderer.renderEmbeddedHead(be, pose, buffers, light, overlay);
        var state = be.getBlockState();
        if (!state.getValue(GuidewayBlock.SHAFT)) return;
        Direction facing = state.getValue(GuidewayBlock.FACING);
        float angle = getAngleForBe(be, be.getBlockPos(), facing.getAxis()) * facing.getAxisDirection().getStep();
        pose.pushPose();
        pose.translate(.5, .5, .5);
        switch (facing) {
            case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
            case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
            case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
            case UP -> pose.mulPose(Axis.XP.rotationDegrees(-90));
            case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        pose.mulPose(Axis.ZP.rotation(angle));
        pose.translate(-.5, -.5, -.5);
        CachedBuffers.partial(SHAFTS[state.getValue(GuidewayBlock.SHAFT_ENDS)], state).light(light).overlay(overlay)
            .renderInto(pose, buffers.getBuffer(RenderType.cutoutMipped()));
        pose.popPose();
    }
}
