package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlock;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.PhysicalHoseBlockEntity;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCompat;
import com.mikoalopex.createpowertrain.integration.simulated.SimulatedPhysicalHoseBlockEntity;
import com.mikoalopex.createpowertrain.mixin.RopeStrandHolderAccess;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import com.simibubi.create.content.fluids.FluidPropagator;

import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server authority for re-place mode.
 *
 * <p>A port click only records a pending source. The world and the source
 * endpoint are untouched until a second click resolves to a valid target.
 * Validation re-reads the source, target, dimension, permissions and the
 * existing hose length range. The target is created first and the source is
 * removed only after the live rope and both connection records have moved, so
 * a rejected move leaves the original connection intact.</p>
 */
@EventBusSubscriber(modid = CreatePowertrain.MODID)
public final class HoseWrenchRelocation {
    private static final Map<UUID, HoseRelocationSession> SESSIONS = new HashMap<>();
    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    private HoseWrenchRelocation() {
    }

    /** Handles a wrench block click while the selected mode is re-place. */
    public static boolean handle(ServerPlayer player, PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || player.isSpectator() || !player.mayBuild()) {
            return false;
        }

        // The shared owner marker is the cross-mod mutex. A foreign pending
        // source keeps this handler out of both selection and confirmation so
        // the Firefighting implementation can finish its own gesture. Clicks on
        // our own ports are still consumed to keep the native wrench from
        // rotating a Powertrain endpoint while the other mod owns the gesture.
        if (HoseRelocationOwnership.isOwnedByOther(player)) {
            if (hasPending(player)) {
                cancel(player, true);
            }
            return consumeOwnPortClick(player, event);
        }

        HoseRelocationSession session = SESSIONS.get(player.getUUID());
        boolean pending = session != null && session.active();
        if (!pending) {
            if (!(event.getItemStack().getItem() instanceof WrenchItem)
                    || HoseWrenchState.get(player) != HoseWrenchMode.RELOCATE) {
                return false;
            }
            if (player.isShiftKeyDown()) {
                // Sneak-use is the cancel gesture; with nothing pending it still
                // must not rotate or otherwise use the native wrench.
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return true;
            }
            if (!(event.getLevel() instanceof ServerLevel level)) {
                return false;
            }
            BlockState clicked = level.getBlockState(event.getPos());
            if (!HoseWrenchTargets.isHosePort(clicked)) {
                return false;
            }
            // The mode owns a click on one of its ports even when that port
            // cannot currently be selected, so native wrench rotation stays out.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            select(player, level, event.getPos());
            return true;
        }

