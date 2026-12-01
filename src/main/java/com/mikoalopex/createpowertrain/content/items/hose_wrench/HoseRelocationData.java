package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mikoalopex.createpowertrain.api.fire_hose.FireHoseConnectionAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * Pure data transfer rules for moving a hose endpoint.
 *
 * <p>Everything the source endpoint persisted is copied to the new block
 * entity. The live native rope object must not be decoded a second time from
 * the saved tag, so only its ownership bookkeeping keys are retained and the
 * serialized {@code Strand} payload is removed before loading. When the source
 * has no live rope, stale attachment keys are removed as well.</p>
 */
public final class HoseRelocationData {
    public static final String TAG_STRAND = "Strand";
    public static final String TAG_OWN_STRAND = "OwnStrand";
    public static final String TAG_HAS_ROPE = "HasRopeAttached";

    /** Source connection values also needed when the partner is rebound to the target. */
    public record Connection(boolean controller, @Nullable ResourceLocation appearance,
            @Nullable UUID endpointId, @Nullable BlockPos partnerPos, @Nullable UUID partnerSubLevel,
            @Nullable UUID partnerEndpointId) {
    }

    private HoseRelocationData() {
    }

    /**
     * Copies the source block entity tag for loading into the target block entity.
     *
     * @param keepNativeAttachment {@code true} when the source owns or references a
     *                             live native rope that will be transferred separately
     */
    public static CompoundTag targetTag(CompoundTag sourceTag, boolean keepNativeAttachment) {
        CompoundTag copy = sourceTag.copy();
        copy.remove(TAG_STRAND);
        if (!keepNativeAttachment) {
            copy.remove(TAG_OWN_STRAND);
            copy.remove(TAG_HAS_ROPE);
        }
        return copy;
    }

    /** Reads the connection fields from the nested connection tag, or the root tag. */
    public static Connection connection(CompoundTag tag) {
        CompoundTag connection = tag.contains(FireHoseConnectionAccess.CONNECTION_TAG, Tag.TAG_COMPOUND)
            ? tag.getCompound(FireHoseConnectionAccess.CONNECTION_TAG)
            : tag;

        ResourceLocation appearance = null;
        if (connection.contains("Appearance", Tag.TAG_STRING)) {
            appearance = ResourceLocation.tryParse(connection.getString("Appearance"));
        }
        BlockPos partnerPos = connection.contains("PartnerPos")
            ? BlockPos.of(connection.getLong("PartnerPos"))
            : null;
        UUID partnerSubLevel = connection.hasUUID("PartnerSubLevel")
            ? connection.getUUID("PartnerSubLevel")
            : null;
        UUID partnerEndpointId = connection.hasUUID("PartnerEndpointId")
            ? connection.getUUID("PartnerEndpointId")
            : null;
        UUID endpointId = connection.hasUUID("EndpointId")
            ? connection.getUUID("EndpointId")
            : null;

        return new Connection(connection.getBoolean("Controller"), appearance, endpointId,
            partnerPos, partnerSubLevel, partnerEndpointId);
    }
}
