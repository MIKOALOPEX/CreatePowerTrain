package com.mikoalopex.createpowertrain.content.blocks.physical_hose;

import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlock;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseItemHandler;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCompat;

import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Shared hose-placement preview used by the hose item and the wrench re-place
 * mode. Keeping one emitter means both paths show the same source cube,
 * target cube and connection particles.
 */
public final class HosePlacementPreview {
    private HosePlacementPreview() {
    }

    /** The visible port point, offset from the block centre toward the facing side. */
    public static Vec3 port(BlockPos pos, Direction facing) {
        return pos.getCenter().add(Vec3.atLowerCornerOf(facing.getNormal()).scale(-0.25));
    }

    public static Vec3 port(FireHoseBlockEntity endpoint) {
        if (endpoint instanceof com.mikoalopex.createpowertrain.integration.simulated.SimulatedPhysicalHoseBlockEntity physical)
            return physical.getAttachmentPoint(endpoint.getBlockPos(), endpoint.getBlockState());
        return port(endpoint.getBlockPos(), endpoint.getBlockState().getValue(FireHoseBlock.FACING));
    }

    /** Re-place mode colours its pending source red so the two anchors stay distinguishable. */
    public static int relocationSourceColor() {
        return FireHoseItemHandler.NUH_UH_RED;
    }

    /** The target preview stays green while placeable and turns red when rejected. */
    public static int targetColor(boolean valid) {
        return valid ? FireHoseItemHandler.SUCCESS_LIME : FireHoseItemHandler.NUH_UH_RED;
    }

    /** Projects a local point through the reference block's Sable sub-level frame. */
    public static Vec3 world(Level level, BlockPos reference, Vec3 local) {
        return SableStructureCompat.projectFromBlockToWorld(level, reference, local);
    }

    /**
     * Draws the original placement preview for one hose endpoint pair.
     *
     * @param source          endpoint that supplies the source port and width
     * @param sourcePos       source endpoint block position
     * @param targetReference block position whose Sable sub-level owns the target;
     *                        plot lookup is chunk based, so it need not be placed yet
     * @param targetLocal     target port point in that frame
     * @param valid           whether the target is currently placeable
     * @param keyPrefix       unique Outliner key prefix for this interaction
     */
    public static void render(FireHoseBlockEntity source, BlockPos sourcePos,
            BlockPos targetReference, Vec3 targetLocal, boolean valid, String keyPrefix) {
        render(source, sourcePos, targetReference, targetLocal, valid, targetColor(valid), keyPrefix);
    }

    /**
     * Draws the placement preview with an explicit source-cube colour.
     *
     * <p>Re-place mode colours the source red and the target green so the two
     * anchors stay distinguishable; the target still turns red when it cannot
     * be placed.</p>
     *
     * @param sourceColor outline colour of the source cube
     */
    public static void render(FireHoseBlockEntity source, BlockPos sourcePos,
            BlockPos targetReference, Vec3 targetLocal, boolean valid, int sourceColor,
            String keyPrefix) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        render(sourcePos, port(source), targetReference, targetLocal, valid, sourceColor, keyPrefix);
    }

    /** Draws the hose placement markers for explicit endpoint anchors. */
    public static void render(BlockPos sourcePos, Vec3 sourceLocal, BlockPos targetReference,
            Vec3 targetLocal, boolean valid, int sourceColor, String keyPrefix) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        Vec3 start = world(minecraft.level, sourcePos, sourceLocal);
        Vec3 end = world(minecraft.level, targetReference, targetLocal);

        outline(keyPrefix + "_first", sourcePos, sourceLocal, sourceColor);
        outline(keyPrefix + "_target", targetReference, targetLocal, targetColor(valid));

        int color = targetColor(valid);
        DustParticleOptions particle = new DustParticleOptions(
            new net.createmod.catnip.theme.Color(color).asVectorF(), 1);
        for (int i = 0; i < 4; i++) {
            Vec3 point = start.lerp(end, minecraft.level.random.nextFloat());
            minecraft.level.addParticle(particle, point.x, point.y, point.z, 0, 0, 0);
        }
    }

    private static void outline(String key, BlockPos reference, Vec3 center, int color) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            corners[i] = world(level, reference, center.add(
                (i & 1) == 0 ? -0.2 : 0.2,
                (i & 2) == 0 ? -0.2 : 0.2,
                (i & 4) == 0 ? -0.2 : 0.2));
        }
        for (int i = 0; i < 8; i++) {
            for (int axis = 1; axis <= 4; axis *= 2) {
                if ((i & axis) == 0) {
                    Outliner.getInstance().showLine(key + "_" + i + "_" + axis, corners[i], corners[i | axis])
                        .colored(color).lineWidth(1 / 16f);
                }
            }
        }
    }
}
