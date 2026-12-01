package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import com.mikoalopex.createpowertrain.CreatePowertrain;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client request to discard a pending re-place source without changing the world. */
public record HoseWrenchRelocationCancelC2SPacket() implements CustomPacketPayload {
    public static final Type<HoseWrenchRelocationCancelC2SPacket> TYPE =
        new Type<>(CreatePowertrain.path("hose_wrench_relocation_cancel"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoseWrenchRelocationCancelC2SPacket> STREAM_CODEC =
        StreamCodec.unit(new HoseWrenchRelocationCancelC2SPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
