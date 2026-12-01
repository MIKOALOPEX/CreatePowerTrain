package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.CreatePowertrain;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/**
 * Cross-mod owner marker for the hose-wrench waiting state.
 *
 * <p>The protocol is deliberately stored in the player's persistent data so
 * both mods can read it without a compile-time dependency:
 * string key {@value #OWNER_KEY}, value is the owning mod id. A mod may claim
 * the marker only when it is absent or already owned by that mod, and may clear
 * it only when the value is its own id. The other mod's owner is never
 * overwritten or cleared.</p>
 */
public final class HoseRelocationOwnership {
    public static final String OWNER_KEY = "CreateAddHoseRelocationOwner";

    private HoseRelocationOwnership() {
    }

    @Nullable
    public static String owner(Player player) {
        return owner(player.getPersistentData());
    }

    @Nullable
    static String owner(CompoundTag data) {
        return data.contains(OWNER_KEY, Tag.TAG_STRING) ? data.getString(OWNER_KEY) : null;
    }

    public static boolean isOwnedByOther(Player player) {
        return isOwnedByOther(player.getPersistentData());
    }

    static boolean isOwnedByOther(CompoundTag data) {
        String owner = owner(data);
        return owner != null && !CreatePowertrain.MODID.equals(owner);
    }

    /** Claims the marker only when it is free or already ours. */
    public static boolean claim(Player player) {
        return claim(player.getPersistentData());
    }

    static boolean claim(CompoundTag data) {
        String owner = owner(data);
        if (owner != null && !CreatePowertrain.MODID.equals(owner)) {
            return false;
        }
        data.putString(OWNER_KEY, CreatePowertrain.MODID);
        return true;
    }

    /** Clears the marker only when this mod owns it. */
    public static boolean release(Player player) {
        return release(player.getPersistentData());
    }

    static boolean release(CompoundTag data) {
        if (!CreatePowertrain.MODID.equals(owner(data))) {
            return false;
        }
        data.remove(OWNER_KEY);
        return true;
    }
}
