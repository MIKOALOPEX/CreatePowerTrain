package com.mikoalopex.createpowertrain.content.blocks.fire_hose;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Opt-in kinetic lifecycle for hose endpoints with an integrated drive. */
public abstract class HoseKineticBlockEntity extends KineticBlockEntity {
    protected HoseKineticBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
    protected boolean kineticHose() { return false; }
    @Override public void initialize() {
        if (!kineticHose()) clearKineticInformation();
        super.initialize();
    }
    @Override public void attachKinetics() {
        if (kineticHose()) super.attachKinetics();
        else updateSpeed = false;
    }
    @Override public void detachKinetics() {
        if (kineticHose()) super.detachKinetics();
    }
    @Override public float calculateStressApplied() {
        return kineticHose() ? super.calculateStressApplied() : 0;
    }
    @Override public float calculateAddedStressCapacity() {
        return kineticHose() ? super.calculateAddedStressCapacity() : 0;
    }
    @Override protected boolean isNoisy() { return kineticHose() && super.isNoisy(); }
    @Override protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean packet) {
        super.read(tag, registries, packet);
        if (!kineticHose()) clearKineticInformation();
    }
    @Override protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean packet) {
        super.write(tag, registries, packet);
        if (!kineticHose()) {
            for (String key : new String[] {"Speed", "NeedsSpeedUpdate", "Sequence", "Source", "Network"})
                tag.remove(key);
        }
    }
    /** Keeps physical-rope removal independent of ordinary hose routing. */
    protected final void removeKineticHose() {
        if (kineticHose()) super.remove();
    }
}
