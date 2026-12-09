package com.mikoalopex.createpowertrain.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mikoalopex.createpowertrain.content.kinetics.coupling.CouplingKinetics;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.mikoalopex.createpowertrain.content.kinetics.linear_guideway.GuidewayBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RotationPropagator.class, remap = false)
public class BallCouplingConflictMixin {
    @WrapOperation(method = "propagateNewSource", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private static boolean powertrain$ballCoupling$suspend(Level level, BlockPos pos, boolean drops, Operation<Boolean> original,
            @Local(index = 4) KineticBlockEntity neighbor) {
        if (level.getBlockEntity(pos) instanceof GuidewayBlockEntity track) {
            BlockPos input = track.conflictingInput(neighbor);
            return input != null && original.call(level, input, drops);
        }
        if (level.getBlockEntity(pos) instanceof KineticBlockEntity be && CouplingKinetics.protectConflict(be)) return false;
        return original.call(level,pos,drops);
    }
}
