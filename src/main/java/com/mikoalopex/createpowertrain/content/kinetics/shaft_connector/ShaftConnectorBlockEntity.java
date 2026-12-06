package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.kinetics.coupling.CouplingKinetics;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCompat;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** One hook of a 1:1 shaft connector pair, which may span Sable sublevels of one real dimension. */
@EventBusSubscriber(modid = CreatePowertrain.MODID)
public class ShaftConnectorBlockEntity extends KineticBlockEntity {

    private static final String TAG_ENDPOINT_ID = "ConnectorEndpointId";
    private static final String TAG_PARTNER_ID = "ConnectorPartnerId";
    private static final String TAG_PARTNER_POS = "ConnectorPartnerPos";
    private static final String TAG_PARTNER_BODY = "ConnectorPartnerBody";
    private static final String TAG_BELLOWS = "ConnectorBellows";
    private static final String TAG_BELLOWS_REVISION = "ConnectorBellowsRevision";
    private static final String TAG_RENDER_LINK = "ConnectorRenderLink";

    private static final double ANCHOR_OFFSET = 1.0 / 16.0;

    private UUID endpointId = UUID.randomUUID();
    @Nullable
    private UUID partnerId;
    @Nullable
    private BlockPos partnerPos;
    @Nullable
    private UUID partnerBody;
    private boolean bellows;
    private long bellowsRevision;
    private boolean active;
    private int overstretchedTicks;
    private boolean assembling;

    /** Hooks moving in the current Sable assembly step, keyed by endpoint id. Cleared after each server tick. */
    private static final Map<UUID, PendingMove> MOVING = new HashMap<>();

    @Nullable
    private Vec3 renderPartnerAnchor;
    @Nullable
    private Vec3 renderPartnerNormal;
    @Nullable
    private UUID renderPartnerBody;

    public ShaftConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ShaftConnectors.BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    // Identity

    public UUID endpointId() {
        return endpointId;
    }

    @Nullable
    public UUID partnerId() {
        return partnerId;
    }

    // Geometry

    /** Hook anchor in the owning block or sublevel's coordinates; 9/16 when facing up. */
    public Vec3 localAnchor() {
        Direction facing = getBlockState().getValue(ShaftConnectorBlock.FACING);
        return getBlockPos().getCenter().add(Vec3.atLowerCornerOf(facing.getNormal()).scale(ANCHOR_OFFSET));
    }

    public Vec3 worldAnchor() {
        return SableStructureCompat.transformPositionToWorld(this, localAnchor());
    }

    public Vec3 worldNormal() {
        Direction facing = getBlockState().getValue(ShaftConnectorBlock.FACING);
        return SableStructureCompat.transformNormalToWorld(this, Vec3.atLowerCornerOf(facing.getNormal()))
            .normalize();
    }

    /**
     * Resolves a hook that still owns the expected identity. Sublevel hooks live
     * in their plot's chunk storage, so the container's loaded chunk is queried
     * directly and nothing is force-loaded.
     */
    @Nullable
    public static ShaftConnectorBlockEntity find(Level level, BlockPos pos, @Nullable UUID body, UUID endpoint) {
        if (level == null || pos == null || endpoint == null)
            return null;
        if (!Objects.equals(body, SableStructureCompat.containingSubLevelId(level, pos)))
            return null;
        ShaftConnectorBlockEntity connector = at(level, pos, body);
        return connector != null && endpoint.equals(connector.endpointId) ? connector : null;
    }

    @Nullable
    private static ShaftConnectorBlockEntity at(Level level, BlockPos pos, @Nullable UUID body) {
        if (level == null || pos == null || !bodyLoaded(level, pos, body))
            return null;
        BlockEntity candidate = body == null
            ? level.getBlockEntity(pos)
            : subLevelBlockEntity(level, pos);
        return candidate instanceof ShaftConnectorBlockEntity connector && !connector.isRemoved()
            ? connector
            : null;
    }

    private static boolean bodyLoaded(Level level, BlockPos pos, @Nullable UUID body) {
        if (body == null)
            return level.isLoaded(pos);
        SubLevel subLevel = subLevel(level, body);
        if (subLevel == null)
            return false;
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        return container != null && container.getChunk(new ChunkPos(pos)) != null;
    }

