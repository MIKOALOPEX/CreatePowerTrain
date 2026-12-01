package com.mikoalopex.createpowertrain.content.kinetics.starter;

import com.mikoalopex.createpowertrain.PartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public final class StarterRenderer extends KineticBlockEntityRenderer<StarterBlockEntity> {
 public StarterRenderer(BlockEntityRendererProvider.Context context) { super(context); }
 @Override
 protected void renderSafe(StarterBlockEntity be, float partialTicks,
   com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
   int light, int overlay) {
  // This renderer owns the shaft; no Flywheel visual is registered for this block.
  renderRotatingBuffer(be, getRotatedModel(be, be.getBlockState()), pose,
    buffers.getBuffer(net.minecraft.client.renderer.RenderType.cutoutMipped()), light);
 }
 @Override protected SuperByteBuffer getRotatedModel(StarterBlockEntity be, BlockState state) {
  return CachedBuffers.partialFacing(PartialModels.STARTER_SHAFT, be.getBlockState(), be.getBlockState().getValue(StarterBlock.FACING));
 }
}
