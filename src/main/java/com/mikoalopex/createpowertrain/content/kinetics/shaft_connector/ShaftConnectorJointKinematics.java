package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import com.mikoalopex.createpowertrain.content.kinetics.coupling.CouplingJointKinematics;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class ShaftConnectorJointKinematics {
    private static final double MAX_SOLVE_BEND = Math.toRadians(84);

    private ShaftConnectorJointKinematics() {}

    public record Joint(Vector3d middleAxis, Vector3d endpointPin, Vector3d middlePin) {}

    public static Vector3d transport(Vector3dc reference, Vector3dc from, Vector3dc to) {
        return new Quaterniond().rotationTo(from, to).transform(new Vector3d(reference));
    }

    public static double socketInset(Vector3dc offset, Vector3dc inward, Vector3dc axis, Vector3dc pin) {
        Vector3d side = new Vector3d(pin).cross(axis);
        double[] origin = {offset.dot(pin), offset.dot(axis), offset.dot(side)};
        double[] direction = {inward.dot(pin), inward.dot(axis), inward.dot(side)};
        double[] low = {-3.0 / 16, -5.0 / 16, -3.0 / 16};
        double[] high = {3.0 / 16, -2.0 / 16, 3.0 / 16};
        double enter = 0, exit = 3.875 / 16;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(direction[i]) < 1e-10) {
                if (origin[i] < low[i] || origin[i] > high[i]) return 0;
                continue;
            }
            double a = (low[i] - origin[i]) / direction[i];
            double b = (high[i] - origin[i]) / direction[i];
            enter = Math.max(enter, Math.min(a, b));
            exit = Math.min(exit, Math.max(a, b));
        }
        if (exit <= enter) return 0;
        double margin = Math.min(0.125 / 16, (exit - enter) / 2);
        return Math.max(enter + margin, Math.min(1.5 / 16, exit - margin));
    }

    public static Joint solve(Vector3dc endpointAxis, Vector3dc requestedMiddleAxis,
                              Vector3dc reference, double phase) {
        Vector3d axis = new Vector3d(endpointAxis).normalize();
        Vector3d opposed = new Vector3d(axis).negate();
        Vector3d middle = new Vector3d(requestedMiddleAxis).normalize();
        Vector3d renderAxis = new Vector3d(middle);
        double cosine = Math.max(-1, Math.min(1, opposed.dot(middle)));
        if (cosine < Math.cos(MAX_SOLVE_BEND)) {
            Vector3d tangent = new Vector3d(middle).fma(-cosine, opposed);
            if (tangent.lengthSquared() < 1e-10)
                tangent.set(reference).fma(-reference.dot(opposed), opposed);
            middle = opposed.mul(Math.cos(MAX_SOLVE_BEND))
                .fma(Math.sin(MAX_SOLVE_BEND), tangent.normalize());
        }
        var pins = CouplingJointKinematics.solve(axis, middle, reference, phase);
        // Regularize the roll at a folded joint without tilting the rendered fork off its shaft.
        return new Joint(renderAxis, pins.a(), transport(pins.b(), middle, renderAxis));
    }
}
