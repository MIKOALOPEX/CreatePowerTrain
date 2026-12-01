package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlock;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlockEntity;
import com.mikoalopex.createpowertrain.content.blocks.physical_hose.PhysicalHoseBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared placement and validation rules for the re-place mode.
 *
 * <p>The server validates against the event hit; the client uses the same rules
 * for its preview colour. Both sides therefore agree on replaceability,
 * obstruction, permission and the existing hose length range.</p>
 */
public final class HoseRelocationRules {
    public enum Problem {
        NONE,
        SOURCE_MISSING,
        SOURCE_CLICKED,
        TARGET_NOT_LOADED,
        TARGET_OCCUPIED,
        TARGET_NOT_REPLACEABLE,
        TARGET_OUT_OF_WORLD,
        TARGET_OBSTRUCTED,
        NO_PERMISSION,
        PARTNER_TOO_CLOSE,
        PARTNER_OUT_OF_RANGE
    }

    /** Minimum endpoint distance used by the ordinary physical hose connection path. */
    public static final double MIN_PARTNER_DISTANCE = 0.25;

    /**
     * Placement resolved from the real hit.
     *
     * @param target  block a normal placement would occupy
     * @param facing  clicked face, which also becomes the endpoint's facing
     * @param clicked raw clicked block, used to reject a click on the source
     */
    public record TargetPlacement(BlockPos target, Direction facing, BlockPos clicked) {
    }

    private HoseRelocationRules() {
    }

    /**
     * Vanilla placement rule for a raw block hit: a replaceable hit block is
     * replaced, otherwise the block adjacent to the hit face is used.
     *
     * <p>This is the only place the target may be offset. A
     * {@link BlockPlaceContext#getClickedPos() BlockPlaceContext} already
     * applies the replaceable offset to its clicked position, so calling
     * {@code relative(face)} on that value shifts the target one extra block
     * and makes the preview and the server miss the block the player aimed at.</p>
     */
    public static TargetPlacement placement(BlockPos hitPos, Direction hitFace, boolean replaceClicked) {
        BlockPos target = replaceClicked ? hitPos : hitPos.relative(hitFace);
        return new TargetPlacement(target, hitFace, hitPos);
    }

    /** Resolves the placement from the event's raw hit and the context's replaceable decision. */
    public static TargetPlacement placement(BlockPos hitPos, BlockPlaceContext context) {
        return placement(hitPos, context.getClickedFace(), context.replacingClickedOnBlock());
    }

    /**
     * Builds the block state for the moved endpoint. The facing follows the
     * placement face, while the source's size, appearance and connected flag
     * are retained.
     */
    public static BlockState placementState(FireHoseBlockEntity source, BlockPlaceContext context) {
        BlockState sourceState = source.getBlockState();
        BlockState placed = sourceState.getBlock().getStateForPlacement(context);
        if (placed == null) {
            return null;
        }
        if (placed.hasProperty(FireHoseBlock.FACING)) {
            placed = placed.setValue(FireHoseBlock.FACING, context.getClickedFace());
        }
        if (placed.hasProperty(FireHoseBlock.APPEARANCE) && sourceState.hasProperty(FireHoseBlock.APPEARANCE)) {
            placed = placed.setValue(FireHoseBlock.APPEARANCE, sourceState.getValue(FireHoseBlock.APPEARANCE));
        }
        if (placed.hasProperty(FireHoseBlock.CONNECTED) && sourceState.hasProperty(FireHoseBlock.CONNECTED)) {
            placed = placed.setValue(FireHoseBlock.CONNECTED, sourceState.getValue(FireHoseBlock.CONNECTED));
        }
        if (placed.hasProperty(PhysicalHoseBlock.SIZE) && sourceState.hasProperty(PhysicalHoseBlock.SIZE)) {
            placed = placed.setValue(PhysicalHoseBlock.SIZE, sourceState.getValue(PhysicalHoseBlock.SIZE));
        }
        return placed;
    }

    /**
     * Checks the target independently of the native rope transfer.
     *
     * @param placement      target block, facing and Sable frame from the real hit
     * @param partnerDistance world-space distance from the target to the partner,
     *                        or {@link Double#NaN} when the source is unconnected
     */
    public static Problem validate(Player player, Level level, FireHoseBlockEntity source,
            BlockPlaceContext context, TargetPlacement placement, double partnerDistance) {
        if (source.isRemoved() || level.getBlockEntity(source.getBlockPos()) != source) {
            return Problem.SOURCE_MISSING;
        }
        if (placement.target().equals(source.getBlockPos())
                || placement.clicked().equals(source.getBlockPos())) {
            return Problem.SOURCE_CLICKED;
        }
        BlockPos targetPos = placement.target();
        BlockPos partnerPos = source.getFireHosePartnerPos();
        if (targetPos.equals(partnerPos)) {
            return Problem.TARGET_OCCUPIED;
        }
        if (!level.isInWorldBounds(targetPos) || !level.getWorldBorder().isWithinBounds(targetPos)) {
            return Problem.TARGET_OUT_OF_WORLD;
        }
        if (!level.isLoaded(targetPos)) {
            return Problem.TARGET_NOT_LOADED;
        }
        if (level.getBlockEntity(targetPos) != null) {
            return Problem.TARGET_OCCUPIED;
        }
        BlockState existing = level.getBlockState(targetPos);
        if (!existing.canBeReplaced(context)) {
            return Problem.TARGET_NOT_REPLACEABLE;
        }
        BlockState targetState = placementState(source, context);
        if (targetState == null || !targetState.canSurvive(level, targetPos)) {
            return Problem.TARGET_NOT_REPLACEABLE;
        }
        if (!level.isUnobstructed(targetState, targetPos,
                net.minecraft.world.phys.shapes.CollisionContext.of(player))) {
            return Problem.TARGET_OBSTRUCTED;
        }
        if (!level.mayInteract(player, targetPos)
                || !player.mayUseItemAt(targetPos, context.getClickedFace(), context.getItemInHand())) {
            return Problem.NO_PERMISSION;
        }
        return partnerRange(partnerDistance);
    }

    /** Applies the existing hose length limits to a target-to-partner distance. */
    public static Problem partnerRange(double distance) {
        if (Double.isNaN(distance)) {
            return Problem.NONE;
        }
        if (distance < MIN_PARTNER_DISTANCE) {
            return Problem.PARTNER_TOO_CLOSE;
        }
        if (distance > Config.hoseMaxLength) {
            return Problem.PARTNER_OUT_OF_RANGE;
        }
        return Problem.NONE;
    }
}
