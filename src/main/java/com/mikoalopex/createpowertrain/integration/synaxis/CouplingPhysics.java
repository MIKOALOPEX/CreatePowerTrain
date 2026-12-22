package com.mikoalopex.createpowertrain.integration.synaxis;

import static com.mikoalopex.sableclevislib.api.Joint.Axis.RX;
import static com.mikoalopex.sableclevislib.api.Joint.Axis.RY;
import static com.mikoalopex.sableclevislib.api.Joint.Axis.RZ;

import java.util.UUID;

import com.mikoalopex.createpowertrain.content.kinetics.coupling.StressCouplingCompatibility;
import com.mikoalopex.createpowertrain.integration.clevis.PowertrainJoints;
import com.mikoalopex.sableclevislib.api.Joint;
import com.mikoalopex.sableclevislib.api.JointRef;
import com.mikoalopex.sableclevislib.api.Joints;
import com.mikoalopex.sableclevislib.api.motion.AxisFrame;
import com.mikoalopex.sableclevislib.core.ConstraintSet.Phase;
import com.mojang.logging.LogUtils;
import com.verr1.synaxis.compat.sableblueprint.weld.WeldAngularLimit;
import com.verr1.synaxis.foundation.physics.BodyId;
import com.verr1.synaxis.foundation.physics.SynaxisPhysics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Builds Clevis joints in the saved coupling reference frame. */
public final class CouplingPhysics {
    public static final int FREE_YAW_LIMITED_PITCH = 3;
    /** Anchors use body model coordinates; normals and tangents use world coordinates. */
    public record Endpoint(ResourceKey<net.minecraft.world.level.Level> dimension, UUID body,
            Vector3dc anchor, Vector3dc normal, Vector3dc tangent) {}
    public record Request(ResourceLocation feature, UUID id, Endpoint a, Endpoint b,
            int mode, double lowerDegrees, double upperDegrees, boolean flipRange, boolean alignHingeTangents) {
        public Request(ResourceLocation feature, UUID id, Endpoint a, Endpoint b,
                int mode, double lowerDegrees, double upperDegrees, boolean flipRange) {
            this(feature, id, a, b, mode, lowerDegrees, upperDegrees, flipRange, false);
        }
    }
    private record Connection(JointRef binding, Quaterniond orientationA, Quaterniond orientationB,
            Vector3d normalA, Vector3d normalB, Quaterniond hingeTarget) {}
    private static boolean reported;
    private CouplingPhysics() {}

    public static void validateApi() {
        try {
            JointRef.class.getMethod("runtimeMotor", Joint.Axis.class, Joint.Drive.class);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Sable Clevis Lib with runtime motor support is required", e);
        }
    }

    private static void report(Throwable error) {
        if (!reported) {
            reported = true;
            LogUtils.getLogger().warn("Coupling physics unavailable. Check Sable and SableClevisLib versions. {}", error.toString());
            LogUtils.getLogger().debug("Coupling physics failure", error);
        }
    }

    public static Object connect(Request request) {
        return update(null, request);
    }

    /** Rebuilds the limit frames against the original connection pose, not the current angle. */
    public static Object update(Object connection, Request request) {
        if (!StressCouplingCompatibility.enabled()) return null;
        try { return bind(request, connection instanceof Connection c ? c : null); }
        catch (RuntimeException e) { report(e); return null; }
    }

    public static CompoundTag saveReference(Object connection) {
        CompoundTag tag = new CompoundTag();
        if (!(connection instanceof Connection c)) return tag;
        double[] values = {c.orientationA.x, c.orientationA.y, c.orientationA.z, c.orientationA.w,
            c.orientationB.x, c.orientationB.y, c.orientationB.z, c.orientationB.w,
            c.normalA.x, c.normalA.y, c.normalA.z, c.normalB.x, c.normalB.y, c.normalB.z};
        for (int i = 0; i < values.length; i++) tag.putDouble("V" + i, values[i]);
        if (c.hingeTarget != null) {
            tag.putDouble("HingeX", c.hingeTarget.x);
            tag.putDouble("HingeY", c.hingeTarget.y);
            tag.putDouble("HingeZ", c.hingeTarget.z);
            tag.putDouble("HingeW", c.hingeTarget.w);
        }
        return tag;
    }

