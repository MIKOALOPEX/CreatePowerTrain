package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.Config;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * Block item with a two-step pairing gesture. The first placement stores the
 * new port in this stack's custom data; a later placement or a click on an
 * existing port connects to it. Sneak-use only clears the pending selection.
 */
public class ShaftConnectorItem extends BlockItem {

    private static final String TAG_DIMENSION = "ShaftConnectorDimension";
    private static final String TAG_POS = "ShaftConnectorPos";
    private static final String TAG_BODY = "ShaftConnectorBody";
    private static final String TAG_ENDPOINT = "ShaftConnectorEndpoint";

    private static final String MSG_OUT_OF_RANGE = "createpowertrain.shaft_connector.out_of_range";
    private static final String MSG_CONNECT_FAILED = "createpowertrain.shaft_connector.connect_failed";

    public ShaftConnectorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null)
            return InteractionResult.PASS;
        if (!player.mayBuild())
            return InteractionResult.PASS;

        ItemStack stack = context.getItemInHand();
        Selection selection = readSelection(stack);
        if (player.isShiftKeyDown()) {
            if (selection == null)
                return super.useOn(context);
            if (!level.isClientSide)
                clearSelection(stack);
            return InteractionResult.SUCCESS;
        }

        if (level.getBlockEntity(context.getClickedPos()) instanceof ShaftConnectorBlockEntity clicked) {
            if (!level.isClientSide)
                handlePortClick(player, stack, level, selection, clicked);
            return InteractionResult.SUCCESS;
        }

        BlockPos target = new BlockPlaceContext(context).getClickedPos();
        Vec3 anchor = placementAnchor(level, target, context.getClickedFace());
        if (selection != null) {
            ShaftConnectorBlockEntity source = resolve(level, selection);
            if (source == null) {
                if (!level.isClientSide)
                    clearSelection(stack);
                selection = null;
            } else if (!withinRange(source, anchor)) {
                if (!level.isClientSide)
                    message(player, MSG_OUT_OF_RANGE);
                return InteractionResult.FAIL;
            }
        }

        InteractionResult result = super.useOn(context);
        if (level.isClientSide || !result.consumesAction())
            return result;
        if (!(level.getBlockEntity(target) instanceof ShaftConnectorBlockEntity placed))
            return result;

        if (selection == null) {
            writeSelection(stack, Selection.of(level, placed));
            return result;
        }
        ShaftConnectorBlockEntity source = resolve(level, selection);
        if (source == null || !withinRange(source, anchor) || !ShaftConnectorBlockEntity.tryConnect(source, placed)) {
            message(player, MSG_CONNECT_FAILED);
            return result;
        }
        clearSelection(stack);
        return result;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && readSelection(stack) != null) {
            if (!level.isClientSide)
                clearSelection(stack);
            return InteractionResultHolder.success(stack);
        }
        return super.use(level, player, hand);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!level.isClientSide && entity instanceof Player player && !isHeld(player, stack, isSelected))
            clearSelection(stack);
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    private static boolean isHeld(Player player, ItemStack stack, boolean selected) {
        return selected || player.getMainHandItem() == stack || player.getOffhandItem() == stack;
    }

    private static void handlePortClick(Player player, ItemStack stack, Level level,
            @Nullable Selection selection, ShaftConnectorBlockEntity clicked) {
        if (!player.mayBuild())
            return;
        if (selection == null) {
            writeSelection(stack, Selection.of(level, clicked));
            return;
        }
        if (selection.matches(level, clicked)) {
            clearSelection(stack);
            return;
        }
        ShaftConnectorBlockEntity source = resolve(level, selection);
        if (source == null) {
            clearSelection(stack);
            writeSelection(stack, Selection.of(level, clicked));
            return;
        }
        if (!withinRange(source, clicked.worldAnchor())) {
            message(player, MSG_OUT_OF_RANGE);
            return;
        }
        if (!ShaftConnectorBlockEntity.tryConnect(source, clicked)) {
            message(player, MSG_CONNECT_FAILED);
            return;
        }
        clearSelection(stack);
    }

    /** Matches the block entity's anchor so the pre-check and the connect check agree. */
    static Vec3 placementAnchor(Level level, BlockPos target, Direction face) {
        Vec3 local = Vec3.atCenterOf(target)
            .add(face.getStepX() / 16.0, face.getStepY() / 16.0, face.getStepZ() / 16.0);
        return SableStructureCompat.projectFromBlockToWorld(level, target, local);
    }

    private static boolean withinRange(ShaftConnectorBlockEntity source, Vec3 targetAnchor) {
        double maxLength = Config.shaftConnectorMaxLength;
        return source.worldAnchor().distanceToSqr(targetAnchor) <= maxLength * maxLength;
    }

    @Nullable
    static ShaftConnectorBlockEntity resolve(Level level, Selection selection) {
        if (!level.dimension().location().equals(selection.dimension()))
            return null;
        return ShaftConnectorBlockEntity.find(level, selection.pos(), selection.body(), selection.endpoint());
    }

    private static void message(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    @Nullable
    static Selection readSelection(ItemStack stack) {
        CompoundTag tag = readTag(stack);
        if (!tag.hasUUID(TAG_ENDPOINT) || !tag.contains(TAG_POS) || !tag.contains(TAG_DIMENSION))
            return null;
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(TAG_DIMENSION));
        if (dimension == null)
            return null;
        UUID body = tag.hasUUID(TAG_BODY) ? tag.getUUID(TAG_BODY) : null;
        return new Selection(dimension, BlockPos.of(tag.getLong(TAG_POS)), body, tag.getUUID(TAG_ENDPOINT));
    }

    private static void writeSelection(ItemStack stack, Selection selection) {
        if (stack.isEmpty())
            return;
        CompoundTag tag = readTag(stack);
        tag.putString(TAG_DIMENSION, selection.dimension().toString());
        tag.putLong(TAG_POS, selection.pos().asLong());
        if (selection.body() != null)
            tag.putUUID(TAG_BODY, selection.body());
        else
            tag.remove(TAG_BODY);
        tag.putUUID(TAG_ENDPOINT, selection.endpoint());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static void clearSelection(ItemStack stack) {
        if (stack.isEmpty())
            return;
        CompoundTag tag = readTag(stack);
        tag.remove(TAG_DIMENSION);
        tag.remove(TAG_POS);
        tag.remove(TAG_BODY);
        tag.remove(TAG_ENDPOINT);
        if (tag.isEmpty())
            stack.remove(DataComponents.CUSTOM_DATA);
        else
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static CompoundTag readTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    record Selection(ResourceLocation dimension, BlockPos pos, @Nullable UUID body, UUID endpoint) {

        static Selection of(Level level, ShaftConnectorBlockEntity connector) {
            return new Selection(level.dimension().location(), connector.getBlockPos(),
                SableStructureCompat.containingSubLevelId(level, connector.getBlockPos()),
                connector.endpointId());
        }

        boolean matches(Level level, ShaftConnectorBlockEntity connector) {
            return dimension.equals(level.dimension().location())
                && pos.equals(connector.getBlockPos())
                && endpoint.equals(connector.endpointId());
        }
    }
}
