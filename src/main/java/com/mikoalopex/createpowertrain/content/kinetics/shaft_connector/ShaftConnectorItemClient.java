package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.HosePlacementPreview;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = CreatePowertrain.MODID, value = Dist.CLIENT)
public final class ShaftConnectorItemClient {
    private ShaftConnectorItemClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = mc.player.getItemInHand(hand);
            if (!(stack.getItem() instanceof ShaftConnectorItem)) continue;
            var selection = ShaftConnectorItem.readSelection(stack);
            if (selection == null) continue;
            var first = ShaftConnectorItem.resolve(mc.level, selection);
            if (first == null) continue;
            if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            var target = mc.level.getBlockEntity(hit.getBlockPos()) instanceof ShaftConnectorBlockEntity connector
                ? connector : null;
            var context = new BlockPlaceContext(mc.player, hand, stack, hit);
            BlockPos targetPos = target == null ? context.getClickedPos() : target.getBlockPos();
            Vec3 targetLocal = target == null ? targetPos.getCenter().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(1.0/16))
                : target.localAnchor();
            Vec3 start = HosePlacementPreview.world(mc.level, first.getBlockPos(), first.localAnchor());
            Vec3 end = HosePlacementPreview.world(mc.level, hit.getBlockPos(), targetLocal);
            boolean valid = !first.getBlockPos().equals(targetPos)
                && start.distanceToSqr(end) <= Config.shaftConnectorMaxLength * (double) Config.shaftConnectorMaxLength
                && (target != null || context.canPlace());
            HosePlacementPreview.render(first.getBlockPos(), first.localAnchor(), hit.getBlockPos(), targetLocal,
                valid, HosePlacementPreview.targetColor(valid), "createpowertrain:shaft_connector_item");
            return;
        }
    }
}
