package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlock;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.HosePlacementPreview;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client preview and local cancellation for re-place mode.
 *
 * <p>The preview is the same emitter used by hose item placement. Only the
 * pending server record decides whether it runs; the client never moves a port
 * on its own.</p>
 */
@EventBusSubscriber(modid = CreatePowertrain.MODID, value = Dist.CLIENT)
public final class HoseWrenchRelocationClient {
    private HoseWrenchRelocationClient() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!HoseWrenchRelocationClientState.active()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            HoseWrenchRelocationClientState.clear();
            return;
        }
        if (!HoseWrenchRelocationClientState.matches(minecraft.level.dimension().location())
                || player.isSpectator() || !player.mayBuild()) {
            HoseWrenchClient.cancelRelocation();
            return;
        }
        HoseWrenchClientState.refreshMode(player);
        if (HoseWrenchClientState.mode() != HoseWrenchMode.RELOCATE) {
            HoseWrenchClient.cancelRelocation();
            return;
        }

        // Scrolling the wrench out of the selected hotbar slot cancels the move.
        InteractionHand hand = HoseWrenchClient.wrenchHand(player);
        if (hand == null) {
            HoseWrenchClient.cancelRelocation();
            return;
        }

        BlockPos sourcePos = HoseWrenchRelocationClientState.source();
        if (sourcePos == null || !minecraft.level.isLoaded(sourcePos)) {
            return;
        }
        if (!(minecraft.level.getBlockEntity(sourcePos) instanceof FireHoseBlockEntity source)
                || !source.getFireHoseEndpointId().equals(HoseWrenchRelocationClientState.endpointId())
                || source.getLevel() == null
                || !source.getLevel().dimension().equals(minecraft.level.dimension())) {
            HoseWrenchClient.cancelRelocation();
            return;
        }
        // Reach to the pending source is deliberately not a rule; only the
        // target's permission/interaction distance is validated.

        if (minecraft.screen != null) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPlaceContext context = new BlockPlaceContext(new UseOnContext(player, hand, hit));
        // Resolve from the raw hit: the context's clicked position is already
        // offset for a non-replaceable block and must not be shifted again.
        HoseRelocationRules.TargetPlacement placement =
            HoseRelocationRules.placement(hit.getBlockPos(), context);
        BlockPos targetPos = placement.target();
        BlockState targetState = HoseRelocationRules.placementState(source, context);
        if (targetState == null) {
            return;
        }
        BlockPos partnerPos = source.getFireHosePartnerPos();
        double partnerDistance = Double.NaN;
        if (partnerPos != null) {
            BlockState partnerState = minecraft.level.getBlockState(partnerPos);
            if (targetState.hasProperty(FireHoseBlock.FACING)
                    && partnerState.hasProperty(FireHoseBlock.FACING)) {
                var facing = FireHoseBlock.FACING;
                // The target's own Sable frame owns the future block; plot lookup
                // works by chunk, so the empty target position is enough.
                Vec3 targetPort = SableStructureCompat.projectFromBlockToWorld(minecraft.level,
                    targetPos,
                    targetPos.getCenter().add(Vec3.atLowerCornerOf(
                        targetState.getValue(facing).getNormal()).scale(-0.25)));
                Vec3 partnerPort = SableStructureCompat.projectFromBlockToWorld(minecraft.level, partnerPos,
                    partnerPos.getCenter().add(Vec3.atLowerCornerOf(
                        partnerState.getValue(facing).getNormal()).scale(-0.25)));
                partnerDistance = targetPort.distanceTo(partnerPort);
            } else {
                partnerDistance = SableStructureCompat.distance(minecraft.level, targetPos, partnerPos);
            }
        }
        boolean valid = HoseRelocationRules.validate(player, minecraft.level, source,
            context, placement, partnerDistance) == HoseRelocationRules.Problem.NONE;

        // The preview and the server distance check use the same resolved target
        // position as the Sable frame, so both show/measure the same block.
        HosePlacementPreview.render(source, sourcePos, targetPos,
            HosePlacementPreview.port(targetPos, placement.facing()), valid,
            HosePlacementPreview.relocationSourceColor(), "createpowertrain:hose_wrench_relocate");
    }
}
