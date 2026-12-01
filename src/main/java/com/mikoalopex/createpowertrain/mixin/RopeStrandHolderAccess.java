package com.mikoalopex.createpowertrain.mixin;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;

/**
 * Lets the hose wrench transfer live rope ownership without calling the
 * simulation holder's detach hook, which refunds copycat material. The actual
 * material transfer is performed once by the relocation transaction.
 */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior", remap = false)
public interface RopeStrandHolderAccess {
    @Accessor("strandOwner")
    void powertrain$setStrandOwner(boolean owner);

    @Accessor("attachedRopeID")
    void powertrain$setAttachedRopeId(@Nullable UUID ropeId);

    @Accessor("ownedServerStrand")
    void powertrain$setOwnedServerStrand(@Nullable ServerRopeStrand strand);
}
