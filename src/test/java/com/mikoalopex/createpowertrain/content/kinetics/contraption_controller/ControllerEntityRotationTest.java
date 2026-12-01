package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import com.simibubi.create.foundation.collision.Matrix3d;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import org.joml.Vector3d;
import sun.misc.Unsafe;

/**
 * Exercises the actual entity methods used by Create on a real entity instance:
 * applyRotation, reverseRotation and getRotationState for all six mounting faces.
 * The normal constructor needs a fully loaded level/registry, so the instance is
 * allocated without running it; the tested methods only read the pose fields.
 */
public final class ControllerEntityRotationTest {
	private static final double EPS = 4.0E-4;

	public static void main(String[] args) throws Exception {
		bootstrap();
		ContraptionControllerEntity entity = allocateEntity();
		Vec3 local = new Vec3(0.3, 0.4, -0.2);

		entity.setPose(Direction.UP, 0.0, 0.0);
		runEntityTick(entity);

		// Native order: entity snapshots its pose, then the bearing advances it.
		// Repeated motion exposes a two-tick interpolation lag that a single step misses.
		for (int tick = 1; tick <= 120; tick++) {
			runEntityTick(entity);
			double oldYaw = (tick - 1) * 7.0;
			double oldPitch = (tick - 1) * 3.0;
			entity.setPose(Direction.UP, tick * 7.0, tick * 3.0);
			for (float partial : new float[] {0, 0.25F, 0.5F, 0.75F, 1}) {
				var expected = ControllerOrientation.worldRotation(Direction.UP,
					oldYaw + 7 * partial, oldPitch + 3 * partial)
					.apply(new Vector3d(local.x, local.y, local.z));
				Vec3 actual = entity.applyRotation(local, partial);
				close(actual.distanceTo(new Vec3(expected.x, expected.y, expected.z)), 0,
					"continuous seat/structure rotation at tick " + tick + " partial " + partial);
			}
		}
		runEntityTick(entity);
		close(entity.yawDegrees(0.5F), entity.yawDegrees(), "stationary interpolation settles immediately");

		for (Direction facing : Direction.values()) {
			for (double[] pose : new double[][] {{0, 0}, {31, 0}, {0, 47}, {123, 67}, {-91, -179}}) {
				double yaw = pose[0];
				double pitch = pose[1];
				entity.setPose(facing, yaw, pitch);
				ControllerOrientation.Rotation expectedRotation = ControllerOrientation.worldRotation(facing, yaw, pitch);
				Vector3d expected = expectedRotation.apply(new Vector3d(local.x, local.y, local.z));
				Vec3 actual = entity.applyRotation(local, 1.0F);
				close(actual.distanceTo(new Vec3(expected.x, expected.y, expected.z)), 0.0,
					"entity applyRotation " + facing + " " + yaw + "/" + pitch);
				Vec3 roundTrip = entity.reverseRotation(actual, 1.0F);
				close(roundTrip.distanceTo(local), 0.0, "entity reverseRotation " + facing);

				Matrix3d collision = entity.getRotationState().asMatrix();
				Vec3 collisionPoint = collision.transform(local.x, local.y, local.z);
				close(collisionPoint.distanceTo(new Vec3(expected.x, expected.y, expected.z)), 0.0,
					"entity collision matrix " + facing);

				ControllerOrientation.HeadTransform head = ControllerOrientation.headTransform(
					ControllerOrientation.basis(facing), yaw, pitch);
				Vector3d headForward = head.rotation().apply(new Vector3d(0, 1, 0));
				Vector3d expectedForward = expectedRotation.apply(ControllerOrientation.basis(facing).y());
				close(headForward.distance(expectedForward), 0.0, "head follows entity axis " + facing);
			}
		}
		// Pose-only updates must not invoke setPos, which refreshes client passengers.
		// No level is installed: the native setPos passenger path would fail here.
		var captured = new com.simibubi.create.content.contraptions.bearing.BearingContraption(false, Direction.UP);
		captured.bounds = new net.minecraft.world.phys.AABB(0, 0, 0, 2, 3, 1);
		Field contraptionField = com.simibubi.create.content.contraptions.AbstractContraptionEntity.class
			.getDeclaredField("contraption");
		contraptionField.setAccessible(true);
		contraptionField.set(entity, captured);
		Field positionField = net.minecraft.world.entity.Entity.class.getDeclaredField("position");
		positionField.setAccessible(true);
		Vec3 anchor = new Vec3(10, 20, 30);
		positionField.set(entity, anchor);
		entity.setPose(Direction.UP, 25, 40);
		if (entity.position() != anchor || entity.getBoundingBox() == null)
			throw new AssertionError("Pose refresh must preserve the anchor and update bounds only");
		System.out.println("ControllerEntityRotation: six facings use B*Q*B^-1 for actual entity rotation, reverse and collision");
	}

	private static ContraptionControllerEntity allocateEntity() throws Exception {
		Field field = Unsafe.class.getDeclaredField("theUnsafe");
		field.setAccessible(true);
		Unsafe unsafe = (Unsafe) field.get(null);
		return (ContraptionControllerEntity) unsafe.allocateInstance(ContraptionControllerEntity.class);
	}

	private static void runEntityTick(ContraptionControllerEntity entity) throws Exception {
		java.lang.reflect.Method method = ContraptionControllerEntity.class
			.getDeclaredMethod("tickContraption");
		method.setAccessible(true);
		method.invoke(entity);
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
}