    @Nullable
    private static SubLevel subLevel(Level level, UUID body) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null)
            return null;
        SubLevel subLevel = container.getSubLevel(body);
        return subLevel == null || subLevel.isRemoved() ? null : subLevel;
    }

    @Nullable
    private static BlockEntity subLevelBlockEntity(Level level, BlockPos pos) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null)
            return null;
        LevelChunk chunk = container.getChunk(new ChunkPos(pos));
        return chunk == null ? null : chunk.getBlockEntity(pos);
    }

    // Pairing

    /** Links two hooks after all checks pass, so a rejected attempt leaves both previous pairs untouched. */
    public static boolean tryConnect(ShaftConnectorBlockEntity first, ShaftConnectorBlockEntity second) {
        if (first == null || second == null || first == second)
            return false;
        if (first.endpointId.equals(second.endpointId))
            return false;
        Level firstLevel = first.getLevel();
        Level secondLevel = second.getLevel();
        if (firstLevel == null || secondLevel == null || firstLevel.isClientSide || secondLevel.isClientSide)
            return false;
        if (!sameDimension(first, second))
            return false;
        if (!withinRange(first.worldAnchor(), second.worldAnchor()))
            return false;

        UUID firstBody = SableStructureCompat.containingSubLevelId(first);
        UUID secondBody = SableStructureCompat.containingSubLevelId(second);
        boolean bellows = first.bellows || second.bellows;
        long bellowsRevision = Math.max(first.bellowsRevision, second.bellowsRevision);

        first.disconnect();
        second.disconnect();

        first.applyLink(second.getBlockPos(), secondBody, second.endpointId, bellows, bellowsRevision);
        second.applyLink(first.getBlockPos(), firstBody, first.endpointId, bellows, bellowsRevision);
        return true;
    }

    private static boolean sameDimension(ShaftConnectorBlockEntity first, ShaftConnectorBlockEntity second) {
        Level firstWorld = SableStructureCompat.worldLevel(first);
        Level secondWorld = SableStructureCompat.worldLevel(second);
        return firstWorld != null && secondWorld != null
            && firstWorld.dimension().equals(secondWorld.dimension());
    }

    private static boolean withinRange(Vec3 firstAnchor, Vec3 secondAnchor) {
        double maxLength = Config.shaftConnectorMaxLength;
        return firstAnchor.distanceToSqr(secondAnchor) <= maxLength * maxLength;
    }

    // Sable structure moves

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MOVING.clear();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        MOVING.clear();
    }

    public boolean isStructureAssembling() {
        return assembling;
    }

    /** Called before a hook leaves its current position; the pair survives the move. */
    public static void beforeStructureMove(Level originLevel, BlockPos oldPos, Level newLevel, BlockPos newPos) {
        if (originLevel == null || oldPos == null || newLevel == null || newPos == null)
            return;
        ShaftConnectorBlockEntity connector =
            at(originLevel, oldPos, SableStructureCompat.containingSubLevelId(originLevel, oldPos));
        if (connector != null)
            connector.beginStructureMove(newLevel, newPos);
    }

    /** Called on the hook at its new position; updates both persisted endpoint references. */
    public static void afterStructureMove(Level newLevel, BlockPos newPos) {
        ShaftConnectorBlockEntity connector =
            at(newLevel, newPos, SableStructureCompat.containingSubLevelId(newLevel, newPos));
        if (connector != null)
            connector.finishStructureMove();
    }

    private void beginStructureMove(Level newLevel, BlockPos newPos) {
        assembling = true;
        deactivate();
        MOVING.put(endpointId, new PendingMove(newLevel, newPos));
    }

    private void finishStructureMove() {
        assembling = false;
        if (level == null || level.isClientSide)
            return;
        // The record stays for the rest of this tick so the partner can resolve this hook.
        PendingMove own = MOVING.get(endpointId);
        BlockPos movedTo = getBlockPos();
        UUID movedBody = SableStructureCompat.containingSubLevelId(this);
        if (own != null && own.partnerMovedTo != null) {
            // The partner finished first and could not find this hook yet.
            partnerPos = own.partnerMovedTo;
            partnerBody = own.partnerBody;
            setChanged();
            sendData();
        }
        if (partnerId == null)
            return;

        ShaftConnectorBlockEntity other = resolveMovedPartner();
        if (other == null || !endpointId.equals(other.partnerId)) {
            PendingMove partnerMove = MOVING.get(partnerId);
            if (partnerMove != null) {
                partnerMove.partnerMovedTo = movedTo;
                partnerMove.partnerBody = movedBody;
            }
            return;
        }
        other.partnerPos = movedTo;
        other.partnerBody = movedBody;
        other.setChanged();
        other.sendData();

        partnerPos = other.getBlockPos();
        partnerBody = SableStructureCompat.containingSubLevelId(other);
        setChanged();
        sendData();
    }

    @Nullable
    private ShaftConnectorBlockEntity resolveMovedPartner() {
        ShaftConnectorBlockEntity other = find(level, partnerPos, partnerBody, partnerId);
        if (other != null)
            return other;
        PendingMove pending = MOVING.get(partnerId);
        if (pending == null)
            return null;
        UUID body = SableStructureCompat.containingSubLevelId(pending.newLevel, pending.newPos);
        return find(pending.newLevel, pending.newPos, body, partnerId);
    }

    private static final class PendingMove {
        private final Level newLevel;
        private final BlockPos newPos;
        @Nullable
        private BlockPos partnerMovedTo;
        @Nullable
        private UUID partnerBody;

        private PendingMove(Level newLevel, BlockPos newPos) {
            this.newLevel = newLevel;
            this.newPos = newPos;
        }
    }

    private void applyLink(BlockPos pos, @Nullable UUID body, UUID id, boolean bellows, long bellowsRevision) {
        partnerPos = pos;
        partnerBody = body;
        partnerId = id;
        this.bellows = bellows;
        this.bellowsRevision = bellowsRevision;
        active = false;
        overstretchedTicks = 0;
        renderPartnerAnchor = null;
        renderPartnerNormal = null;
        renderPartnerBody = null;
        setChanged();
        sendData();
    }

    /** Clears this hook and any counterpart that still points back at it. */
    public void disconnect() {
        if (level == null || level.isClientSide)
            return;

        CouplingKinetics.disconnect(this);

        BlockPos previousPos = partnerPos;
        @Nullable UUID previousBody = partnerBody;
        @Nullable UUID previousId = partnerId;
        clearLink();

        if (previousPos != null && previousId != null) {
            ShaftConnectorBlockEntity other = find(level, previousPos, previousBody, previousId);
            if (other != null && endpointId.equals(other.partnerId)
                && getBlockPos().equals(other.partnerPos))
                other.clearLink();
        }
    }

    private void clearLink() {
        CouplingKinetics.disconnect(this);
        assembling = false;
        MOVING.remove(endpointId);
        partnerPos = null;
        partnerBody = null;
        partnerId = null;
        active = false;
        overstretchedTicks = 0;
        renderPartnerAnchor = null;
        renderPartnerNormal = null;
        renderPartnerBody = null;
        setChanged();
        sendData();
    }

    // Bellows

    public boolean bellows() {
        return bellows;
    }

    public void setBellows(boolean enabled) {
        if (level == null || level.isClientSide || bellows == enabled)
            return;
        bellows = enabled;
        bellowsRevision = level.getGameTime();
        setChanged();
        sendData();

        ShaftConnectorBlockEntity other = pairedPartner();
        if (other != null) {
            other.bellows = bellows;
            other.bellowsRevision = bellowsRevision;
            other.setChanged();
            other.sendData();
        }
    }

    // Runtime state

    public boolean active() {
        return active;
    }

    @Nullable
    public Vec3 renderPartnerAnchor() {
        return renderPartnerAnchor;
    }

    @Nullable
    public Vec3 renderPartnerNormal() {
        return renderPartnerNormal;
    }

    @Nullable
    public UUID renderPartnerBody() {
        return renderPartnerBody;
    }

    /** Resolves the stored partner only when both sides still name each other. */
    @Nullable
    private ShaftConnectorBlockEntity pairedPartner() {
        if (level == null || partnerPos == null || partnerId == null)
            return null;
        ShaftConnectorBlockEntity other = find(level, partnerPos, partnerBody, partnerId);
        if (other == null || !endpointId.equals(other.partnerId) || !getBlockPos().equals(other.partnerPos))
            return null;
        return other;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;

        if (assembling) {
            deactivate();
            return;
        }

        ShaftConnectorBlockEntity other = pairedPartner();
        if (other == null) {
            // An unloaded partner keeps the persisted pair; a loaded one without a back-reference is stale.
            if (partnerPos == null || !bodyLoaded(level, partnerPos, partnerBody))
                deactivate();
            else
                clearLink();
            return;
        }

        double snapDistance = snappingDistance();
        if (worldAnchor().distanceToSqr(other.worldAnchor()) > snapDistance * snapDistance)
            overstretchedTicks++;
        else
            overstretchedTicks = 0;
        if (overstretchedTicks >= 3 * 20) {
            disconnect();
            return;
        }

        reconcileBellows(other);
        active = true;
        if (other.active() && endpointId.compareTo(other.endpointId) < 0)
            CouplingKinetics.connect(this, other);
        refreshRenderLink(other);
    }

    public static double snappingDistance() {
        return Config.shaftConnectorMaxLength + 2.0;
    }

    /** Suspends the kinetic bridge and drops the client render link without touching persistence. */
    private void deactivate() {
        overstretchedTicks = 0;
        boolean wasActive = active;
        active = false;
        if (wasActive)
            CouplingKinetics.disconnect(this);
        if (renderPartnerAnchor == null && renderPartnerNormal == null && renderPartnerBody == null)
            return;
        renderPartnerAnchor = null;
        renderPartnerNormal = null;
        renderPartnerBody = null;
        sendData();
    }

    /** Applies the newer sleeve edit; equal revisions fall back to the lower endpoint id. */
    private void reconcileBellows(ShaftConnectorBlockEntity other) {
        if (bellows == other.bellows)
            return;
        boolean thisWins = bellowsRevision != other.bellowsRevision
            ? bellowsRevision > other.bellowsRevision
            : endpointId.compareTo(other.endpointId) < 0;
        if (thisWins) {
            other.bellows = bellows;
            other.bellowsRevision = bellowsRevision;
            other.setChanged();
            other.sendData();
        } else {
            bellows = other.bellows;
            bellowsRevision = other.bellowsRevision;
            setChanged();
            sendData();
        }
    }

    private void refreshRenderLink(ShaftConnectorBlockEntity other) {
        Vec3 anchor = other.localAnchor();
        Vec3 normal = Vec3.atLowerCornerOf(
            other.getBlockState().getValue(ShaftConnectorBlock.FACING).getNormal());
        UUID body = SableStructureCompat.containingSubLevelId(other);
        if (anchor.equals(renderPartnerAnchor) && normal.equals(renderPartnerNormal)
            && Objects.equals(body, renderPartnerBody))
            return;
        renderPartnerAnchor = anchor;
        renderPartnerNormal = normal;
        renderPartnerBody = body;
        sendData();
    }

    // Kinetics

    @Override
    public float getGeneratedSpeed() {
        return CouplingKinetics.generated(this);
    }

    @Override
    public float calculateStressApplied() {
        return 0;
    }

    @Override
    public float calculateAddedStressCapacity() {
        return 0;
    }

    // Lifecycle

    @Override
    public void invalidate() {
        if (level != null && !level.isClientSide)
            CouplingKinetics.disconnect(this);
        super.invalidate();
    }

    // Serialization

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        // A bridged kinetic source is rebuilt from the live pair, never from the saved network.
        if (!clientPacket && CouplingKinetics.generated(this) != 0) {
            tag.remove("Network");
            tag.remove("Source");
            tag.putFloat("Speed", 0);
        }
        writeLink(tag);
        if (clientPacket && renderPartnerAnchor != null && renderPartnerNormal != null) {
            CompoundTag link = new CompoundTag();
            link.putDouble("X", renderPartnerAnchor.x);
            link.putDouble("Y", renderPartnerAnchor.y);
            link.putDouble("Z", renderPartnerAnchor.z);
            link.putDouble("NX", renderPartnerNormal.x);
            link.putDouble("NY", renderPartnerNormal.y);
            link.putDouble("NZ", renderPartnerNormal.z);
            if (renderPartnerBody != null)
                link.putUUID("Body", renderPartnerBody);
            tag.put(TAG_RENDER_LINK, link);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        readLink(tag);
        if (!clientPacket)
            return;
        renderPartnerAnchor = null;
        renderPartnerNormal = null;
        renderPartnerBody = null;
        if (!tag.contains(TAG_RENDER_LINK))
            return;
        CompoundTag link = tag.getCompound(TAG_RENDER_LINK);
        renderPartnerAnchor = new Vec3(link.getDouble("X"), link.getDouble("Y"), link.getDouble("Z"));
        renderPartnerNormal = new Vec3(link.getDouble("NX"), link.getDouble("NY"), link.getDouble("NZ"));
        renderPartnerBody = link.hasUUID("Body") ? link.getUUID("Body") : null;
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writeLink(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readLink(tag);
    }

    private void writeLink(CompoundTag tag) {
        tag.putUUID(TAG_ENDPOINT_ID, endpointId);
        tag.putBoolean(TAG_BELLOWS, bellows);
        tag.putLong(TAG_BELLOWS_REVISION, bellowsRevision);
        if (partnerPos != null && partnerId != null) {
            SableStructureCompat.writeLinkedBlock(tag, TAG_PARTNER_POS, TAG_PARTNER_BODY, partnerPos, partnerBody);
            tag.putUUID(TAG_PARTNER_ID, partnerId);
        }
    }

    private void readLink(CompoundTag tag) {
        if (tag.hasUUID(TAG_ENDPOINT_ID))
            endpointId = tag.getUUID(TAG_ENDPOINT_ID);
        bellows = tag.getBoolean(TAG_BELLOWS);
        bellowsRevision = tag.getLong(TAG_BELLOWS_REVISION);
        active = false;
        if (!tag.hasUUID(TAG_PARTNER_ID)) {
            partnerPos = null;
            partnerBody = null;
            partnerId = null;
            return;
        }
        SableStructureCompat.LinkedBlockRef ref =
            SableStructureCompat.readLinkedBlock(tag, TAG_PARTNER_POS, TAG_PARTNER_BODY);
        partnerPos = ref.pos();
        partnerBody = ref.subLevelId();
        partnerId = partnerPos == null ? null : tag.getUUID(TAG_PARTNER_ID);
    }
}
