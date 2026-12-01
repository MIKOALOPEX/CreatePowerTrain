package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.UUID;

import com.mikoalopex.createpowertrain.CreatePowertrain;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-authoritative pending source for the client-side re-place preview. */
public record HoseWrenchRelocationS2CPacket(boolean active, BlockPos source,
        ResourceLocation dimension, String endpointId) implements CustomPacketPayload {
    public static final Type<HoseWrenchRelocationS2CPacket> TYPE =
        new Type<>(CreatePowertrain.path("hose_wrench_relocation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoseWrenchRelocationS2CPacket> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.BOOL, HoseWrenchRelocationS2CPacket::active,
            BlockPos.STREAM_CODEC, HoseWrenchRelocationS2CPacket::source,
            ResourceLocation.STREAM_CODEC, HoseWrenchRelocationS2CPacket::dimension,
            ByteBufCodecs.STRING_UTF8, HoseWrenchRelocationS2CPacket::endpointId,
            HoseWrenchRelocationS2CPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public UUID endpointUuid() {
        try {
            return UUID.fromString(endpointId);
        } catch (IllegalArgumentException error) {
            return new UUID(0L, 0L);
        }
    }
}
