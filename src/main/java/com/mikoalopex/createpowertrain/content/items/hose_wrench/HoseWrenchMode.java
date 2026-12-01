package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import net.minecraft.network.chat.Component;

/**
 * The wrench actions offered by the hose-port toolbar.
 *
 * <p>ROTATE intentionally keeps the vanilla Create wrench flow. The client
 * sends no rotation request; the ordinary wrench use packet reaches
 * {@code WrenchItem#useOn} and finally the port block's
 * {@code onWrenched(BlockState, UseOnContext)}. This preserves Create's
 * copycat removal and avoids executing the rotation twice.</p>
 *
 * <p>RELOCATE records one port and moves it to a second, validated placement
 * target. Its clicks are consumed on both sides so neither the native wrench
 * nor the ordinary block interaction can run while the mode is active.</p>
 */
public enum HoseWrenchMode {
    // Ordinals are shared with Create: Firefighting Additions through NBT.
    // Append new modes; never reorder the existing two.
    ROTATE("createpowertrain.hose_wrench.mode.rotate"),
    SIZE("createpowertrain.hose_wrench.mode.size"),
    RELOCATE("createpowertrain.hose_wrench.mode.relocate");

    private final String translationKey;

    HoseWrenchMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }

    public Component displayName() {
        return Component.translatable(translationKey);
    }

    public HoseWrenchMode next() {
        HoseWrenchMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public HoseWrenchMode previous() {
        HoseWrenchMode[] values = values();
        return values[(ordinal() + values.length - 1) % values.length];
    }

    public static boolean isValid(int id) {
        return id >= 0 && id < values().length;
    }

    public static HoseWrenchMode byId(int id) {
        return isValid(id) ? values()[id] : ROTATE;
    }
}
