package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import com.mikoalopex.createpowertrain.CreatePowertrain;

import net.minecraft.nbt.CompoundTag;

/**
 * Protocol checks for the shared hose-relocation owner marker.
 *
 * <p>Both mods use the same player-persistent key. A foreign owner must never
 * be overwritten by a claim and must never be removed by a release. No player
 * or level is opened.</p>
 */
public final class HoseRelocationOwnershipTest {
    private static final String OTHER_MOD = "createfirefightingadd";

    public static void main(String[] args) {
        CompoundTag data = new CompoundTag();
        check(HoseRelocationOwnership.owner(data) == null, "Missing marker must read as free");
        check(!HoseRelocationOwnership.isOwnedByOther(data), "Missing marker is not foreign");
        check(HoseRelocationOwnership.claim(data), "A free marker can be claimed");
        check(CreatePowertrain.MODID.equals(HoseRelocationOwnership.owner(data)),
            "Claim writes this mod id");
        check(HoseRelocationOwnership.claim(data), "Re-claiming an owned marker succeeds");
        check(!HoseRelocationOwnership.isOwnedByOther(data), "Our marker is not foreign");
        check(HoseRelocationOwnership.release(data), "Our marker can be released");
        check(HoseRelocationOwnership.owner(data) == null, "Release removes our key");
        check(!HoseRelocationOwnership.release(data), "Releasing a free marker is a no-op");

        data.putString(HoseRelocationOwnership.OWNER_KEY, OTHER_MOD);
        check(HoseRelocationOwnership.isOwnedByOther(data), "Foreign owner is recognized");
        check(!HoseRelocationOwnership.claim(data), "Foreign owner cannot be claimed");
        check(OTHER_MOD.equals(HoseRelocationOwnership.owner(data)),
            "Failed claim leaves the foreign owner untouched");
        check(!HoseRelocationOwnership.release(data), "Foreign owner cannot be released");
        check(OTHER_MOD.equals(HoseRelocationOwnership.owner(data)),
            "Failed release leaves the foreign owner untouched");

        data.putString(HoseRelocationOwnership.OWNER_KEY, "");
        check(HoseRelocationOwnership.isOwnedByOther(data), "Empty owner is foreign");
        check(!HoseRelocationOwnership.claim(data), "Empty owner cannot be claimed");

        data.remove(HoseRelocationOwnership.OWNER_KEY);
        data.putString(HoseRelocationOwnership.OWNER_KEY, CreatePowertrain.MODID);
        check(HoseRelocationOwnership.release(data), "Our marker is released after reinsertion");
        check(HoseRelocationOwnership.owner(data) == null, "Released marker stays absent");

        System.out.println("Hose wrench relocation owner protocol passed");
    }

    private static void check(boolean result, String message) {
        if (!result) {
            throw new AssertionError(message);
        }
    }
}
