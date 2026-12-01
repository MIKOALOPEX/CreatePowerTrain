package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.List;
import java.util.Map;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity.ContraptionRotationState;
import com.simibubi.create.foundation.collision.Matrix3d;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import org.joml.Vector3d;

/** Pose math checks shared by rendering, actor motion and the collision matrix. */
public final class ControllerOrientationTest {
	private static final double EPS = 3.0E-4;

	public static void main(String[] args) {
		bootstrap();
		for (Direction facing : Direction.values()) {
			ControllerOrientation.Basis basis = ControllerOrientation.basis(facing);
			close(basis.x().dot(basis.y()), 0.0, "basis x/y");
			close(basis.y().dot(basis.z()), 0.0, "basis y/z");
			close(basis.x().dot(basis.z()), 0.0, "basis x/z");
			Vector3d cross = new Vector3d(basis.x()).cross(basis.y());
			close(cross.distance(basis.z()), 0.0, "right-handed basis");
			Vector3d forward = ControllerOrientation.rotation(basis, 0.0, 0.0).apply(new Vector3d(0, 1, 0));
			close(forward.distance(basis.y()), 0.0, "zero pose follows facing");
			ControllerOrientation.HeadTransform transform = ControllerOrientation.headTransform(basis, 0.0, 0.0);
			Vector3d pivot = transform.apply(new Vector3d(ControllerOrientation.PIVOT_X,
				ControllerOrientation.PIVOT_Y, ControllerOrientation.PIVOT_Z));
			close(pivot.distance(new Vector3d(0.5, 0.5, 0.5).add(basis.y())), 0.0, "head pivot");
		}

		close(ControllerOrientation.localRotation(0.0, 0.0).apply(new Vector3d(0, 1, 0))
			.distance(new Vector3d(0, 1, 0)), 0.0, "zero local rotation");
		Vector3d back = ControllerOrientation.localRotation(0.0, 180.0).apply(new Vector3d(0, 1, 0));
		close(back.distance(new Vector3d(0, -1, 0)), 0.0, "full pitch reaches opposite direction");

		for (double yaw : new double[] {0, 30, 90, 180, -90, 179}) {
			for (double pitch : new double[] {0, 30, 90, 180, -90, -179}) {
				ControllerOrientation.Rotation rotation = ControllerOrientation.localRotation(yaw, pitch);
				Vector3d euler = rotation.eulerZYX();
				ContraptionRotationState state = new ContraptionRotationState() {
				};
				state.xRotation = (float) euler.x;
				state.yRotation = (float) euler.y;
				state.zRotation = (float) euler.z;
				Matrix3d matrix = state.asMatrix();
				for (double[] sample : new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {0.3, -0.7, 0.5}}) {
					Vector3d expected = rotation.apply(new Vector3d(sample[0], sample[1], sample[2]));
					Vec3 actual = matrix.transform(sample[0], sample[1], sample[2]);
					close(actual.distanceTo(new Vec3(expected.x, expected.y, expected.z)), 0.0,
						"Euler collision matrix at " + yaw + "/" + pitch);
					Vector3d quaternion = new Vector3d();
					rotation.quaternion().transform(new Vector3d(sample[0], sample[1], sample[2]), quaternion);
					close(quaternion.distance(expected), 0.0, "Quaternion render pose at " + yaw + "/" + pitch);
				}
			}
		}

		ControllerOrientation.HeadTransform north = ControllerOrientation.headTransform(
			ControllerOrientation.basis(Direction.NORTH), 0.0, 0.0);
		Vector3d headBottom = north.apply(ControllerOrientation.headBottomSource());
		check(headBottom.y < 0.7 && headBottom.z < 0.5, "North head bottom moves in front of base");
		ControllerOrientation.Bounds bounds = ControllerOrientation.localRotation(45.0, 45.0)
			.bounds(new Vector3d(-1, -1, -1), new Vector3d(1, 1, 1));
		check(bounds.max().x > 1.0 && bounds.min().x < -1.0, "Rotated bounds expand");
		System.out.println("ControllerOrientation: facets, full pitch, Euler collision matrix and rotated bounds passed");
	}

	private static void bootstrap() {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static void close(double actual, double expected, String message) {
		if (Math.abs(actual - expected) > EPS)
			throw new AssertionError(message + ": " + actual + " != " + expected);
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}
}