    public static Object restoreReference(CompoundTag tag) {
        double[] v = new double[14];
        for (int i = 0; i < v.length; i++) {
            if (!tag.contains("V" + i, net.minecraft.nbt.Tag.TAG_DOUBLE)) return null;
            v[i] = tag.getDouble("V" + i);
            if (!Double.isFinite(v[i])) return null;
        }
        Quaterniond a = new Quaterniond(v[0], v[1], v[2], v[3]), b = new Quaterniond(v[4], v[5], v[6], v[7]);
        Vector3d na = new Vector3d(v[8], v[9], v[10]), nb = new Vector3d(v[11], v[12], v[13]);
        if (a.lengthSquared() < 1e-10 || b.lengthSquared() < 1e-10
                || na.lengthSquared() < 1e-10 || nb.lengthSquared() < 1e-10) return null;
        Quaterniond target = null;
        if (tag.contains("HingeX")) {
            for (String key : new String[] {"HingeX", "HingeY", "HingeZ", "HingeW"})
                if (!tag.contains(key, net.minecraft.nbt.Tag.TAG_DOUBLE) || !Double.isFinite(tag.getDouble(key))) return null;
            target = new Quaterniond(tag.getDouble("HingeX"), tag.getDouble("HingeY"),
                tag.getDouble("HingeZ"), tag.getDouble("HingeW"));
            if (!Double.isFinite(target.lengthSquared()) || target.lengthSquared() < 1e-10) return null;
            target.normalize();
        }
        return new Connection(null, a.normalize(), b.normalize(), na.normalize(), nb.normalize(), target);
    }

    public static boolean active(Object connection) {
        return connection instanceof Connection c && c.binding() != null && c.binding().phase() == Phase.ACTIVE;
    }

    public static void remove(Object connection) {
        if (connection instanceof Connection c && c.binding() != null) c.binding().remove();
    }

    public static boolean remove(ServerLevel level, ResourceLocation feature, UUID id) {
        return id != null && PowertrainJoints.remove(level, feature, id);
    }

    private static BodyId bodyId(Endpoint endpoint) {
        return new BodyId(endpoint.dimension(), endpoint.body() == null ? BodyId.GROUND_UUID : endpoint.body());
    }

    private static Connection bind(Request request, Connection previous) {
        Endpoint a = request.a(), b = request.b();
        int mode = request.mode();
        if (mode < 0 || mode > FREE_YAW_LIMITED_PITCH || !Double.isFinite(request.lowerDegrees())
                || !Double.isFinite(request.upperDegrees()) || request.lowerDegrees() < -180
                || request.upperDegrees() > 180 || request.lowerDegrees() > request.upperDegrees()) return null;
        UUID id = request.id();
        if (!a.dimension().equals(b.dimension())) return null;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        ServerLevel level = server.getLevel(a.dimension());
        if (level == null) return null;
        BodyId bodyA = bodyId(a), bodyB = bodyId(b);
        if (bodyA.equals(bodyB)) return null;
        var viewA = SynaxisPhysics.body(bodyA).orElse(null);
        var viewB = SynaxisPhysics.body(bodyB).orElse(null);
        if (viewA == null && !bodyA.isGround() || viewB == null && !bodyB.isGround()) return null;
        Quaterniond qa = viewA == null ? new Quaterniond() : new Quaterniond(viewA.orientation());
        Quaterniond qb = viewB == null ? new Quaterniond() : new Quaterniond(viewB.orientation());
        Vector3d localTangent = new Quaterniond(qa).conjugate().transform(new Vector3d(a.tangent()));
        if (previous != null) {
            qa.set(previous.orientationA());
            qb.set(previous.orientationB());
        }
        Vector3d axis = new Vector3d(previous == null ? a.normal() : previous.normalA()).normalize();
        Vector3d otherAxis = new Vector3d(previous == null ? b.normal() : previous.normalB()).normalize();
        // A fixed joint also snaps the face roll to the nearest quarter turn.
        Quaterniond targetB = mode == 0 ? new Quaterniond(qb)
            : mode == 2 ? snappedFixedTarget(qb, otherAxis, axis, b.tangent(), a.tangent())
            : new Quaterniond().rotationTo(otherAxis, new Vector3d(axis).negate()).mul(qb).normalize();
        Quaterniond hingeTarget = null;
        if ((mode == 1 || mode == FREE_YAW_LIMITED_PITCH) && request.alignHingeTangents()) {
            // Docking hinges use the model's neutral pose, not the angle at first contact.
            hingeTarget = previous != null && previous.hingeTarget() != null
                ? new Quaterniond(previous.hingeTarget())
                : alignedHingeTarget(qb, otherAxis, axis, b.tangent(), a.tangent());
            targetB.set(hingeTarget);
        }
        WeldAngularLimit limit = null;
        if (mode == 1 || mode == FREE_YAW_LIMITED_PITCH) {
            double lower = Math.toRadians(request.lowerDegrees()), upper = Math.toRadians(request.upperDegrees());
            double offset = (lower + upper) / 2;
            // Keep the original signed endpoints and wrap convention of saved hinges.
            limit = request.flipRange()
                ? new WeldAngularLimit(lower, upper, WeldAngularLimit.ArcSelection.ACROSS_WRAP)
                : new WeldAngularLimit(lower, upper, WeldAngularLimit.ArcSelection.BETWEEN_ENDPOINTS,
                    offset, lower - offset, upper - offset);
            targetB = new Quaterniond().rotationAxis(limit.angleOffset(), axis.x, axis.y, axis.z).mul(targetB).normalize();
        }
        Quaterniond worldFrame = mode == FREE_YAW_LIMITED_PITCH
            ? yawPitchFrame(axis, new Quaterniond(qa).transform(localTangent))
            : new Quaterniond().rotationTo(new Vector3d(1,0,0), axis);
        Quaterniond frameA = new Quaterniond(qa).conjugate().mul(worldFrame);
        Quaterniond frameB = new Quaterniond(targetB).conjugate().mul(worldFrame);
        var first = PowertrainJoints.anchor(level, bodyA, a.anchor(), frameA);
        var second = PowertrainJoints.anchor(level, bodyB, b.anchor(), frameB);
        Joint joint = switch (mode) {
            case 0 -> Joints.open(first, second, RX, RY, RZ);
            case 1 -> Joints.rotary(first, second);
            case 2 -> Joints.fixed(first, second);
            default -> Joints.open(first, second, RX, RY);
        };
        if (mode != 2) joint = joint.withRotationFrame(AxisFrame.ANCHOR);
        if (limit != null) joint = joint.limit(RX, limit.nativeMin(), limit.nativeMax());
        joint = joint.contacts(bodyA.isGround() || bodyB.isGround());
        JointRef ref = PowertrainJoints.bind(level, request.feature(), id, joint);
        return ref == null ? null : new Connection(ref, qa, qb, axis, otherAxis, hingeTarget);
    }

