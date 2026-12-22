package com.mikoalopex.createpowertrain.integration.clevis;

import java.util.UUID;

import com.mikoalopex.sableclevislib.api.Anchor;
import com.mikoalopex.sableclevislib.api.Joints;
import com.verr1.synaxis.foundation.physics.BodyId;
import com.verr1.synaxis.foundation.physics.constraint.ConstraintKey;
import com.verr1.synaxis.foundation.physics.constraint.owner.SystemConstraintOwner;
import com.verr1.synaxis.foundation.physics.constraint.spec.FixedConstraintSpec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class PowertrainJointsTest {
    public static void main(String[] args) {
        var dimension = Level.OVERWORLD;
        var id = UUID.randomUUID();
        var localId = ResourceLocation.parse("createpowertrain:" + id);
        for (String name : new String[] {"ball_coupling", "fluid_coupling", "guideway"}) {
            var feature = ResourceLocation.parse("createpowertrain:" + name);
            var slot = name.equals("guideway") ? ResourceLocation.parse("createpowertrain:linear") : feature;
            var expected = new ConstraintKey(new SystemConstraintOwner(dimension, feature, localId), slot);
            check(expected.equals(PowertrainJoints.legacyKey(dimension, feature, id)), "Legacy slot changed");
            check(!expected.equals(PowertrainJoints.legacyKey(Level.NETHER, feature, id)), "Wrong dimension");
            check(!expected.equals(PowertrainJoints.legacyKey(dimension, feature, UUID.randomUUID())), "Wrong UUID");
        }
        for (String name : new String[] {"synaxis:guideway", "other:ball_coupling", "createpowertrain:linear"}) {
            try {
                PowertrainJoints.legacyKey(dimension, ResourceLocation.parse(name), id);
                throw new AssertionError("Unexpected joint owner " + name);
            } catch (IllegalArgumentException expected) {
                // The owner must match a registered Powertrain component.
            }
        }
        var body = new BodyId(dimension, id);
        var old = new FixedConstraintSpec(BodyId.ground(dimension), body,
            new Vector3d(), new Vector3d(), new Quaterniond());
        var ground = anchor(null);
        var moving = anchor(id);
        check(PowertrainJoints.matches(dimension, old, Joints.fixed(ground, moving)), "Matching bodies");
        check(!PowertrainJoints.matches(dimension, old, Joints.fixed(moving, ground)), "Reversed bodies");
        check(!PowertrainJoints.matches(dimension, old, Joints.fixed(ground, anchor(UUID.randomUUID()))),
            "Unrelated body");
    }

    private static Anchor anchor(UUID body) {
        return new Anchor("minecraft:overworld", body, 0, 0, 0, 0, 0, 0, 1);
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
