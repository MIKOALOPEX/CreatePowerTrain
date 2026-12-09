package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.items.hose_wrench.HoseWrenchRelocation;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = CreatePowertrain.MODID)
public final class GuidewayWrench {
    private static final String MODE = "createpowertrain:guideway_shaft_mode";

    private GuidewayWrench() {}

    public record Mode(int mode) implements CustomPacketPayload {
        public static final Type<Mode> TYPE = new Type<>(CreatePowertrain.path("guideway_wrench_mode"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mode> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Mode::mode, Mode::new);
        @Override public Type<Mode> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(CreatePowertrain.MODID).optional().playToServer(Mode.TYPE, Mode.CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player
                        && (player.getMainHandItem().getItem() instanceof WrenchItem
                            || player.getOffhandItem().getItem() instanceof WrenchItem))
                    player.getPersistentData().putInt(MODE, Math.floorMod(packet.mode(), 3));
            }));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || !player.mayBuild()
                || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getItemStack().getItem() instanceof WrenchItem)
                || HoseWrenchRelocation.hasPending(player)) return;
        BlockState state = level.getBlockState(event.getPos());
        if (!(state.getBlock() instanceof GuidewayBlock)) return;
        if (player.getPersistentData().getInt(MODE) == 2) return;
        if (player.getPersistentData().getInt(MODE) == 1)
            GuidewayTopology.removeShaft(level, event.getPos(), player, player.isShiftKeyDown());
        else GuidewayTopology.changeSlot(level, event.getPos(), state, zone(state, event.getHitVec()), player);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void beforeBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getState().getBlock() instanceof GuidewayBlock)) return;
        if (event.getPlayer().getPersistentData().getInt(MODE) == 2
                && event.getPlayer().getMainHandItem().getItem() instanceof WrenchItem) return;
        var segment = GuidewayTopology.segment(level, event.getPos(), event.getState());
        if (!GuidewayTopology.hasActive(level, segment)
                || segment.cells().stream().noneMatch(pos -> level.getBlockState(pos).getValue(GuidewayBlock.SHAFT))) return;
        event.setCanceled(true);
        GuidewayTopology.message(event.getPlayer(), "unload_all");
    }

    static int zone(BlockState state, BlockHitResult hit) {
        Vec3 local = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()));
        double distance = local.get(state.getValue(GuidewayBlock.FACING).getAxis())
            * state.getValue(GuidewayBlock.FACING).getAxisDirection().getStep();
        return distance > .25 ? 1 : distance < -.25 ? -1 : 0;
    }
}
