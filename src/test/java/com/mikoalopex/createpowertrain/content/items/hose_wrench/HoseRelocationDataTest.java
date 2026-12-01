package com.mikoalopex.createpowertrain.content.items.hose_wrench;

import java.util.UUID;

import com.mikoalopex.createpowertrain.content.blocks.physical_hose.HoseMaterial;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Data-only regression checks for re-place endpoint preservation.
 *
 * <p>The test feeds the same saved shape a physical hose writes: connection,
 * endpoint identity, copycat body/port material and payment, tank data, anchor
 * bindings and live rope bookkeeping. Relocation must retain all of it while
 * removing only the serialized native rope payload.</p>
 */
public final class HoseRelocationDataTest {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(),
            java.util.List.of(), java.util.List.of(), java.util.Map.of());
        Bootstrap.bootStrap();
        RegistryAccess registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

        UUID endpoint = UUID.randomUUID();
        UUID partnerEndpoint = UUID.randomUUID();
        UUID partnerSubLevel = UUID.randomUUID();
        UUID rope = UUID.randomUUID();
        UUID bracketNode = UUID.randomUUID();
        BlockPos partnerPos = new BlockPos(12, 4, -3);
        ResourceLocation appearance = ResourceLocation.fromNamespaceAndPath("createpowertrain", "black");

        CompoundTag source = new CompoundTag();
        source.putBoolean("Controller", true);
        source.putString("Appearance", appearance.toString());
        source.putUUID("EndpointId", endpoint);
        source.putLong("PartnerPos", partnerPos.asLong());
        source.putUUID("PartnerSubLevel", partnerSubLevel);
        source.putUUID("PartnerEndpointId", partnerEndpoint);
        source.putBoolean("PartnerMoving", false);
        source.putBoolean("OwnStrand", true);
        source.putUUID("HasRopeAttached", rope);

        CompoundTag strand = new CompoundTag();
        strand.putUUID("UUID", rope);
        source.put("Strand", strand);

        CompoundTag nested = source.copy();
        source.put("FireHoseConnection", nested);

        HoseMaterial body = new HoseMaterial();
        body.fill(Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z),
            new ItemStack(Items.OAK_LOG, 9));
        source.put("CopycatBody", body.write(registries));

        HoseMaterial port = new HoseMaterial();
        port.fill(Blocks.STONE.defaultBlockState(), new ItemStack(Items.STONE, 9));
        source.put("CopycatPort", port.write(registries));

        CompoundTag tank = new CompoundTag();
        tank.putInt("Amount", 640);
        tank.putString("Fluid", "minecraft:water");
        source.put("Tank", tank);

        ListTag anchors = new ListTag();
        CompoundTag anchor = new CompoundTag();
        anchor.putInt("Segment", 3);
        anchor.putLong("Pos", new BlockPos(5, 6, 7).asLong());
        anchor.putUUID("Node", bracketNode);
        anchors.add(anchor);
        source.put("PhysicalAnchors", anchors);
        source.putDouble("BracketFirstLength", 2.25);
        source.putDouble("RenderLength", 3.5);

        CompoundTag original = source.copy();
        CompoundTag target = HoseRelocationData.targetTag(source, true);

        CompoundTag expected = source.copy();
        expected.remove("Strand");
        check(expected.equals(target), "Relocation must retain every non-rope field");
        check(source.contains("Strand"), "Building the target tag must not mutate the source tag");
        check(!target.contains("Strand"), "The live rope payload must not be decoded a second time");
        check(target.contains("OwnStrand") && target.contains("HasRopeAttached"),
            "Live rope ownership bookkeeping must survive for the native transfer");

        HoseMaterial restoredBody = new HoseMaterial();
        restoredBody.read(target.getCompound("CopycatBody"), registries);
        check(restoredBody.state().is(Blocks.OAK_LOG)
            && restoredBody.state().getValue(BlockStateProperties.AXIS) == Direction.Axis.Z,
            "Copycat tube orientation must survive relocation");
        ItemStack bodyPayment = restoredBody.clear();
        check(bodyPayment.is(Items.OAK_LOG) && bodyPayment.getCount() == 1,
            "Copycat tube payment must survive exactly once");

        HoseMaterial restoredPort = new HoseMaterial();
        restoredPort.read(target.getCompound("CopycatPort"), registries);
        check(restoredPort.state().is(Blocks.STONE), "Copycat port material must survive relocation");
        ItemStack portPayment = restoredPort.clear();
        check(portPayment.is(Items.STONE) && portPayment.getCount() == 1,
            "Copycat port payment must survive exactly once");

        HoseRelocationData.Connection connection = HoseRelocationData.connection(target);
        check(connection.controller(), "Controller role must survive relocation");
        check(appearance.equals(connection.appearance()), "Hose colour appearance must survive relocation");
        check(endpoint.equals(connection.endpointId()), "Endpoint identity must survive relocation");
        check(partnerPos.equals(connection.partnerPos()),
            "Connection partner position must survive relocation");
        check(partnerSubLevel.equals(connection.partnerSubLevel()),
            "Connection partner sub-level must survive relocation");
        check(partnerEndpoint.equals(connection.partnerEndpointId()),
            "Connection partner endpoint id must survive relocation");

        CompoundTag withoutNested = target.copy();
        withoutNested.remove("FireHoseConnection");
        check(HoseRelocationData.connection(withoutNested).endpointId().equals(endpoint),
            "Connection fields must also read from the root tag");

        CompoundTag dead = HoseRelocationData.targetTag(source, false);
        check(!dead.contains("Strand") && !dead.contains("OwnStrand") && !dead.contains("HasRopeAttached"),
            "An endpoint without a live rope must not resurrect stale attachment keys");
        CompoundTag deadExpected = source.copy();
        deadExpected.remove("Strand");
        deadExpected.remove("OwnStrand");
        deadExpected.remove("HasRopeAttached");
        check(deadExpected.equals(dead), "Removing stale attachment keys must not disturb other data");

        check(original.equals(source), "Relocation helpers must never mutate the saved source tag");
        System.out.println("Hose wrench re-place data preservation passed");
    }

    private static void check(boolean result, String message) {
        if (!result) {
            throw new AssertionError(message);
        }
    }
}