    /** X is the pitch axis; Y follows the receptacle mounting normal. */
    static Quaterniond yawPitchFrame(Vector3dc pitchAxis, Vector3dc mountNormal) {
        Vector3d x = new Vector3d(pitchAxis).normalize();
        Vector3d y = new Vector3d(mountNormal);
        projectOntoPlane(y, x);
        Vector3d z = new Vector3d(x).cross(y).normalize();
        return new Quaterniond().setFromNormalized(new org.joml.Matrix3d(x, y, z));
    }

    static Quaterniond alignedHingeTarget(Quaterniondc movingOrientation, Vector3dc movingNormal,
            Vector3dc fixedNormal, Vector3dc movingTangent, Vector3dc fixedTangent) {
        Vector3d axis = new Vector3d(fixedNormal).negate().normalize();
        Quaterniond correction = new Quaterniond().rotationTo(movingNormal, axis);
        Vector3d current = correction.transform(new Vector3d(movingTangent));
        Vector3d reference = new Vector3d(fixedTangent);
        projectOntoPlane(current, axis);
        projectOntoPlane(reference, axis);
        double angle = signedAngle(current, reference, axis);
        return new Quaterniond().rotationAxis(angle, axis.x, axis.y, axis.z)
            .mul(correction).mul(movingOrientation).normalize();
    }

    static Quaterniond snappedFixedTarget(Quaterniondc movingOrientation, Vector3dc movingNormal,
            Vector3dc fixedNormal, Vector3dc movingTangent, Vector3dc fixedTangent) {
        Vector3d axis = new Vector3d(fixedNormal).negate().normalize();
        Quaterniond normalCorrection = new Quaterniond().rotationTo(movingNormal, axis);
        Quaterniond aligned = new Quaterniond(normalCorrection).mul(movingOrientation).normalize();
        Vector3d current = normalCorrection.transform(new Vector3d(movingTangent));
        Vector3d reference = new Vector3d(fixedTangent);
        projectOntoPlane(current, axis);
        projectOntoPlane(reference, axis);
        double angle = signedAngle(reference, current, axis);
        double snapped = Math.rint(angle / (Math.PI / 2)) * (Math.PI / 2);
        Vector3d desired = new Quaterniond().rotationAxis(snapped, axis.x, axis.y, axis.z)
            .transform(reference);
        double correction = signedAngle(current, desired, axis);
        return new Quaterniond().rotationAxis(correction, axis.x, axis.y, axis.z).mul(aligned).normalize();
    }

    private static void projectOntoPlane(Vector3d vector, Vector3dc normal) {
        vector.fma(-vector.dot(normal), normal);
        if (vector.lengthSquared() < 1e-10)
            vector.set(Math.abs(normal.y()) < 0.9 ? 0 : 1, Math.abs(normal.y()) < 0.9 ? 1 : 0, 0)
                .cross(normal);
        vector.normalize();
    }

    private static double signedAngle(Vector3dc from, Vector3dc to, Vector3dc axis) {
        return Math.atan2(new Vector3d(from).cross(to).dot(axis), from.dot(to));
    }
}
