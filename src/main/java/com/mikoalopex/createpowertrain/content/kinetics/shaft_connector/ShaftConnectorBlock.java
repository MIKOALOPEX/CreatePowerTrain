package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.block.IBE;

import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Directional half shaft with a detachable hook. {@code FACING} points out of
 * the hook; the shaft connects on the opposite face.
 */
// Create contraption connection and rendering support is deferred.
public class ShaftConnectorBlock extends DirectionalKineticBlock
        implements IBE<ShaftConnectorBlockEntity>, BlockSubLevelAssemblyListener {

    private static final VoxelShape SHAPE_UP = Shapes.or(
        box(6, 0, 6, 10, 4, 10),
        box(4, 4, 4, 12, 10, 12));
    private static final VoxelShape SHAPE_DOWN = Shapes.or(
        box(6, 12, 6, 10, 16, 10),
        box(4, 6, 4, 12, 12, 12));
    private static final VoxelShape SHAPE_NORTH = Shapes.or(
        box(6, 6, 12, 10, 10, 16),
        box(4, 4, 6, 12, 12, 12));
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(
        box(6, 6, 0, 10, 10, 4),
        box(4, 4, 4, 12, 12, 10));
    private static final VoxelShape SHAPE_EAST = Shapes.or(
        box(0, 6, 6, 4, 10, 10),
        box(4, 4, 4, 10, 12, 12));
    private static final VoxelShape SHAPE_WEST = Shapes.or(
        box(12, 6, 6, 16, 10, 10),
        box(6, 4, 4, 12, 12, 12));

    public ShaftConnectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case DOWN -> SHAPE_DOWN;
            case NORTH -> SHAPE_NORTH;
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            case UP -> SHAPE_UP;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        boolean bellows = stack.is(Items.DRIED_KELP);
        if ((!bellows && !AllBlocks.SHAFT.isIn(stack)) || !player.mayBuild())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide)
            return ItemInteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ShaftConnectorBlockEntity connector)
            connector.setBellows(bellows);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hitResult) {
        if (!player.mayBuild() || !player.isShiftKeyDown())
            return InteractionResult.PASS;
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty())
            return InteractionResult.PASS;
        if (level.isClientSide)
            return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ShaftConnectorBlockEntity connector)
            connector.disconnect();
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof ShaftConnectorBlockEntity connector
                && !connector.isStructureAssembling())
            connector.disconnect();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // Structure moves keep the persisted pair; only the stored endpoint positions change.
    @Override
    public void beforeMove(ServerLevel originLevel, ServerLevel newLevel, BlockState newState,
                           BlockPos oldPos, BlockPos newPos) {
        ShaftConnectorBlockEntity.beforeStructureMove(originLevel, oldPos, newLevel, newPos);
    }

    @Override
    public void afterMove(ServerLevel oldLevel, ServerLevel newLevel, BlockState state,
                          BlockPos oldPos, BlockPos newPos) {
        ShaftConnectorBlockEntity.afterStructureMove(newLevel, newPos);
    }

    @Override
    public Class<ShaftConnectorBlockEntity> getBlockEntityClass() {
        return ShaftConnectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ShaftConnectorBlockEntity> getBlockEntityType() {
        return ShaftConnectors.BLOCK_ENTITY.get();
    }
}
