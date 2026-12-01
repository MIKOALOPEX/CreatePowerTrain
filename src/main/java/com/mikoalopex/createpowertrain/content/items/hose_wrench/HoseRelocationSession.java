package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Per-player pending state for the hose wrench's re-place mode.
 *
 * <p>The session never touches a level. Selecting a port only remembers its
 * dimension, position and endpoint identity; cancelling only discards that
 * record. A caller may {@link #take() take} the selection once, immediately
 * before committing a move, so a cancelled session can never yield a
 * transaction.</p>
 */
public final class HoseRelocationSession {
    public record Selection(ResourceLocation dimension, BlockPos source, UUID endpointId) {
    }

    @Nullable
    private Selection selection;

    public boolean select(ResourceLocation dimension, BlockPos source, UUID endpointId) {
        if (dimension == null || source == null || endpointId == null) {
            return false;
        }
        selection = new Selection(dimension, source.immutable(), endpointId);
        return true;
    }

    /** Replaces the pending record after a failed commit without touching the world. */
    public void restore(Selection previous) {
        selection = previous;
    }

    /**
     * Consumes the pending selection. Cancellation leaves this empty, so the
     * caller's commit path cannot run after a cancel.
     */
    @Nullable
    public Selection take() {
        Selection current = selection;
        selection = null;
        return current;
    }

    /** Cancels without modifying any level or endpoint data. */
    public boolean clear() {
        boolean hadSelection = selection != null;
        selection = null;
        return hadSelection;
    }

    public boolean active() {
        return selection != null;
    }

    @Nullable
    public Selection selection() {
        return selection;
    }
}
