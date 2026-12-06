package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public final class ShaftConnectorGeometry {
    private ShaftConnectorGeometry() {}
    public static Vec3 transverse(Vec3 axis, double angle) {
        Vector3d n = new Vector3d(axis.x,axis.y,axis.z);
        Vector3d p = new Vector3d(java.lang.Math.abs(axis.y) < .9 ? 0 : 1, java.lang.Math.abs(axis.y) < .9 ? 1 : 0, 0);
        p.fma(-p.dot(n), n).normalize().rotateAxis(angle, n.x, n.y, n.z);
        return new Vec3(p.x,p.y,p.z);
    }
}