        // Once a source is pending, every block click belongs to this mode.
        if (!(event.getItemStack().getItem() instanceof WrenchItem)
                || HoseWrenchState.get(player) != HoseWrenchMode.RELOCATE) {
            cancel(player, true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return true;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return true;
        }
        if (player.isShiftKeyDown()) {
            cancel(player, true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return true;
        }

        boolean moved = relocate(player, level, session, event);
        event.setCanceled(true);
        event.setCancellationResult(moved ? InteractionResult.SUCCESS : InteractionResult.FAIL);
        return true;
    }

    public static boolean hasPending(ServerPlayer player) {
        HoseRelocationSession session = SESSIONS.get(player.getUUID());
        return session != null && session.active();
    }

    /**
     * While a foreign owner is waiting, a click on one of our own ports must not
     * fall through to the native wrench. It never selects, claims or clears the
     * foreign marker.
     */
    private static boolean consumeOwnPortClick(ServerPlayer player, PlayerInteractEvent.RightClickBlock event) {
        if (HoseWrenchState.get(player) != HoseWrenchMode.RELOCATE
                || !(event.getItemStack().getItem() instanceof WrenchItem)
                || !(event.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        if (!HoseWrenchTargets.isHosePort(level.getBlockState(event.getPos()))) {
            return false;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        return true;
    }

    /** Cancels the pending source without touching any level or endpoint data. */
    public static void cancel(ServerPlayer player) {
        cancel(player, true);
    }

    static void cancel(ServerPlayer player, boolean sync) {
        HoseRelocationSession session = SESSIONS.get(player.getUUID());
        if (session != null) {
            session.clear();
        }
        // Only the current owner clears the shared marker.
        HoseRelocationOwnership.release(player);
        if (sync) {
            sync(player);
        }
    }

    /** Drops a session without sending a packet, for logout and legacy player replacement. */
    public static void forget(Player player) {
        if (player != null) {
            SESSIONS.remove(player.getUUID());
            HoseRelocationOwnership.release(player);
        }
    }

    /** Sends the authoritative pending source, or a clear marker. */
    public static void sync(ServerPlayer player) {
        HoseRelocationSession session = SESSIONS.get(player.getUUID());
        if (session != null && session.active() && !HoseRelocationOwnership.isOwnedByOther(player)) {
            HoseRelocationSession.Selection selection = session.selection();
            PacketDistributor.sendToPlayer(player, new HoseWrenchRelocationS2CPacket(true,
                selection.source(), selection.dimension(), selection.endpointId().toString()));
            return;
        }
        PacketDistributor.sendToPlayer(player, new HoseWrenchRelocationS2CPacket(false,
            BlockPos.ZERO, player.level().dimension().location(), ZERO_UUID.toString()));
    }

    private static boolean select(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!HoseWrenchTargets.isHosePort(state)) {
            return false;
        }
        if (!(level.getBlockEntity(pos) instanceof FireHoseBlockEntity hose)
                || hose.isRemoved()) {
            return false;
        }
        if (!HoseRelocationOwnership.claim(player)) {
            return false;
        }
        HoseRelocationSession session = SESSIONS.computeIfAbsent(player.getUUID(), $ -> new HoseRelocationSession());
        if (!session.select(level.dimension().location(), pos, hose.getFireHoseEndpointId())) {
            HoseRelocationOwnership.release(player);
            return false;
        }
        sync(player);
        return true;
    }

    private static boolean relocate(ServerPlayer player, ServerLevel level, HoseRelocationSession session,
            PlayerInteractEvent.RightClickBlock event) {
        HoseRelocationSession.Selection selection = session.selection();
        if (selection == null) {
            return false;
        }
        if (!level.dimension().location().equals(selection.dimension())) {
            cancel(player, true);
            return false;
        }

        BlockPos sourcePos = selection.source();
        if (!level.isLoaded(sourcePos)) {
            return false;
        }
        BlockState sourceState = level.getBlockState(sourcePos);
        if (!HoseWrenchTargets.isHosePort(sourceState)) {
            cancel(player, true);
            return false;
        }
        if (!(level.getBlockEntity(sourcePos) instanceof FireHoseBlockEntity source)
                || source.isRemoved()
                || !source.getFireHoseEndpointId().equals(selection.endpointId())
                || source.getLevel() == null
                || !source.getLevel().dimension().equals(level.dimension())) {
            cancel(player, true);
            return false;
        }
        SimulatedPhysicalHoseBlockEntity simulatedSource = source instanceof SimulatedPhysicalHoseBlockEntity simulated
            ? simulated : null;

        BlockPlaceContext context = new BlockPlaceContext(
            new UseOnContext(player, event.getHand(), event.getHitVec()));
        // The raw event hit is the only reliable origin: BlockPlaceContext has
        // already applied its replaceable offset to getClickedPos().
        HoseRelocationRules.TargetPlacement placement =
            HoseRelocationRules.placement(event.getPos(), context);
        BlockPos targetPos = placement.target();
        BlockState targetState = HoseRelocationRules.placementState(source, context);
        if (targetState == null) {
            return false;
        }

        BlockPos partnerPos = source.getFireHosePartnerPos();
        FireHoseBlockEntity partner = source.getPairedHose();
        if (partnerPos != null && partner == null) {
            // Keep the pending source so the player can retry once the partner chunk is loaded.
            return false;
        }
        double partnerDistance = partner == null
            ? Double.NaN
            : portDistance(level, targetPos, targetState, partner);
        if (HoseRelocationRules.validate(player, level, source, context, placement, partnerDistance)
                != HoseRelocationRules.Problem.NONE) {
            return false;
        }

        RopeStrandHolderBehavior sourceHolder = null;
        ServerRopeStrand strand = null;
        boolean nativeAttachment = false;
        boolean ownsRope = false;
        ServerRopeStrand ownedStrand = null;
        if (simulatedSource != null) {
            sourceHolder = simulatedSource.getBehavior();
            if (sourceHolder == null) {
                return false;
            }
            strand = sourceHolder.getAttachedStrand();
            nativeAttachment = strand != null;
            if (sourceHolder.isAttached() && !nativeAttachment) {
                return false;
            }
            if (sourceHolder.ownsRope() && !nativeAttachment) {
                // An owned but unresolved rope cannot be transferred safely.
                return false;
            }
            ownsRope = nativeAttachment && sourceHolder.ownsRope();
            ownedStrand = ownsRope ? sourceHolder.getOwnedStrand() : null;
            if (ownsRope && ownedStrand == null) {
                return false;
            }
            if ((nativeAttachment || sourceHolder.isAttached() || sourceHolder.ownsRope())
                    && !(sourceHolder instanceof RopeStrandHolderAccess)) {
                return false;
            }
        }

        CompoundTag sourceTag = source.saveWithoutMetadata(level.registryAccess());
        HoseRelocationData.Connection moved = HoseRelocationData.connection(sourceTag);
        if (moved.endpointId() == null || !moved.endpointId().equals(selection.endpointId())) {
            cancel(player, true);
            return false;
        }

        HoseRelocationSession.Selection claimed = session.take();
        if (claimed == null) {
            return false;
        }

        BlockState previousTarget = level.getBlockState(targetPos);
        try {
            level.setBlock(targetPos, targetState, Block.UPDATE_ALL);
        } catch (RuntimeException error) {
            CreatePowertrain.LOGGER.warn("Could not create the hose relocation target at {}",
                targetPos.toShortString());
            CreatePowertrain.LOGGER.debug("Hose relocation target placement failure", error);
            session.restore(claimed);
            return false;
        }
        if (!(level.getBlockEntity(targetPos) instanceof FireHoseBlockEntity target)) {
            level.setBlock(targetPos, previousTarget, Block.UPDATE_ALL);
            session.restore(claimed);
            return false;
        }
        SimulatedPhysicalHoseBlockEntity simulatedTarget = target instanceof SimulatedPhysicalHoseBlockEntity simulated
            ? simulated : null;
        setRelocating(target, true);
        if (nativeAttachment && simulatedTarget == null) {
            level.setBlock(targetPos, previousTarget, Block.UPDATE_ALL);
            session.restore(claimed);
            return false;
        }
        RopeStrandHolderBehavior targetHolder = null;
        if (nativeAttachment) {
            targetHolder = simulatedTarget.getBehavior();
            if (targetHolder == null) {
                setRelocating(target, false);
                level.setBlock(targetPos, previousTarget, Block.UPDATE_ALL);
                session.restore(claimed);
                return false;
            }
        }

        RopeAttachmentPoint attachmentPoint = ownsRope ? RopeAttachmentPoint.START : RopeAttachmentPoint.END;
        RopeAttachment previousAttachment = nativeAttachment ? strand.getAttachment(attachmentPoint) : null;
        boolean attachmentMoved = false;
        try {
            target.loadWithComponents(HoseRelocationData.targetTag(sourceTag, nativeAttachment),
                level.registryAccess());
            setRelocating(target, true);

            if (nativeAttachment) {
                if (targetHolder.ownsRope() != ownsRope) {
                    throw new IllegalStateException("Hose rope ownership changed during relocation");
                }
                if (ownsRope) {
                    targetHolder.takeOwnedStrand(ownedStrand);
                }
                attachmentMoved = true;
                strand.addAttachment(level, attachmentPoint, new RopeAttachment(attachmentPoint,
                    SableStructureCompat.containingSubLevelId(level, targetPos), targetPos));
                simulatedTarget.refreshLink();
            } else if (partner != null) {
                partner.setFireHoseConnection(partner.isController(), targetPos,
                    SableStructureCompat.containingSubLevelId(level, targetPos),
                    moved.endpointId(), false, partner.getHoseAppearanceId());
            }

            // refreshLink updates the partner, but a defensive second pass keeps the
            // back-reference exact if a rope handler skipped that step.
            if (partner != null && !targetPos.equals(partner.getFireHosePartnerPos())) {
                partner.setFireHoseConnection(partner.isController(), targetPos,
                    SableStructureCompat.containingSubLevelId(level, targetPos),
                    moved.endpointId(), false, partner.getHoseAppearanceId());
            }
        } catch (RuntimeException error) {
            if (nativeAttachment && attachmentMoved) {
                try {
                    if (previousAttachment != null) {
                        strand.addAttachment(level, attachmentPoint, previousAttachment);
                    }
                } catch (RuntimeException restoreError) {
                    error.addSuppressed(restoreError);
                }
            }
            if (targetHolder != null) {
                clearHolder(targetHolder);
            }
            if (partner != null) {
                partner.setFireHoseConnection(partner.isController(), sourcePos,
                    SableStructureCompat.containingSubLevelId(level, sourcePos),
                    moved.endpointId(), false, partner.getHoseAppearanceId());
            }
            setRelocating(target, true);
            level.setBlock(targetPos, previousTarget, Block.UPDATE_ALL);
            session.restore(claimed);
            CreatePowertrain.LOGGER.warn("Could not relocate hose endpoint from {} to {}",
                sourcePos.toShortString(), targetPos.toShortString());
            CreatePowertrain.LOGGER.debug("Hose relocation failure", error);
            return false;
        }

        // Commit point. Everything above is reversible; from here the target owns
        // the copied data and the source is removed without refunds or drops.
        if (sourceHolder instanceof RopeStrandHolderAccess) {
            clearHolder(sourceHolder);
        }
        setRelocating(source, true);
        try {
            level.setBlock(sourcePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } catch (RuntimeException error) {
            CreatePowertrain.LOGGER.warn("Could not remove the relocated hose source at {}",
                sourcePos.toShortString());
            CreatePowertrain.LOGGER.debug("Hose relocation source removal failure", error);
        } finally {
            setRelocating(target, false);
        }
        try {
            notifyMoved(level, sourcePos, sourceState, targetPos, partner, target);
        } catch (RuntimeException error) {
            CreatePowertrain.LOGGER.warn("Could not refresh fluid topology after hose relocation", error);
        }
        cancel(player, false);
        sync(player);
        return true;
    }

    private static void clearHolder(RopeStrandHolderBehavior holder) {
        if (holder instanceof RopeStrandHolderAccess access) {
            access.powertrain$setStrandOwner(false);
            access.powertrain$setAttachedRopeId(null);
            access.powertrain$setOwnedServerStrand(null);
        }
    }

    private static void setRelocating(FireHoseBlockEntity hose, boolean value) {
        if (hose instanceof PhysicalHoseBlockEntity physical) {
            physical.setRelocating(value);
        }
    }

    /**
     * Distance between the moved and stationary port points, matching the connect rule.
     * The target port is projected through the target's own Sable frame (plot lookup
     * is chunk based, so the target block does not need to exist yet). The client
     * preview projects the same point through the same frame, so its colour and this
     * check measure the same segment.
     */
    private static double portDistance(ServerLevel level, BlockPos targetPos,
            BlockState targetState, FireHoseBlockEntity partner) {
        BlockState partnerState = partner.getBlockState();
        if (!targetState.hasProperty(FireHoseBlock.FACING)
                || !partnerState.hasProperty(FireHoseBlock.FACING)) {
            return SableStructureCompat.distance(level, targetPos, partner.getBlockPos());
        }
        Vec3 targetPort = SableStructureCompat.projectFromBlockToWorld(level, targetPos,
            targetPos.getCenter().add(Vec3.atLowerCornerOf(
                targetState.getValue(FireHoseBlock.FACING).getNormal()).scale(-0.25)));
        Vec3 partnerPort = SableStructureCompat.projectFromBlockToWorld(level, partner.getBlockPos(),
            partner.getBlockPos().getCenter().add(Vec3.atLowerCornerOf(
                partnerState.getValue(FireHoseBlock.FACING).getNormal()).scale(-0.25)));
        return targetPort.distanceTo(partnerPort);
    }

    private static void notifyMoved(ServerLevel level, BlockPos oldPos, BlockState oldState, BlockPos newPos,
            @Nullable FireHoseBlockEntity partner, FireHoseBlockEntity moved) {
        propagate(level, oldPos);
        if (oldState.hasProperty(FireHoseBlock.FACING)) {
            propagate(level, oldPos.relative(oldState.getValue(FireHoseBlock.FACING).getOpposite()));
        }
        propagate(level, newPos);
        BlockState newState = level.getBlockState(newPos);
        if (newState.hasProperty(FireHoseBlock.FACING)) {
            propagate(level, newPos.relative(newState.getValue(FireHoseBlock.FACING).getOpposite()));
        }
        if (partner != null) {
            propagate(level, partner.getBlockPos());
            BlockState partnerState = partner.getBlockState();
            if (partnerState.hasProperty(FireHoseBlock.FACING)) {
                propagate(level, partner.getBlockPos()
                    .relative(partnerState.getValue(FireHoseBlock.FACING).getOpposite()));
            }
            partner.notifyUpdate();
        }
        moved.notifyUpdate();
    }

    private static void propagate(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return;
        }
        FluidPropagator.propagateChangedPipe(level, pos, level.getBlockState(pos));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.isCanceled()) {
            return;
        }
        if (!hasPending(player)) {
            return;
        }
        if (HoseRelocationOwnership.isOwnedByOther(player)) {
            // The other mod's pending flow owns the click; only drop our stale mirror.
            cancel(player, true);
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getItemStack().getItem() instanceof WrenchItem)
                || player.isShiftKeyDown()) {
            cancel(player, true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        HoseRelocationSession session = SESSIONS.get(player.getUUID());
        if (session == null || !session.active()) {
            return;
        }
        if (HoseRelocationOwnership.isOwnedByOther(player)) {
            // The other mod took ownership; drop our stale mirror without
            // touching the foreign marker.
            cancel(player, true);
            return;
        }
        // A marker lost while our session is live is re-claimed as ours.
        HoseRelocationOwnership.claim(player);
        HoseRelocationSession.Selection selection = session.selection();
        if (player.isSpectator() || !player.mayBuild() || !holdsWrench(player)
                || HoseWrenchState.get(player) != HoseWrenchMode.RELOCATE
                || !(player.level() instanceof ServerLevel level)
                || !level.dimension().location().equals(selection.dimension())
                || !level.isLoaded(selection.source())) {
            cancel(player, true);
            return;
        }
        // Reach to the pending source is deliberately not a rule: the player may
        // walk to a target near the stationary partner before confirming. Only
        // the target's own permission/interaction distance is validated.
        if (!(level.getBlockEntity(selection.source()) instanceof PhysicalHoseBlockEntity hose)
                || !HoseWrenchTargets.isHosePort(level.getBlockState(selection.source()))
                || !hose.getFireHoseEndpointId().equals(selection.endpointId())) {
            cancel(player, true);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        forget(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player, true);
        }
    }

    private static boolean holdsWrench(Player player) {
        return player.getMainHandItem().getItem() instanceof WrenchItem
            || player.getOffhandItem().getItem() instanceof WrenchItem;
    }
}
