package com.mikoalopex.createpowertrain.content.kinetics.starter;

import java.util.List;

import org.jetbrains.annotations.NotNull;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;

import net.createmod.catnip.lang.Lang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Gunpowder starter. One gunpowder starts a five second generation phase at
 * 256 RPM / 1600 SU, followed by a thirty second cooldown.
 *
 * <p>The activation time is stored as an absolute game time timestamp and all
 * phases are derived from it. A chunk that is unloaded during a cycle therefore
 * resumes the correct phase (or becomes idle) when it is loaded again, without
 * keeping the chunk loaded in the meantime. This block never forces chunk
 * loading; only Create's normal kinetic network updates are used.</p>
 */
public class StarterBlockEntity extends GeneratingKineticBlockEntity {

    private static final int ACTIVE_TICKS = 5 * 20;
    private static final int COOLDOWN_TICKS = 30 * 20;
    private static final float OUTPUT_SPEED = 256.0f;
    // Create multiplies a generator's capacity coefficient by |generated speed| in RPM.
    // 6.25 * 256 RPM = 1600 SU.
    private static final float OUTPUT_STRESS_COEFFICIENT = 1600.0f / OUTPUT_SPEED;

    private static final String ACTIVATION_TICK_TAG = "ActivationTick";
    private static final String COOLING_DOWN_KEY = "createpowertrain.starter.cooling_down";
    private static final String ROTATION_DIRECTION_KEY = "createpowertrain.starter.rotation_direction";

    private final IItemHandler itemHandler = new StarterItemHandler();

    private ScrollOptionBehaviour<RotationDirection> directionControl;
    private long activationTick = -1;
    private State lastState = State.IDLE;

    public StarterBlockEntity(BlockPos pos, BlockState state) {
        this(StarterRegistration.BLOCK_ENTITY.get(), pos, state);
    }

