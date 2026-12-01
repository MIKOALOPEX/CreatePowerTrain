package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.contraptions.bearing.BearingBlock;
import com.verr1.synaxis.foundation.ui.ldlib.NetworkBlockEntityBlockUi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Two-axis stress-driven controller. The base stays fixed; the block in front
 * is assembled into a Create BearingContraption and moved by the custom entity.
 * It implements Synaxis' LdLib block-UI contract, so right-click opens the same
 * modular UI framework as native Synaxis machines.
 */
public final class ContraptionControllerBlock extends BearingBlock implements EntityBlock, NetworkBlockEntityBlockUi {
	public static final MapCodec<ContraptionControllerBlock> CODEC = simpleCodec(ContraptionControllerBlock::new);
	public static final BooleanProperty CREATIVE = BooleanProperty.create("creative");

	public ContraptionControllerBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(CREATIVE, false));
	}

	@Override
	protected MapCodec<? extends BearingBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(CREATIVE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState()
			.setValue(FACING, context.getNearestLookingDirection().getOpposite())
			.setValue(CREATIVE, false);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (!allowsEmptyHandUse(player.getMainHandItem().isEmpty(), player.getOffhandItem().isEmpty(),
			player.getPersistentData().contains("CreateAddHoseRelocationOwner"))
			|| player.isSpectator() || !(level.getBlockEntity(pos) instanceof ContraptionControllerBlockEntity controller))
			return InteractionResult.PASS;
		if (level.isClientSide())
			return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown()) {
			controller.toggleAssembly(player);
			return InteractionResult.CONSUME;
		}
		if (!(player instanceof ServerPlayer serverPlayer))
			return InteractionResult.PASS;
		return controller.openSettings(serverPlayer) ? InteractionResult.CONSUME : InteractionResult.PASS;
	}

	static boolean allowsEmptyHandUse(boolean mainEmpty, boolean offEmpty, boolean relocating) {
		// Item interactions can fall back to useWithoutItem even with an occupied hand.
		return mainEmpty && offEmpty && !relocating;
	}

	@Override
	public InteractionResult onWrenched(BlockState state, UseOnContext context) {
		if (context.getPlayer() != null
			&& context.getPlayer().getPersistentData().contains("CreateAddHoseRelocationOwner"))
			return InteractionResult.SUCCESS;
		if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ContraptionControllerBlockEntity controller
			&& controller.isAssembled()) {
			if (context.getLevel().isClientSide())
				return InteractionResult.SUCCESS;
			return controller.disassemble() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
		}
		return super.onWrenched(state, context);
	}

	@Override
	public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
		if (context.getPlayer() != null
			&& context.getPlayer().getPersistentData().contains("CreateAddHoseRelocationOwner"))
			return InteractionResult.SUCCESS;
		return super.onSneakWrenched(state, context);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
		super.neighborChanged(state, level, pos, neighbor, from, moving);
		com.verr1.synaxis.foundation.redstone.RedstoneBlockHooks.forwardNeighborChanged(level, pos, from);
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ContraptionControllerBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
			BlockEntityType<T> type) {
		return (tickLevel, pos, tickState, blockEntity) -> {
			if (blockEntity instanceof ContraptionControllerBlockEntity controller)
				controller.tick();
		};
	}
}
