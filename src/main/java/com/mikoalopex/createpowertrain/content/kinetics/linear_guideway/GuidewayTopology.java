package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import static com.mikoalopex.createpowertrain.content.kinetics.linear_guideway.GuidewayBlock.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.createmod.catnip.data.WorldAttached;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class GuidewayTopology {
    private static final WorldAttached<GuidewayTopology> WORLDS = new WorldAttached<>(level -> new GuidewayTopology());
    private final Set<GuidewaySliderEntity> sliders = new LinkedHashSet<>();
    private final Map<BlockPos, Long> transfers = new HashMap<>();
    private long revision, stressRevision;

    private GuidewayTopology() {}

    static GuidewayTopology of(ServerLevel level) { return WORLDS.get(level); }
    private static LevelChunk plotChunk(ServerLevel level, BlockPos pos) {
        var container = SubLevelContainer.getContainer(level);
        return container == null ? null : container.getChunk(new ChunkPos(pos));
    }

    static boolean loaded(ServerLevel level, BlockPos pos) {
        return plotChunk(level, pos) != null || level.hasChunkAt(pos);
    }

    static BlockEntity blockEntity(ServerLevel level, BlockPos pos) {
        LevelChunk plot = plotChunk(level, pos);
        return plot == null ? level.getBlockEntity(pos) : plot.getBlockEntity(pos);
    }

    static long revision(ServerLevel level) { return of(level).revision; }
    static long stressRevision(ServerLevel level) { return of(level).stressRevision; }
    static void occupancyChanged(ServerLevel level) { of(level).stressRevision++; }
    static void changed(ServerLevel level) {
        var topology = of(level);
        topology.revision++;
        topology.stressRevision++;
    }
    static void track(ServerLevel level, GuidewaySliderEntity slider) { if (of(level).sliders.add(slider)) occupancyChanged(level); }
    static void forget(ServerLevel level, GuidewaySliderEntity slider) { if (of(level).sliders.remove(slider)) occupancyChanged(level); }

    static boolean inTransfer(ServerLevel level, BlockPos pos) {
        return of(level).transfers.getOrDefault(pos, Long.MIN_VALUE) == level.getGameTime();
    }

    static void beforeMove(ServerLevel level, BlockPos oldPos, BlockPos newPos) {
        Map<BlockPos, Long> transfers = of(level).transfers;
        transfers.values().removeIf(tick -> tick != level.getGameTime());
        transfers.put(oldPos.immutable(), level.getGameTime());
    }

    static void endTransfer(ServerLevel level, BlockPos pos) { of(level).transfers.remove(pos); }

    static void afterMove(ServerLevel oldLevel, ServerLevel newLevel, BlockPos oldPos, BlockPos newPos) {
        for (GuidewaySliderEntity slider : List.copyOf(of(oldLevel).sliders)) slider.hostMoved(oldPos, newLevel, newPos);
        changed(newLevel);
    }

    record Segment(BlockPos first, BlockPos last, Direction forward, List<BlockPos> cells, boolean complete) {
        boolean contains(BlockPos pos) {
            int offset = along(first, pos, forward);
            return offset >= 0 && offset < cells.size() && first.relative(forward, offset).equals(pos);
        }
    }

    static int along(BlockPos a, BlockPos b, Direction direction) {
        return (b.getX() - a.getX()) * direction.getStepX() + (b.getY() - a.getY()) * direction.getStepY()
            + (b.getZ() - a.getZ()) * direction.getStepZ();
    }

    static Segment segment(ServerLevel level, BlockPos pos, BlockState state) {
        Direction forward = state.getValue(FACING);
        End first = end(level, pos, state, forward.getOpposite());
        End last = end(level, pos, state, forward);
        int length = along(first.pos, last.pos, forward) + 1;
        List<BlockPos> cells = new ArrayList<>(length);
        for (int i = 0; i < length; i++) cells.add(first.pos.relative(forward, i));
        return new Segment(first.pos, last.pos, forward, List.copyOf(cells), first.complete && last.complete);
    }

    private record End(BlockPos pos, boolean complete) {}

    private static End end(ServerLevel level, BlockPos start, BlockState state, Direction direction) {
        BlockPos pos = start;
        while (!closed(state, direction)) {
            BlockPos next = pos.relative(direction);
            if (!loaded(level, next)) return new End(pos, false);
            BlockState other = level.getBlockState(next);
            if (!joins(state, other, direction)) break;
            pos = next;
            state = other;
        }
        return new End(pos, true);
    }

    static boolean hasActive(ServerLevel level, Segment segment) {
        return of(level).sliders.stream().anyMatch(slider -> segment.contains(slider.hostPosition()));
    }

    static boolean lockWouldOverlap(ServerLevel level, BlockPos pos) {
        return of(level).sliders.stream().anyMatch(slider -> slider.overlaps(pos));
    }

    static void changeSlot(ServerLevel level, BlockPos pos, BlockState state, int end, Player player) {
        if (end == 0) {
            if (!player.isShiftKeyDown() && state.getValue(SLIDER) == EMPTY && lockWouldOverlap(level, pos)) {
                message(player, "occupied");
                return;
            }
            int current = state.getValue(SLIDER);
            int next = player.isShiftKeyDown() ? EMPTY
                : current == EMPTY || current == SHAFT_SLIDER ? INSERTED_SLIDER : SHAFT_SLIDER;
            set(level, pos, state.setValue(SLIDER, next));
            return;
        }
        Direction side = end > 0 ? state.getValue(FACING) : state.getValue(FACING).getOpposite();
        BlockPos next = pos.relative(side);
        if (!loaded(level, next)) { message(player, "unloaded"); return; }
        BlockState other = level.getBlockState(next);
        boolean paired = matching(state, other, side);
        boolean close = !closed(state, side);
        if (paired && !level.mayInteract(player, next)) return;
        if (close && of(level).sliders.stream().anyMatch(slider -> slider.crosses(pos, side))) {
            message(player, "occupied");
            return;
        }
        if (!close && wouldOpenPoweredSegment(level, pos, state, side, next, other, paired)) {
            message(player, "needs_stop");
            return;
        }
        set(level, pos, cap(state, side, close));
        if (paired) set(level, next, cap(level.getBlockState(next), side.getOpposite(), close));
    }

    private static boolean wouldOpenPoweredSegment(ServerLevel level, BlockPos pos, BlockState state,
            Direction side, BlockPos next, BlockState other, boolean paired) {
        Segment a = segment(level, pos, state);
        if (!a.complete) return true;
        BlockPos far = side == a.forward ? a.first : a.last;
        Direction farSide = side.getOpposite();
        if (closed(level.getBlockState(far), farSide)) return false;
        boolean powered = a.cells.stream().anyMatch(p -> level.getBlockState(p).getValue(SHAFT));
        if (!paired) return powered;
        Segment b = segment(level, next, other);
        if (!b.complete) return true;
        BlockPos bFar = side == b.forward ? b.last : b.first;
        return !closed(level.getBlockState(bFar), side)
            && (powered || b.cells.stream().anyMatch(p -> level.getBlockState(p).getValue(SHAFT)));
    }

    private static BlockState cap(BlockState state, Direction side, boolean close) {
        int bit = bit(state, side), mask = state.getValue(CAPS);
        return state.setValue(CAPS, close ? mask | bit : mask & ~bit);
    }

    static void set(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState old = level.getBlockState(pos);
        state = refresh(state, level, pos);
        if (old == state) return;
        if (old.getValue(SHAFT) != state.getValue(SHAFT) || !old.getValue(CAPS).equals(state.getValue(CAPS)))
            KineticBlockEntity.switchToBlockState(level, pos, state);
        else level.setBlock(pos, state, Block.UPDATE_ALL);
        changed(level);
    }

    static void keepOneDefaultSlider(ServerLevel level, BlockPos pos, BlockState state) {
        boolean kept = false;
        for (BlockPos cell : segment(level, pos, state).cells()) {
            BlockState rail = level.getBlockState(cell);
            if (rail.getValue(SLIDER) != DEFAULT_SLIDER) continue;
            if (kept) set(level, cell, rail.setValue(SLIDER, EMPTY));
            kept = true;
        }
    }

    static void repairBreak(ServerLevel level, BlockPos pos, BlockState removed) {
        Direction forward = removed.getValue(FACING);
        BlockPos a = pos.relative(forward.getOpposite()), b = pos.relative(forward);
        BlockState left = level.getBlockState(a), right = level.getBlockState(b);
        boolean l = joins(removed, left, forward.getOpposite());
        boolean r = joins(removed, right, forward);
        Segment leftSection = l ? segment(level, a, left) : null;
        Segment rightSection = r ? segment(level, b, right) : null;
        boolean lowClosed = l ? closed(level.getBlockState(leftSection.first), forward.getOpposite())
            : closed(removed, forward.getOpposite());
        boolean highClosed = r ? closed(level.getBlockState(rightSection.last), forward)
            : closed(removed, forward);
        boolean powered = removed.getValue(SHAFT) || hasShaft(level, leftSection) || hasShaft(level, rightSection);
        if (!powered && !(lowClosed && highClosed)) return;
        if (l) set(level, a, cap(left, forward, true));
        if (r) set(level, b, cap(right, forward.getOpposite(), true));
    }

    private static boolean hasShaft(ServerLevel level, Segment segment) {
        return segment != null && segment.cells.stream().anyMatch(p -> level.getBlockState(p).getValue(SHAFT));
    }

    static void installShaft(ServerLevel level, BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        List<BlockPos> targets = List.of(pos);
        if (state.getValue(CAPS) != 0) {
            Segment section = segment(level, pos, state);
            if (!section.complete) { message(player, "unloaded"); return; }
            targets = section.cells;
        }
        List<BlockPos> missing = targets.stream()
            .filter(p -> !level.getBlockState(p).getValue(SHAFT)).toList();
        if (missing.isEmpty()) return;
        if (!editable(level, player, missing)) return;
        int shortfall = GuidewayShaftInventory.consume(player, missing.size());
        if (shortfall != 0) { message(player, "missing_shafts", shortfall); return; }
        for (BlockPos p : missing) set(level, p, level.getBlockState(p).setValue(SHAFT, true));
    }

    static void removeShaft(ServerLevel level, BlockPos pos, Player player, boolean all) {
        BlockState state = level.getBlockState(pos);
        Segment section = segment(level, pos, state);
        if (!section.complete) { message(player, "unloaded"); return; }
        if (!all && hasActive(level, section)) { message(player, "unload_all"); return; }
        List<BlockPos> changed = (all ? section.cells : List.of(pos)).stream()
            .filter(p -> level.getBlockState(p).getValue(SHAFT)).toList();
        if (!editable(level, player, changed)) return;
        for (BlockPos p : changed) set(level, p, level.getBlockState(p).setValue(SHAFT, false));
        GuidewayShaftInventory.refund(player, changed.size());
    }

    static int countAssignedSliders(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getValue(SHAFT)) return 0;
        Direction forward = state.getValue(FACING);
        if (joins(state, level.getBlockState(pos.relative(forward.getOpposite())), forward.getOpposite())
                && level.getBlockState(pos.relative(forward.getOpposite())).getValue(SHAFT)) return 0;
        int count = 0, length = 0;
        BlockPos cell = pos;
        BlockState rail = state;
        while (rail.getValue(SHAFT)) {
            length++;
            if (rail.getValue(SLIDER) != EMPTY) count++;
            BlockPos next = cell.relative(forward);
            if (closed(rail, forward) || !loaded(level, next)) break;
            BlockState neighbor = level.getBlockState(next);
            if (!joins(rail, neighbor, forward)) break;
            cell = next;
            rail = neighbor;
        }
        for (GuidewaySliderEntity slider : of(level).sliders) {
            BlockPos occupied = slider.hostPosition();
            if (occupied == null) continue;
            int distance = along(pos, occupied, forward);
            if (distance >= 0 && distance < length && pos.relative(forward, distance).equals(occupied)) count++;
        }
        return count;
    }

    private static boolean editable(ServerLevel level, Player player, List<BlockPos> cells) {
        return cells.stream().allMatch(p -> level.mayInteract(player, p));
    }

    static void message(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("createpowertrain.guideway." + key, args)
            .withStyle(ChatFormatting.RED), true);
    }
}
