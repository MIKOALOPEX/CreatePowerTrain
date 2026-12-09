package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.simibubi.create.AllBlocks;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory transactions for installing gantry shafts along a guideway.
 *
 * <p>The selected hotbar slot is already part of {@code items}; hands are
 * therefore not added as separate sources. All inventory scope decisions live
 * in {@link #inventorySlots(Player)} so future sources can be added in one
 * place.</p>
 */
public final class GuidewayShaftInventory {

    private GuidewayShaftInventory() {
    }

    /**
     * Consumes {@code count} gantry shafts from the player's inventory.
     *
     * @return {@code 0} on success, including creative mode, or the number of
     *         missing shafts. On failure no inventory slot is modified.
     */
    public static int consume(Player player, int count) {
        Objects.requireNonNull(player, "player");
        if (count < 0) {
            throw new IllegalArgumentException("count must be non-negative");
        }
        if (count == 0 || player.getAbilities().instabuild) {
            return 0;
        }

        List<ItemStack> slots = inventorySlots(player);
        int available = 0;
        for (ItemStack stack : slots) {
            if (AllBlocks.GANTRY_SHAFT.isIn(stack)) {
                available += stack.getCount();
            }
        }
        if (available < count) {
            return count - available;
        }

        int remaining = count;
        for (ItemStack stack : slots) {
            if (remaining == 0) {
                break;
            }
            if (!AllBlocks.GANTRY_SHAFT.isIn(stack)) {
                continue;
            }
            int taken = Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            remaining -= taken;
        }
        player.getInventory().setChanged();
        return 0;
    }

    /**
     * Returns gantry shafts to the player's inventory, dropping any overflow at
     * the player's feet. Creative players receive nothing.
     */
    public static void refund(Player player, int count) {
        Objects.requireNonNull(player, "player");
        if (count <= 0 || player.getAbilities().instabuild) {
            return;
        }

        ItemStack shaft = AllBlocks.GANTRY_SHAFT.asStack();
        while (count > 0) {
            int amount = Math.min(count, shaft.getMaxStackSize());
            ItemStack returned = shaft.copyWithCount(amount);
            player.getInventory().add(returned);
            if (!returned.isEmpty()) player.drop(returned, false);
            count -= amount;
        }
    }

    /**
     * Single inventory-source seam: vanilla main inventory and hotbar, plus the
     * offhand. The selected hand is included through {@code items}.
     */
    private static List<ItemStack> inventorySlots(Player player) {
        List<ItemStack> slots = new ArrayList<>(
                player.getInventory().items.size() + player.getInventory().offhand.size());
        slots.addAll(player.getInventory().items);
        slots.addAll(player.getInventory().offhand);
        return slots;
    }
}
