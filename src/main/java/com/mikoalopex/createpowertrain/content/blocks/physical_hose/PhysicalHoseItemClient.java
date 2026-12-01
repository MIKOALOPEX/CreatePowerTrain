package com.mikoalopex.createpowertrain.content.blocks.physical_hose;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Renders endpoint selection and connection particles using the fire-hose style.
 */
@EventBusSubscriber(modid = CreatePowertrain.MODID, value = Dist.CLIENT)
public final class PhysicalHoseItemClient {
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ItemStack stack = ItemStack.EMPTY;
        for (var hand : InteractionHand.values()) {
            var candidate = mc.player.getItemInHand(hand);
            if (candidate.getItem() instanceof PhysicalHoseItem) { stack = candidate; break; }
        }
        if (stack.isEmpty()) return;
        var selected = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
            .getCompound(PhysicalHoseItem.SELECTION);
        if (!selected.hasUUID("Id") || !selected.getString("Dimension").equals(mc.level.dimension().location().toString())) return;
        BlockPos firstPos = BlockPos.of(selected.getLong("Pos"));
        if (!mc.level.hasChunkAt(firstPos) || !(mc.level.getBlockEntity(firstPos) instanceof PhysicalHoseBlockEntity first)
            || !first.getFireHoseEndpointId().equals(selected.getUUID("Id")) || first.attached()) return;
        Vec3 firstLocal = HosePlacementPreview.port(first);
        Vec3 start = HosePlacementPreview.world(mc.level, firstPos, firstLocal);
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        var target = mc.level.getBlockEntity(hit.getBlockPos()) instanceof PhysicalHoseBlockEntity hose ? hose : null;
        BlockPos targetPos = target == null ? hit.getBlockPos().relative(hit.getDirection()) : hit.getBlockPos();
        Direction facing = target == null ? hit.getDirection() : target.getBlockState().getValue(FireHoseBlock.FACING);
        Vec3 targetLocal = target == null ? HosePlacementPreview.port(targetPos, facing) : HosePlacementPreview.port(target);
        Vec3 end = HosePlacementPreview.world(mc.level, hit.getBlockPos(), targetLocal);
        double distance = start.distanceTo(end);
        boolean valid = distance >= 0.25 && distance <= Config.hoseMaxLength && !targetPos.equals(firstPos)
            && (target == null ? mc.level.getBlockState(targetPos).canBeReplaced()
                : !target.attached() && target.width() == first.width());
        HosePlacementPreview.render(first, firstPos, hit.getBlockPos(), targetLocal, valid,
            "createpowertrain:physical_hose_item");
    }
    private PhysicalHoseItemClient() {}
}
