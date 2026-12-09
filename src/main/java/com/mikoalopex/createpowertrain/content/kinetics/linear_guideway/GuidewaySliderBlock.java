package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GuidewaySliderBlock extends KineticBlock implements IBE<GuidewaySliderEntity>, BlockSubLevelCollisionShape {
    static final BooleanProperty HEAD_SHAFT = BooleanProperty.create("head_shaft");
    static final DirectionProperty FACING = BlockStateProperties.FACING;

    GuidewaySliderBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HEAD_SHAFT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GuidewayBlock.ROLL, HEAD_SHAFT);
    }

    static Direction headDirection(BlockState state) {
        return GuidewayShapes.top(state.getValue(FACING), state.getValue(GuidewayBlock.ROLL));
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos,
            BlockState state, Direction side) {
        return state.getValue(HEAD_SHAFT) && side == headDirection(state);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return headDirection(state).getAxis();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GuidewayShapes.oriented(state.getValue(FACING), state.getValue(GuidewayBlock.ROLL), 0, false, true);
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter level, BlockState state) {
        return GuidewayShapes.sliderCollider(state.getValue(FACING), state.getValue(GuidewayBlock.ROLL));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || !player.getOffhandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GuidewaySliderEntity slider)
            slider.toggleLock();
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    public Class<GuidewaySliderEntity> getBlockEntityClass() { return GuidewaySliderEntity.class; }

    @Override
    public BlockEntityType<? extends GuidewaySliderEntity> getBlockEntityType() { return Guideways.SLIDER_ENTITY.get(); }
}
