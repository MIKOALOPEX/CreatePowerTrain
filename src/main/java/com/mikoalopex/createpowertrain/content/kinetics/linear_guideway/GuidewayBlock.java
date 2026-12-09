package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.placement.PoleHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.world.item.BlockItem;
import java.util.function.Predicate;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Inspired by Create: Linear Bearing. */
public final class GuidewayBlock extends DirectionalKineticBlock
        implements IBE<GuidewayBlockEntity>, BlockSubLevelAssemblyListener {
    static final IntegerProperty ROLL = IntegerProperty.create("roll", 0, 3);
    static final IntegerProperty CAPS = IntegerProperty.create("caps", 0, 3);
    static final IntegerProperty JOINS = IntegerProperty.create("joins", 0, 3);
    static final IntegerProperty SLIDER = IntegerProperty.create("slider", 0, 3);
    static final IntegerProperty SHAFT_ENDS = IntegerProperty.create("shaft_ends", 0, 3);
    static final BooleanProperty SHAFT = BooleanProperty.create("shaft");
    static final int EMPTY = 0, DEFAULT_SLIDER = 1, INSERTED_SLIDER = 2, SHAFT_SLIDER = 3;

    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new ExtensionHelper());

    public GuidewayBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH)
            .setValue(ROLL, 0).setValue(CAPS, 0).setValue(JOINS, 0).setValue(SLIDER, DEFAULT_SLIDER).setValue(SHAFT, false).setValue(SHAFT_ENDS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROLL, CAPS, JOINS, SLIDER, SHAFT, SHAFT_ENDS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var deployer = AllBlocks.DEPLOYER.get();
        BlockState orientation = deployer.getStateForPlacement(context);
        Direction top = orientation.getValue(FACING);
        Direction.Axis axis = deployer.getRotationAxis(orientation);
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown()) {
            BlockState neighbor = preferredGuideway(level, pos, context.getClickedFace(), axis);
            if (neighbor != null) {
                return placementState(defaultBlockState().setValue(FACING, neighbor.getValue(FACING))
                    .setValue(ROLL, neighbor.getValue(ROLL)), level, pos);
            }
        }
        Direction facing = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        return placementState(orient(defaultBlockState(), facing, top), level, pos);
    }

    private static BlockState orient(BlockState state, Direction facing, Direction top) {
        for (int roll = 0; roll < 4; roll++)
            if (GuidewayShapes.top(facing, roll) == top) return state.setValue(FACING, facing).setValue(ROLL, roll);
        return state;
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction clickedFace) {
        Direction facing = state.getValue(FACING);
        Direction top = GuidewayShapes.top(facing, state.getValue(ROLL));
        var deployer = AllBlocks.DEPLOYER.get();
        var axisAlignment = DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE;
        BlockState orientation = deployer.defaultBlockState().setValue(FACING, top).setValue(axisAlignment, false);
        if (deployer.getRotationAxis(orientation) != facing.getAxis()) orientation = orientation.setValue(axisAlignment, true);
        BlockState rotated = deployer.getRotatedBlockState(orientation, clickedFace);
        Direction.Axis axis = deployer.getRotationAxis(rotated);
        Direction newFacing = facing.getClockWise(clickedFace.getAxis());
        if (newFacing.getAxis() != axis) newFacing = Direction.fromAxisAndDirection(axis, facing.getAxisDirection());
        return orient(state, newFacing, rotated.getValue(FACING));
    }

    private static BlockState preferredGuideway(Level level, BlockPos pos, Direction clickedFace, Direction.Axis preferredAxis) {
        BlockState best = null;
        int bestScore = 0;
        for (Direction side : Direction.values()) {
            BlockState candidate = level.getBlockState(pos.relative(side));
            if (!(candidate.getBlock() instanceof GuidewayBlock) || candidate.getValue(FACING).getAxis() != side.getAxis())
                continue;
            BlockState opposite = level.getBlockState(pos.relative(side.getOpposite()));
            int score = joins(candidate, opposite, side.getOpposite()) && !closed(candidate, side.getOpposite()) ? 8 : 1;
            if (side == clickedFace.getOpposite()) score += 4;
            if (side.getAxis() == preferredAxis) score += 2;
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }

    private static BlockState placementState(BlockState placed, Level level, BlockPos pos) {
        Direction facing = placed.getValue(FACING);
        int stops = 0;
        for (Direction side : new Direction[]{facing, facing.getOpposite()}) {
            BlockState adjacent = level.getBlockState(pos.relative(side));
            if (matching(placed, adjacent, side) && closed(adjacent, side.getOpposite())) stops |= bit(placed, side);
        }
        placed = refresh(placed.setValue(CAPS, stops), level, pos);
        return placed.getValue(JOINS) == 0 ? placed : placed.setValue(SLIDER, EMPTY);
    }

    private static final class ExtensionHelper extends PoleHelper<Direction> {
        ExtensionHelper() {
            super(state -> state.getBlock() instanceof GuidewayBlock, state -> state.getValue(FACING).getAxis(), FACING);
        }

        @Override
        public Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.is(Guideways.ITEM.get());
        }

        @Override
        public int attachedPoles(Level level, BlockPos pos, Direction side) {
            BlockState previous = level.getBlockState(pos);
            int length = 0;
            while (!closed(previous, side)) {
                pos = pos.relative(side);
                if (!level.hasChunkAt(pos)) break;
                BlockState next = level.getBlockState(pos);
                if (!(next.getBlock() instanceof GuidewayBlock)) return length;
                if (!joins(previous, next, side)) break;
                previous = next;
                length++;
            }
            return Integer.MAX_VALUE;
        }

        @Override
        public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult hit) {
            PlacementOffset offset = super.getOffset(player, level, state, pos, hit);
            if (offset.isSuccessful())
                offset.withTransform(offset.getTransform().andThen(placed -> placementState(placed.setValue(ROLL, state.getValue(ROLL)), level, offset.getBlockPos())));
            return offset;
        }
    }

    // The canonical model points south: bit 1 is local +Z and bit 2 is local -Z.
    static int bit(BlockState state, Direction side) {
        return side == state.getValue(FACING) ? 1 : 2;
    }

    static boolean closed(BlockState state, Direction side) {
        return (state.getValue(CAPS) & bit(state, side)) != 0;
    }

    static boolean matching(BlockState a, BlockState b, Direction side) {
        return b.getBlock() instanceof GuidewayBlock && a.getValue(FACING) == b.getValue(FACING) && a.getValue(ROLL).equals(b.getValue(ROLL))
            && side.getAxis() == a.getValue(FACING).getAxis();
    }

    static boolean joins(BlockState a, BlockState b, Direction side) {
        return matching(a, b, side) && !closed(a, side) && !closed(b, side.getOpposite());
    }

    static BlockState refresh(BlockState state, BlockGetter level, BlockPos pos) {
        Direction forward = state.getValue(FACING);
        int mask = 0;
        int shaftEnds = state.getValue(SHAFT) ? 3 : 0;
        for (Direction side : new Direction[]{forward, forward.getOpposite()}) {
            BlockState neighbor = level.getBlockState(pos.relative(side));
            if (!joins(state, neighbor, side)) continue;
            int sideBit = bit(state, side);
            mask |= sideBit;
            if (neighbor.getValue(SHAFT)) shaftEnds &= ~sideBit;
        }
        return state.setValue(JOINS, mask).setValue(SHAFT_ENDS, shaftEnds);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side.getAxis() == getRotationAxis(state) ? refresh(state, level, pos) : state;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel server) {
            GuidewayTopology.changed(server);
            if (!old.is(this) && state.getValue(JOINS) == 3 && !GuidewayTopology.inTransfer(server, pos))
                GuidewayTopology.keepOneDefaultSlider(server, pos, state);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (level instanceof ServerLevel server && !replacement.is(this)) {
            GuidewayTopology.changed(server);
            if (!GuidewayTopology.inTransfer(server, pos)) GuidewayTopology.repairBreak(server, pos, state);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        if (!state.getValue(SHAFT) || getRotationAxis(state) != side.getAxis()) return false;
        BlockState next = level.getBlockState(pos.relative(side));
        if (next.getBlock() instanceof GuidewayBlock)
            return joins(state, next, side) && next.getValue(SHAFT);
        return true;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState old, BlockState next) {
        return next.is(this) && old.getValue(FACING) == next.getValue(FACING)
            && old.getValue(ROLL).equals(next.getValue(ROLL))
            && old.getValue(SHAFT) == next.getValue(SHAFT)
            && (!old.getValue(SHAFT) || old.getValue(CAPS).equals(next.getValue(CAPS)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GuidewayShapes.oriented(state.getValue(FACING), state.getValue(ROLL), state.getValue(CAPS), state.getValue(SLIDER) != EMPTY, false);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        var helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (player.mayBuild() && !player.isShiftKeyDown() && helper.matchesItem(stack))
            return helper.getOffset(player, level, state, pos, hit)
                .placeInWorld(level, (BlockItem) stack.getItem(), player, hand, hit);
        if (!player.mayBuild() || !AllBlocks.GANTRY_SHAFT.isIn(stack))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) GuidewayTopology.installShaft(server, pos, player);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || !player.getOffhandItem().isEmpty() || state.getValue(SLIDER) == EMPTY) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) GuidewaySliderEntity.assemble(server, pos, state, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void beforeMove(ServerLevel oldLevel, ServerLevel newLevel, BlockState state, BlockPos oldPos, BlockPos newPos) {
        GuidewayTopology.beforeMove(oldLevel, oldPos, newPos);
    }

    @Override
    public void afterMove(ServerLevel oldLevel, ServerLevel newLevel, BlockState state, BlockPos oldPos, BlockPos newPos) {
        GuidewayTopology.afterMove(oldLevel, newLevel, oldPos, newPos);
    }

    @Override
    public Class<GuidewayBlockEntity> getBlockEntityClass() { return GuidewayBlockEntity.class; }

    @Override
    public BlockEntityType<? extends GuidewayBlockEntity> getBlockEntityType() { return Guideways.TRACK_ENTITY.get(); }
}
