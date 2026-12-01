package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlock;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Client and server must agree on what counts as one of this mod's hose ports.
 *
 * <p>Every registered Powertrain {@link FireHoseBlock} is a toolbar target,
 * including a legacy {@code fire_hose} registration if an older world or
 * compatibility layer supplies one. The namespace check keeps ports owned by
 * the other Firefighting mod out of this handler.</p>
 */
public final class HoseWrenchTargets {
    private HoseWrenchTargets() {
    }

    public static boolean isHosePort(BlockState state) {
        if (state == null || !isPortType(state.getBlock())) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id != null && CreatePowertrain.MODID.equals(id.getNamespace());
    }

    /** Every Powertrain hose endpoint class, including a legacy base fire_hose. */
    public static boolean isPortType(net.minecraft.world.level.block.Block block) {
        return block instanceof FireHoseBlock
            && !(block instanceof com.mikoalopex.createpowertrain.content.blocks.hose_winch.HoseWinchBlock);
    }
}
