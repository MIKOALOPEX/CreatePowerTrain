package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Client copy of the pending re-place source, mirrored from the server.
 *
 * <p>This type is distribution-neutral and only stores the preview anchor.
 * World changes remain server-authoritative.</p>
 */
public final class HoseWrenchRelocationClientState {
    private record Pending(ResourceLocation dimension, BlockPos source, UUID endpointId) {
    }

    @Nullable
    private static Pending pending;

    private HoseWrenchRelocationClientState() {
    }

    public static void accept(boolean active, BlockPos source, ResourceLocation dimension, UUID endpointId) {
        if (!active || source == null || dimension == null || endpointId == null) {
            pending = null;
            return;
        }
        pending = new Pending(dimension, source.immutable(), endpointId);
    }

    public static void clear() {
        pending = null;
    }

    public static boolean active() {
        return pending != null;
    }

    public static boolean matches(ResourceLocation dimension) {
        return pending != null && pending.dimension().equals(dimension);
    }

    @Nullable
    public static BlockPos source() {
        return pending == null ? null : pending.source();
    }

    @Nullable
    public static UUID endpointId() {
        return pending == null ? null : pending.endpointId();
    }
}
