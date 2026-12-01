package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import net.minecraft.core.Direction;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Controller frame math. Yaw rotates around the mounting normal, then pitch
 * rotates around the yawed local X axis. The pair covers every direction; no
 * pitch hemisphere clamp and no independent third roll axis are applied.
 */
public final class ControllerOrientation {
	public static final double PIVOT_X = 0.5;
	public static final double PIVOT_Y = 1.5;
	public static final double PIVOT_Z = 0.5;
	public static final double HEAD_BOTTOM_Y = 10.0 / 16.0;

	private static final Vector3d CENTER = new Vector3d(0.5, 0.5, 0.5);
	private static final Vector3d EAST = new Vector3d(1, 0, 0);
	private static final Vector3d WEST = new Vector3d(-1, 0, 0);
	private static final Vector3d UP = new Vector3d(0, 1, 0);
	private static final Vector3d DOWN = new Vector3d(0, -1, 0);
	private static final Vector3d NORTH = new Vector3d(0, 0, -1);
	private static final Vector3d SOUTH = new Vector3d(0, 0, 1);

	private ControllerOrientation() {
	}

	public record Basis(Vector3d x, Vector3d y, Vector3d z) {
		public Basis {
			x = new Vector3d(x).normalize();
			y = new Vector3d(y).normalize();
			z = new Vector3d(z).normalize();
		}

		public Vector3d localToWorld(Vector3dc local) {
			return new Vector3d(x).mul(local.x()).add(new Vector3d(y).mul(local.y())).add(new Vector3d(z).mul(local.z()));
		}

		public Vector3d worldToLocal(Vector3dc world) {
			return new Vector3d(world.dot(x), world.dot(y), world.dot(z));
		}

		public Rotation rotation() {
			return new Rotation(x.x, y.x, z.x, x.y, y.y, z.y, x.z, y.z, z.z);
		}
	}

	public record Rotation(double xx, double xy, double xz, double yx, double yy, double yz,
			double zx, double zy, double zz) {
		public Vector3d apply(Vector3dc point) {
			return new Vector3d(
				xx * point.x() + xy * point.y() + xz * point.z(),
				yx * point.x() + yy * point.y() + yz * point.z(),
				zx * point.x() + zy * point.y() + zz * point.z());
		}

		public Vector3d reverse(Vector3dc point) {
			return new Vector3d(
				xx * point.x() + yx * point.y() + zx * point.z(),
				xy * point.x() + yy * point.y() + zy * point.z(),
				xz * point.x() + yz * point.y() + zz * point.z());
		}

		public Rotation transpose() {
			return new Rotation(xx, yx, zx, xy, yy, zy, xz, yz, zz);
		}

		public Rotation multiply(Rotation other) {
			return new Rotation(
				xx * other.xx + xy * other.yx + xz * other.zx,
				xx * other.xy + xy * other.yy + xz * other.zy,
				xx * other.xz + xy * other.yz + xz * other.zz,
				yx * other.xx + yy * other.yx + yz * other.zx,
				yx * other.xy + yy * other.yy + yz * other.zy,
				yx * other.xz + yy * other.yz + yz * other.zz,
				zx * other.xx + zy * other.yx + zz * other.zx,
				zx * other.xy + zy * other.yy + zz * other.zy,
				zx * other.xz + zy * other.yz + zz * other.zz);
		}

		public Bounds bounds(Vector3dc min, Vector3dc max) {
			Vector3d center = apply(new Vector3d(min).add(max).mul(0.5));
			Vector3d half = new Vector3d(max).sub(min).mul(0.5);
			Vector3d extent = new Vector3d(
				Math.abs(xx) * half.x + Math.abs(xy) * half.y + Math.abs(xz) * half.z,
				Math.abs(yx) * half.x + Math.abs(yy) * half.y + Math.abs(yz) * half.z,
				Math.abs(zx) * half.x + Math.abs(zy) * half.y + Math.abs(zz) * half.z);
			return new Bounds(center.sub(extent, new Vector3d()), center.add(extent, new Vector3d()));
		}

		/**
		 * Returns the x/y/z values expected by Create's ContraptionRotationState.
		 * Create builds Rx(-x) * Ry(-y) * Rz(-z); the returned signs compensate for
		 * that convention, including a stable choice at the gimbal poles.
		 */
		public Vector3d eulerZYX() {
			double b = Math.asin(Math.clamp(xz, -1.0, 1.0));
			double a;
			double c;
			if (Math.abs(xz) > 1.0 - 1.0E-10) {
				a = 0.0;
				c = Math.atan2(yx, yy);
			} else {
				a = Math.atan2(-yz, zz);
				c = Math.atan2(-xy, xx);
			}
			return new Vector3d(Math.toDegrees(-a), Math.toDegrees(-b), Math.toDegrees(-c));
		}

		public Quaterniond quaternion() {
			Matrix3d matrix = new Matrix3d();
			// JOML stores matrices column-major: m<column><row>.
			matrix.m00 = xx;
			matrix.m10 = xy;
			matrix.m20 = xz;
			matrix.m01 = yx;
			matrix.m11 = yy;
			matrix.m21 = yz;
			matrix.m02 = zx;
			matrix.m12 = zy;
			matrix.m22 = zz;
			return new Quaterniond().setFromNormalized(matrix).normalize();
		}
	}

