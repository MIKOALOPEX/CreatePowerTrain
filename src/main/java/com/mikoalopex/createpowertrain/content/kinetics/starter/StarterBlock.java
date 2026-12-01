package com.mikoalopex.createpowertrain.content.kinetics.starter;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Directional starter block. Right-clicking it with gunpowder starts one
 * generation cycle; the block entity owns the timing and rotation logic.
 */
public class StarterBlock extends DirectionalKineticBlock implements IBE<StarterBlockEntity> {

    public StarterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        Direction preferred = getPreferredFacing(context);
        if (preferred == null || context.getPlayer() != null && context.getPlayer().isShiftKeyDown())
            return super.getStateForPlacement(context);
        // Like Create's motor, the output faces the neighbouring shaft.
        return defaultBlockState().setValue(FACING, preferred);
    }

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        return switch (getRotationAxis(state)) {
            case X -> box(0, 3, 3, 16, 13, 13);
            case Y -> box(3, 0, 3, 13, 16, 13);
            case Z -> box(3, 3, 0, 13, 13, 16);
        };
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!stack.is(Items.GUNPOWDER))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide)
            return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof StarterBlockEntity starter))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return starter.tryActivate(player, hand)
            ? ItemInteractionResult.SUCCESS
            : ItemInteractionResult.FAIL;
    }

    @Override
    public Class<StarterBlockEntity> getBlockEntityClass() {
        return StarterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StarterBlockEntity> getBlockEntityType() {
        return StarterRegistration.BLOCK_ENTITY.get();
    }
}
