package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.items.hose_wrench.HoseWrenchRelocationClientState;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCompat;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = CreatePowertrain.MODID, value = Dist.CLIENT)
public final class GuidewayWrenchClient {
    private static final String OUTLINE = "createpowertrain:guideway_wrench";
    private static final int[] MODE_ORDER = {2, 0, 1};
    private static int selectedMode;

    private GuidewayWrenchClient() {}

    private static BlockHitResult target(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator()
                || !mc.player.mayBuild() || HoseWrenchRelocationClientState.active()
                || (!(mc.player.getMainHandItem().getItem() instanceof WrenchItem)
                    && !(mc.player.getOffhandItem().getItem() instanceof WrenchItem))
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        return mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof GuidewayBlock ? hit : null;
    }

    public static boolean toolbarVisible() {
        Minecraft mc = Minecraft.getInstance();
        return target(mc) != null && !mc.player.isShiftKeyDown();
    }

    public static int selectedMode() { return selectedMode; }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        if (!Screen.hasAltDown() || event.getScrollDeltaY() == 0 || !toolbarVisible()) return;
        selectedMode = Math.floorMod(selectedMode + (event.getScrollDeltaY() > 0 ? -1 : 1), MODE_ORDER.length);
        sync();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void syncBeforeUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && !event.isCanceled()
                && target(Minecraft.getInstance()) != null
                && Minecraft.getInstance().player.getItemInHand(event.getHand()).getItem() instanceof WrenchItem) sync();
    }

    private static void sync() { PacketDistributor.sendToServer(new GuidewayWrench.Mode(MODE_ORDER[selectedMode])); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void predict(PlayerInteractEvent.RightClickBlock event) {
        if (selectedMode == 0 || !event.getLevel().isClientSide || HoseWrenchRelocationClientState.active()
                || !(event.getItemStack().getItem() instanceof WrenchItem)
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof GuidewayBlock)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        BlockHitResult hit = target(mc);
        if (hit == null || selectedMode == 0) {
            for (int i = 0; i < 8; i++) for (int bit : new int[]{1, 2, 4})
                Outliner.getInstance().remove(OUTLINE + i + bit);
            return;
        }
        var pos = hit.getBlockPos();
        var state = mc.level.getBlockState(pos);
        Direction forward = state.getValue(GuidewayBlock.FACING);
        int zone = selectedMode == 2 ? 0 : GuidewayWrench.zone(state, hit);
        double start = selectedMode == 2 ? 0 : zone < 0 ? 0 : zone > 0 ? .75 : .25;
        double end = selectedMode == 2 ? 1 : zone < 0 ? .25 : zone > 0 ? 1 : .75;
        if (forward.getAxisDirection() == Direction.AxisDirection.NEGATIVE) {
            double old = start;
            start = 1 - end;
            end = 1 - old;
        }
        Vec3[] points = new Vec3[8];
        for (int i = 0; i < points.length; i++) {
            double x = i & 1, y = (i >> 1) & 1, z = (i >> 2) & 1;
            Vec3 local = switch (forward.getAxis()) {
                case X -> new Vec3(x == 0 ? start : end, y, z);
                case Y -> new Vec3(x, y == 0 ? start : end, z);
                case Z -> new Vec3(x, y, z == 0 ? start : end);
            };
            points[i] = SableStructureCompat.projectFromBlockToWorld(mc.level, pos, Vec3.atLowerCornerOf(pos).add(local));
        }
        for (int i = 0; i < 8; i++) for (int bit : new int[]{1, 2, 4}) {
            if ((i & bit) != 0) continue;
            Outliner.getInstance().showLine(OUTLINE + i + bit, points[i], points[i | bit])
                .colored(0x70FF33).lineWidth(1 / 16f).disableLineNormals();
        }
    }

}
