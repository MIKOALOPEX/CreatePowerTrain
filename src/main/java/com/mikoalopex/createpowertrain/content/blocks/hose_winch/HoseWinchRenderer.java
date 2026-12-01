package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.PhysicalHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.PhysicalHoseRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Renders the native physical hose and a fixed drum with an independently rotating half shaft. */
public final class HoseWinchRenderer extends PhysicalHoseRenderer {
    public static final PartialModel SHAFT = PartialModel.of(CreatePowertrain.path("block/physical_hose_winch/shaft"));
    public static final PartialModel ROD = PartialModel.of(CreatePowertrain.path("block/physical_hose_winch/rod"));
    public static final PartialModel HOSE = PartialModel.of(CreatePowertrain.path("block/physical_hose_winch/hose"));
    public HoseWinchRenderer(BlockEntityRendererProvider.Context context) { super(context); }
    @Override protected void renderSafe(PhysicalHoseBlockEntity be, float partial, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        super.renderSafe(be, partial, pose, buffers, light, overlay);
        var state = be.getBlockState();
        var model = state.getValue(HoseWinchBlock.CONNECTED) ? HOSE : ROD;
        CachedBuffers.partialFacing(model, state, state.getValue(HoseWinchBlock.FACING).getOpposite())
            .light(light).overlay(overlay).renderInto(pose, buffers.getBuffer(RenderType.cutoutMipped()));
        KineticBlockEntityRenderer.renderRotatingBuffer(be,
            CachedBuffers.partialFacing(SHAFT, state, state.getValue(HoseWinchBlock.FACING).getOpposite()),
            pose, buffers.getBuffer(RenderType.cutoutMipped()), light);
    }
}
