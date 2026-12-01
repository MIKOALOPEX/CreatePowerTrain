package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseItemHandler;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.HosePlacementPreview;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Target geometry and range checks for the hose wrench re-place mode.
 *
 * <p>The old re-place preview shifted the target once more after
 * {@code BlockPlaceContext#getClickedPos} had already moved a non-replaceable
 * hit to the adjacent block, so the box and the server target landed one block
 * past the aimed surface. These checks pin the raw-hit rule, the preserved
 * length limits and the removal of the source interaction-range cancellation.
 * No level or player is opened.</p>
 */
public final class HoseRelocationPlacementTest {
    private static final String OWNER = "com/mikoalopex/createpowertrain/content/";

    public static void main(String[] args) throws IOException {
        BlockPos hit = new BlockPos(4, 64, -7);
        for (Direction face : Direction.values()) {
            HoseRelocationRules.TargetPlacement solid =
                HoseRelocationRules.placement(hit, face, false);
            check(solid.target().equals(hit.relative(face)),
                "A non-replaceable hit must use the adjacent block on " + face);
            check(!solid.target().equals(hit.relative(face).relative(face)),
                "A non-replaceable hit must not be offset twice on " + face);
            check(solid.clicked().equals(hit),
                "The raw hit block must stay available for the source-click guard on " + face);
            check(solid.facing() == face,
                "The clicked face must become the endpoint facing on " + face);

            HoseRelocationRules.TargetPlacement replaceable =
                HoseRelocationRules.placement(hit, face, true);
            check(replaceable.target().equals(hit),
                "A replaceable hit must be replaced in place on " + face);
            check(replaceable.clicked().equals(hit),
                "In-place replacement must keep the raw hit block on " + face);
            check(replaceable.facing() == face,
                "In-place replacement must keep the clicked face on " + face);
        }

        int previousMaxLength = Config.hoseMaxLength;
        try {
            Config.hoseMaxLength = 16;
            check(HoseRelocationRules.partnerRange(Double.NaN) == HoseRelocationRules.Problem.NONE,
                "An unconnected source must not impose a length limit");
            check(HoseRelocationRules.partnerRange(0.24)
                == HoseRelocationRules.Problem.PARTNER_TOO_CLOSE,
                "The minimum endpoint distance must still be enforced");
            check(HoseRelocationRules.partnerRange(HoseRelocationRules.MIN_PARTNER_DISTANCE)
                == HoseRelocationRules.Problem.NONE,
                "The minimum endpoint distance must be inclusive");
            check(HoseRelocationRules.partnerRange(16.0) == HoseRelocationRules.Problem.NONE,
                "The configured hose length must be inclusive");
            check(HoseRelocationRules.partnerRange(16.01)
                == HoseRelocationRules.Problem.PARTNER_OUT_OF_RANGE,
                "The configured hose length must still be enforced");
        } finally {
            Config.hoseMaxLength = previousMaxLength;
        }

        // Compiled-artifact guards: these are the two regressions that are hard
        // to stage without a live ServerLevel.
        check(!mentions("items/hose_wrench/HoseWrenchRelocation.class", "blockInteractionRange"),
            "Walking away from the source must not cancel the pending re-place");
        check(!mentions("items/hose_wrench/HoseWrenchRelocationClient.class", "blockInteractionRange"),
            "The client must not cancel the preview when the source is out of reach");
        check(!mentions("items/hose_wrench/HoseRelocationRules.class", "getClickedPos"),
            "The target must be resolved from the raw hit, not the context's adjusted position");
        check(mentions("items/hose_wrench/HoseWrenchRelocation.class", "TargetPlacement"),
            "The server must use the shared target placement");
        check(mentions("items/hose_wrench/HoseWrenchRelocationClient.class", "TargetPlacement"),
            "The client preview must use the shared target placement");

        check(HosePlacementPreview.relocationSourceColor() == FireHoseItemHandler.NUH_UH_RED,
            "The re-place source cube must be red");
        check(HosePlacementPreview.targetColor(true) == FireHoseItemHandler.SUCCESS_LIME,
            "A placeable re-place target must be green");
        check(HosePlacementPreview.targetColor(false) == FireHoseItemHandler.NUH_UH_RED,
            "A rejected re-place target must be red");
        check(HosePlacementPreview.relocationSourceColor() != HosePlacementPreview.targetColor(true),
            "Source and target preview colours must stay distinguishable");

        System.out.println("Hose wrench re-place target geometry, range and preview rules passed");
    }

    private static boolean mentions(String className, String text) throws IOException {
        String resource = OWNER + className;
        try (InputStream input = HoseRelocationPlacementTest.class.getClassLoader()
                .getResourceAsStream(resource)) {
            if (input == null) {
                throw new AssertionError("Missing compiled class resource: " + resource);
            }
            return new String(input.readAllBytes(), StandardCharsets.ISO_8859_1).contains(text);
        }
    }

    private static void check(boolean result, String message) {
        if (!result) {
            throw new AssertionError(message);
        }
    }

    private HoseRelocationPlacementTest() {
    }
}
