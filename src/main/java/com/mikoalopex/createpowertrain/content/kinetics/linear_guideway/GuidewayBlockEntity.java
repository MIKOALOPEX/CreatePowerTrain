package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import java.util.HashSet;
import java.util.Set;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class GuidewayBlockEntity extends KineticBlockEntity {
    private int sliders;
    private long stressRevision = Long.MIN_VALUE;
    private double lastImpact = Double.NaN;

    public GuidewayBlockEntity(BlockPos pos, BlockState state) {
        super(Guideways.TRACK_ENTITY.get(), pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server && getBlockState().getValue(GuidewayBlock.SHAFT)) {
            BlockState state = getBlockState();
            BlockState refreshed = GuidewayBlock.refresh(state, server, worldPosition);
            if (state != refreshed) server.setBlock(worldPosition, refreshed, net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        double impact = BlockStressValues.getImpact(AllBlocks.GANTRY_CARRIAGE.get());
        if (impact == 0 && sliders == 0) { lastImpact = 0; return; }
        long revision = GuidewayTopology.stressRevision(server);
        if (stressRevision == revision && impact == lastImpact) return;
        stressRevision = revision;
        int count = impact == 0 ? 0 : GuidewayTopology.countAssignedSliders(server, worldPosition, getBlockState());
        boolean unchanged = count == sliders && impact == lastImpact;
        lastImpact = impact;
        if (unchanged) return;
        sliders = count;
        if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
    }

    /** Keeps Create's conflict decision and resolves the external connection to break. */
    public BlockPos conflictingInput(KineticBlockEntity neighbor) {
        if (neighbor == null || neighbor.getLevel() != level) return null;
        BlockPos neighborInput = externalInput(neighbor);
        BlockPos ownInput = externalInput(this);
        if (neighborInput != null && !neighborInput.equals(ownInput)) return neighborInput;
        return neighbor instanceof GuidewayBlockEntity ? null : neighbor.getBlockPos();
    }

    private BlockPos externalInput(KineticBlockEntity start) {
        Set<BlockPos> seen = new HashSet<>();
        KineticBlockEntity current = start;
        while (current instanceof GuidewayBlockEntity) {
            BlockPos source = current.source;
            if (source == null || !seen.add(source) || !level.hasChunkAt(source)
                    || !(level.getBlockEntity(source) instanceof KineticBlockEntity next)) return null;
            current = next;
        }
        return current.getBlockPos();
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = sliders * (float) BlockStressValues.getImpact(AllBlocks.GANTRY_CARRIAGE.get());
        return lastStressApplied;
    }
}
