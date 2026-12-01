package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * State-only regression checks for pending re-place cancellation.
 *
 * <p>A cancelled session must not leave anything that a commit path can take,
 * and a selection can only be consumed once. No level is opened.</p>
 */
public final class HoseRelocationStateTest {
    public static void main(String[] args) {
        ResourceLocation dimension = ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");
        BlockPos first = new BlockPos(2, 3, 4);
        BlockPos second = new BlockPos(8, 3, 4);
        UUID endpoint = UUID.randomUUID();
        UUID otherEndpoint = UUID.randomUUID();

        HoseRelocationSession session = new HoseRelocationSession();
        check(!session.active(), "Fresh session must be inactive");
        check(session.take() == null, "An inactive session cannot yield a commit selection");
        check(!session.clear(), "Clearing an inactive session is a no-op");

        check(session.select(dimension, first, endpoint), "A valid source must be recorded");
        check(session.active(), "Recorded source must activate the session");
        HoseRelocationSession.Selection committed = session.take();
        check(committed != null && committed.source().equals(first)
            && committed.dimension().equals(dimension) && committed.endpointId().equals(endpoint),
            "Commit selection must preserve the recorded identity");
        check(!session.active(), "Taking the selection consumes it exactly once");
        check(session.take() == null, "A consumed selection cannot commit twice");

        check(session.select(dimension, first, endpoint), "Source can be recorded again");
        boolean cancelled = session.clear();
        check(cancelled, "Cancelling an active session reports the cleared record");
        check(!session.active(), "Cancelling must leave no pending source");
        check(session.take() == null, "Cancelled state must never yield a world transaction");
        check(!session.clear(), "Repeated cancellation must not create a transaction");

        check(session.select(dimension, first, endpoint), "First source must be selectable");
        check(session.select(dimension, second, otherEndpoint), "Clicking another port must replace the source");
        check(session.selection() != null && session.selection().source().equals(second)
            && session.selection().endpointId().equals(otherEndpoint), "Replacement must use the new endpoint");

        HoseRelocationSession.Selection failed = session.take();
        check(failed != null, "A validated target may claim the selection");
        session.restore(failed);
        check(session.active() && session.selection().source().equals(second),
            "A failed commit must restore the pending source for retry");

        check(!session.select(null, first, endpoint), "A source without a dimension is invalid");
        check(!session.select(dimension, null, endpoint), "A source without a position is invalid");
        check(!session.select(dimension, first, null), "A source without an endpoint id is invalid");

        System.out.println("Hose wrench re-place cancellation state passed");
    }

    private static void check(boolean result, String message) {
        if (!result) {
            throw new AssertionError(message);
        }
    }
}
