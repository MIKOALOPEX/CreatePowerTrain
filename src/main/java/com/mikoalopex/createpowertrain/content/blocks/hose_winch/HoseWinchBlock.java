package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseBlockEntity;
import com.mikoalopex.createpowertrain.integration.simulated.SimulatedPhysicalHoseBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;

/** FACING is the shaft side; the opposite face exposes the fluid connection. */
public final class HoseWinchBlock extends SimulatedPhysicalHoseBlock implements IRotate {
    public HoseWinchBlock(Properties properties) { super(properties, 8); }
    @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side == state.getValue(FACING);
    }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(FACING).getAxis(); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction preferred = null;
        for (Direction face : Direction.values()) {
            BlockPos neighbour = context.getClickedPos().relative(face);
            BlockState state = context.getLevel().getBlockState(neighbour);
            if (state.getBlock() instanceof IRotate rotate
                    && rotate.hasShaftTowards(context.getLevel(), neighbour, state, face.getOpposite())) {
                if (preferred != null && preferred.getAxis() != face.getAxis()) { preferred = null; break; }
                preferred = face;
            }
        }
        boolean sneak = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        Direction facing = preferred != null && !sneak ? preferred
            : sneak ? context.getNearestLookingDirection() : context.getNearestLookingDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return winchShape(state);
    }
    @Override public VoxelShape getSubLevelCollisionShape(BlockGetter level, BlockState state) { return winchShape(state); }
    private static VoxelShape winchShape(BlockState state) {
        return switch (state.getValue(FACING).getAxis()) {
            case X -> box(0, 1, 1, 16, 15, 15);
            case Y -> box(1, 0, 1, 15, 16, 15);
            case Z -> box(1, 1, 0, 15, 15, 16);
        };
    }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(HoseWinches.ITEM.get());
    }
    @Override public BlockEntityType<? extends FireHoseBlockEntity> getBlockEntityType() { return HoseWinches.BLOCK_ENTITY.get(); }
    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (level.getBlockEntity(pos) instanceof HoseWinchBlockEntity winch)
            winch.preventSpeedUpdate = oldState.is(this) && oldState.getValue(FACING) == state.getValue(FACING) ? 2 : 0;
    }
    @Override public void updateIndirectNeighbourShapes(BlockState state, LevelAccessor level, BlockPos pos, int flags, int recursion) {
        super.updateIndirectNeighbourShapes(state, level, pos, flags, recursion);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HoseWinchBlockEntity winch
                && winch.preventSpeedUpdate <= 0) {
            winch.warnOfMovement();
            winch.clearKineticInformation();
            winch.updateSpeed = true;
        }
    }
    @Override public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!context.getLevel().isClientSide && getRotatedBlockState(state, context.getClickedFace()) != state
                && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HoseWinchBlockEntity winch) {
            if (winch.hasNetwork()) winch.getOrCreateNetwork().remove(winch);
            winch.detachKinetics();
            winch.removeSource();
        }
        return super.onWrenched(state, context);
    }
}
