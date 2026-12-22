package com.mikoalopex.createpowertrain.integration.clevis;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.sableclevislib.api.Anchor;
import com.mikoalopex.sableclevislib.api.Clevis;
import com.mikoalopex.sableclevislib.api.Joint;
import com.mikoalopex.sableclevislib.api.JointRef;
import com.mikoalopex.sableclevislib.core.ConstraintSet.Phase;
import com.verr1.synaxis.foundation.physics.BodyId;
import com.verr1.synaxis.foundation.physics.SynaxisPhysics;
import com.verr1.synaxis.foundation.physics.constraint.ConstraintKey;
import com.verr1.synaxis.foundation.physics.constraint.ConstraintUpdateResult;
import com.verr1.synaxis.foundation.physics.constraint.graph.ConstraintMirrorSavedData;
import com.verr1.synaxis.foundation.physics.constraint.owner.SystemConstraintOwner;
import com.verr1.synaxis.foundation.physics.constraint.spec.ConstraintSpec;
import com.verr1.synaxis.foundation.physics.sable.SableConstraintAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;

/** Powertrain joint identities are scoped to one level, component type and saved UUID. */
@EventBusSubscriber(modid = CreatePowertrain.MODID)
public final class PowertrainJoints {
    public static final ResourceLocation GUIDE = ResourceLocation.fromNamespaceAndPath(CreatePowertrain.MODID, "guideway");
    private static final ResourceLocation BALL = ResourceLocation.fromNamespaceAndPath(CreatePowertrain.MODID, "ball_coupling");
    private static final ResourceLocation FLUID = ResourceLocation.fromNamespaceAndPath(CreatePowertrain.MODID, "fluid_coupling");
    private static final Map<ResourceLocation, ResourceLocation> SLOTS = Map.of(
        GUIDE, ResourceLocation.fromNamespaceAndPath(CreatePowertrain.MODID, "linear"),
        BALL, BALL, FLUID, FLUID);
    private static final Map<Clevis, Boolean> OPEN = new WeakHashMap<>();

    private PowertrainJoints() {}

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) service(level);
    }

    private static Clevis service(ServerLevel level) {
        Clevis service = Clevis.in(level);
        if (OPEN.containsKey(service)) return service;
        ensureLegacyLoaded(level);
        for (var feature : SLOTS.keySet())
            service.persist(feature, "joints_" + feature.getPath());
        service.listen(change -> {
            if (change.current() == Phase.ACTIVE && SLOTS.containsKey(change.key().owner()))
                finishMigration(level, service, change.key());
        });
        OPEN.put(service, true);
        return service;
    }

    /** Retire the matching legacy joint during activation, before the next physics step. */
    private static void finishMigration(ServerLevel level, Clevis service, Clevis.Key key) {
        var id = key.uuid().orElse(null);
        var ref = service.find(key).orElse(null);
        if (id == null || ref == null || ref.phase() != Phase.ACTIVE) return;
        var legacy = legacyKey(level.dimension(), key.owner(), id);
        var old = SynaxisPhysics.constraints().spec(legacy).orElse(null);
        if (old == null || !matches(level.dimension(), old, ref.request())) return;
        if (!removeLegacy(legacy)) {
            ref.remove();
            CreatePowertrain.LOGGER.warn("Could not migrate {}. The original joint was retained.", key);
        }
    }

    public static Anchor anchor(ServerLevel level, BodyId body, Vector3dc point, Quaterniondc frame) {
        return body.isGround() ? Anchor.ground(level, point, frame) : Anchor.local(level, body.id(), point, frame);
    }

    public static JointRef bind(ServerLevel level, ResourceLocation feature, UUID id, Joint joint) {
        var legacy = legacyKey(level.dimension(), feature, id);
        if (!ensureLegacyLoaded(level)) return null;
        var old = SynaxisPhysics.constraints().spec(legacy).orElse(null);
        if (old != null && !matches(level.dimension(), old, joint)) return null;
        var service = service(level);
        var key = Clevis.Key.of(feature, id);
        return service.declare(key, joint).retryOnFailure(3, 20);
    }

    static boolean matches(ResourceKey<Level> dimension, ConstraintSpec old, Joint joint) {
        return old.bodyA().equals(body(dimension, joint.a())) && old.bodyB().equals(body(dimension, joint.b()));
    }

    private static BodyId body(ResourceKey<Level> dimension, Anchor anchor) {
        return anchor.isGround() ? BodyId.ground(dimension) : new BodyId(dimension, anchor.body());
    }

    private static boolean ensureLegacyLoaded(ServerLevel level) {
        if (!(SynaxisPhysics.constraints() instanceof SableConstraintAccess access)
                || ConstraintMirrorSavedData.getIfReady(level).isEmpty()) return false;
        access.ensureHydrated(level);
        return true;
    }

    static ConstraintKey legacyKey(ResourceKey<Level> dimension, ResourceLocation feature, UUID id) {
        var slot = SLOTS.get(feature);
        if (slot == null) throw new IllegalArgumentException("Unknown Powertrain joint type " + feature);
        return new ConstraintKey(new SystemConstraintOwner(dimension, feature,
            ResourceLocation.fromNamespaceAndPath(CreatePowertrain.MODID, id.toString())), slot);
    }

    private static boolean removeLegacy(ConstraintKey key) {
        var result = SynaxisPhysics.constraints().remove(key);
        return result == ConstraintUpdateResult.APPLIED || result == ConstraintUpdateResult.NOT_FOUND;
    }

    public static boolean remove(ServerLevel level, ResourceLocation feature, UUID id) {
        var legacy = legacyKey(level.dimension(), feature, id);
        service(level).find(feature, id).ifPresent(JointRef::remove);
        return ensureLegacyLoaded(level) && (SynaxisPhysics.constraints().spec(legacy).isEmpty() || removeLegacy(legacy));
    }
}