    public StarterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        directionControl = new ScrollOptionBehaviour<>(RotationDirection.class,
            Component.translatable(ROTATION_DIRECTION_KEY), this, new StarterValueBoxTransform());
        directionControl.withCallback(value -> {
            if (getState() == State.ACTIVE)
                updateGeneratedRotation();
        });
        behaviours.add(directionControl);
    }

    /**
     * Consumes one gunpowder and starts a cycle when the starter is idle.
     */
    public boolean tryActivate(Player player, InteractionHand hand) {
        if (level == null || level.isClientSide)
            return false;

        State state = getState();
        if (state == State.COOLDOWN) {
            if (player != null && !(player instanceof FakePlayer))
                player.displayClientMessage(Component.translatable(COOLING_DOWN_KEY), true);
            return false;
        }
        if (state != State.IDLE)
            return false;

        if (player != null && !player.isCreative()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.is(Items.GUNPOWDER))
                return false;
            held.shrink(1);
        }

        startActivation();
        return true;
    }

    private void startActivation() {
        if (level == null || level.isClientSide)
            return;
        activationTick = level.getGameTime();
        lastState = State.ACTIVE;
        setChanged();
        // Native generator update creates the network and publishes speed/capacity.
        updateGeneratedRotation();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;

        State state = getState();
        if (lastState == State.ACTIVE && state == State.COOLDOWN) {
            // Active phase ended: drop the generated speed through Create's native path.
            updateGeneratedRotation();
        } else if (state == State.IDLE && lastState != State.IDLE) {
            // Cooldown finished (including after an unloaded chunk resumes): ensure the starter is stopped.
            updateGeneratedRotation();
        }

        if (state == State.IDLE && activationTick >= 0) {
            activationTick = -1;
            setChanged();
        }
        lastState = state;
    }

    @Override
    public float getGeneratedSpeed() {
        return getState() == State.ACTIVE ? getDirection() * OUTPUT_SPEED : 0;
    }

    @Override
    public float calculateAddedStressCapacity() {
        if (getState() != State.ACTIVE) {
            lastCapacityProvided = 0;
            return 0;
        }
        lastCapacityProvided = OUTPUT_STRESS_COEFFICIENT;
        return OUTPUT_STRESS_COEFFICIENT;
    }

    private int getDirection() {
        return directionControl.get() == RotationDirection.CLOCKWISE ? 1 : -1;
    }

    /**
     * Phase is always recomputed from the saved timestamp and current game time.
     */
    public State getState() {
        if (level == null || activationTick < 0)
            return State.IDLE;
        return phaseAt(activationTick, level.getGameTime());
    }

    static State phaseAt(long activationTick, long gameTime) {
        if (activationTick < 0) return State.IDLE;
        long elapsed = gameTime - activationTick;
        if (elapsed < ACTIVE_TICKS)
            return State.ACTIVE;
        if (elapsed < ACTIVE_TICKS + COOLDOWN_TICKS)
            return State.COOLDOWN;
        return State.IDLE;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (activationTick >= 0)
            tag.putLong(ACTIVATION_TICK_TAG, activationTick);
        else
            tag.remove(ACTIVATION_TICK_TAG);
        super.write(tag, registries, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        activationTick = tag.contains(ACTIVATION_TICK_TAG) ? tag.getLong(ACTIVATION_TICK_TAG) : -1;
        super.read(tag, registries, clientPacket);

        // Ask the generating base class to reconcile speed and network from the
        // restored timestamp on the next tick. This also covers stale saved speed
        // when a chunk was unloaded for longer than the remaining cycle.
        if (!clientPacket && activationTick >= 0)
            reActivateSource = true;
        lastState = getState();
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, StarterRegistration.BLOCK_ENTITY.get(),
            (be, side) -> be.getItemHandler());
    }

    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * One-slot insert-only handler used by funnels and mechanical arms.
     * Inserting gunpowder consumes it immediately and starts a cycle.
     */
    private final class StarterItemHandler implements IItemHandler {

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!stack.is(Items.GUNPOWDER) || getState() != State.IDLE)
                return stack;
            ItemStack remainder = stack.copy();
            remainder.shrink(1);
            if (!simulate)
                startActivation();
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.is(Items.GUNPOWDER);
        }
    }

    /** The single control follows the top panel through all six block orientations. */
    static class StarterValueBoxTransform extends ValueBoxTransform.Sided {
        @Override
        protected Vec3 getSouthLocation() {
            return new Vec3(8.0 / 16, 14.01 / 16, 4.5 / 16);
        }

        @Override
        public Vec3 getLocalOffset(net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockState state) {
            Direction facing = state.getValue(StarterBlock.FACING);
            Vec3 offset = net.createmod.catnip.math.VecHelper.rotateCentered(getSouthLocation(),
                net.createmod.catnip.math.AngleHelper.verticalAngle(facing), Direction.Axis.X);
            return net.createmod.catnip.math.VecHelper.rotateCentered(offset,
                net.createmod.catnip.math.AngleHelper.horizontalAngle(facing), Direction.Axis.Y);
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction side) {
            Direction facing = state.getValue(StarterBlock.FACING);
            return side == (facing == Direction.UP ? Direction.NORTH
                : facing == Direction.DOWN ? Direction.SOUTH : Direction.UP);
        }

        @Override
        public float getScale() {
            return 0.375f;
        }
    }

    public enum RotationDirection implements INamedIconOptions {

        CLOCKWISE(AllIcons.I_REFRESH),
        COUNTER_CLOCKWISE(AllIcons.I_ROTATE_CCW);

        private final String translationKey;
        private final AllIcons icon;

        RotationDirection(AllIcons icon) {
            this.icon = icon;
            this.translationKey = "create.generic." + Lang.asId(name());
        }

        @Override
        public AllIcons getIcon() {
            return icon;
        }

        @Override
        public String getTranslationKey() {
            return translationKey;
        }
    }

    public enum State {
        IDLE,
        ACTIVE,
        COOLDOWN
    }
}