	public record Bounds(Vector3d min, Vector3d max) {
	}

	public record HeadTransform(Vector3d translation, Rotation rotation) {
		public Vector3d apply(Vector3dc sourcePoint) {
			return translation.add(rotation.apply(sourcePoint), new Vector3d());
		}
	}

	public static Basis basis(Direction facing) {
		return switch (facing) {
			case UP -> new Basis(EAST, UP, SOUTH);
			case DOWN -> new Basis(EAST, DOWN, NORTH);
			case NORTH -> new Basis(EAST, NORTH, UP);
			case SOUTH -> new Basis(EAST, SOUTH, DOWN);
			case EAST -> new Basis(NORTH, EAST, DOWN);
			case WEST -> new Basis(SOUTH, WEST, DOWN);
		};
	}

	/** Rotation in the controller's own block frame; this is what the contraption entity uses. */
	public static Rotation localRotation(double yawDegrees, double pitchDegrees) {
		Quaterniond yaw = new Quaterniond().rotationAxis(Math.toRadians(ControllerMotion.wrapDegrees(yawDegrees)),
			0.0, 1.0, 0.0);
		Quaterniond pitch = new Quaterniond().rotationAxis(Math.toRadians(ControllerMotion.wrapDegrees(pitchDegrees)),
			1.0, 0.0, 0.0);
		Matrix3d matrix = new Matrix3d().rotation(yaw.mul(pitch));
		return new Rotation(matrix.m00, matrix.m10, matrix.m20, matrix.m01, matrix.m11, matrix.m21,
			matrix.m02, matrix.m12, matrix.m22);
	}

	/** Head model rotation in block coordinates, including the facing basis at zero yaw/pitch. */
	public static Rotation rotation(Basis basis, double yawDegrees, double pitchDegrees) {
		return basis.rotation().multiply(localRotation(yawDegrees, pitchDegrees));
	}

	public static Rotation rotation(Direction facing, double yawDegrees, double pitchDegrees) {
		return rotation(basis(facing), yawDegrees, pitchDegrees);
	}

	/**
	 * World rotation of the assembled contraption. The contraption's local frame
	 * is world-aligned, while yaw/pitch are expressed in the block's facing
	 * basis, so the local rotation is conjugated by B: B * Q * B^-1.
	 */
	public static Rotation worldRotation(Basis basis, double yawDegrees, double pitchDegrees) {
		Rotation b = basis.rotation();
		return b.multiply(localRotation(yawDegrees, pitchDegrees)).multiply(b.transpose());
	}

	public static Rotation worldRotation(Direction facing, double yawDegrees, double pitchDegrees) {
		return worldRotation(basis(facing), yawDegrees, pitchDegrees);
	}

	public static HeadTransform headTransform(Basis basis, double yawDegrees, double pitchDegrees) {
		Rotation rotation = rotation(basis, yawDegrees, pitchDegrees);
		Vector3d pivot = new Vector3d(CENTER).add(basis.y());
		Vector3d translation = pivot.sub(rotation.apply(new Vector3d(PIVOT_X, PIVOT_Y, PIVOT_Z)), new Vector3d());
		return new HeadTransform(translation, rotation);
	}

	/** Relative anchors follow their respective rotating frames; the base anchor stays fixed. */
	public static Vector3d anchorDisplacement(Direction facing, double yaw, double pitch,
			Vector3dc self, Vector3dc yawAnchor, Vector3dc pitchAnchor) {
		Basis basis = basis(facing);
		return basis.localToWorld(self)
			.sub(rotation(basis, yaw, 0).apply(yawAnchor))
			.sub(rotation(basis, yaw, pitch).apply(pitchAnchor));
	}

	public static Vector3d basePoint() {
		return new Vector3d(CENTER);
	}

	public static Vector3d headBottomSource() {
		return new Vector3d(0.5, HEAD_BOTTOM_Y, 0.5);
	}
}
