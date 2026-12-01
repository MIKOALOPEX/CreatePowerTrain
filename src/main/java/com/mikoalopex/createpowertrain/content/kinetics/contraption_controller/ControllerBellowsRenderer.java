package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3d;
import org.joml.Vector3dc;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/**
 * Short bellows boot. The inner 12 px sleeve is continuous; the outer 14 px
 * ribs are real extruded boxes. The texture is repeated per block of length and
 * cropped per rib, never stretched across the variable boot length.
 */
public final class ControllerBellowsRenderer {
	private static final double INNER_RADIUS = 6.0 / 16.0;
	private static final double OUTER_RADIUS = 7.0 / 16.0;
	private static final double PERIOD = 4.0 / 16.0;
	private static final double RIB_LENGTH = 2.0 / 16.0;
	private static final double OFFSET = 1.0 / 16.0;
	private static final float SIDE_U0 = 0.0F;
	private static final float SIDE_U1 = 14.0F / 16.0F;
	private static final float INNER_U0 = 1.0F / 16.0F;
	private static final float INNER_U1 = 13.0F / 16.0F;
	private static final RenderType SIDES = RenderType.entityCutoutNoCull(
		CreatePowertrain.path("textures/block/contraption_controller/bellows_face.png"));
	private static final RenderType CAPS = RenderType.entityCutoutNoCull(
		CreatePowertrain.path("textures/block/contraption_controller/bellows_top.png"));

	private ControllerBellowsRenderer() {
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, Vector3dc start, Vector3dc end,
			Vector3dc upHint, int light, int color) {
		Mesh mesh = mesh(start, end, upHint);
		VertexConsumer sideConsumer = buffers.getBuffer(SIDES);
		for (Quad quad : mesh.sides)
			emit(pose, sideConsumer, quad, light, color);
		VertexConsumer capConsumer = buffers.getBuffer(CAPS);
		for (Quad quad : mesh.caps)
			emit(pose, capConsumer, quad, light, color);
	}

	static Mesh mesh(Vector3dc start, Vector3dc end, Vector3dc upHint) {
		Vector3d delta = new Vector3d(end).sub(start);
		double length = delta.length();
		if (length < 1.0E-5)
			return new Mesh(List.of(), List.of());
		Vector3d direction = delta.div(length, new Vector3d());
		Vector3d up = new Vector3d(upHint).sub(new Vector3d(direction).mul(upHint.dot(direction)));
		if (up.lengthSquared() < 1.0E-8) {
			up.set(0, 0, 1);
			up.sub(new Vector3d(direction).mul(up.dot(direction)));
		}
		up.normalize();
		Vector3d left = new Vector3d(direction).cross(up, new Vector3d()).normalize();

		List<Quad> sides = new ArrayList<>();
		List<Quad> caps = new ArrayList<>();
		appendInnerSleeve(sides, start, direction, left, up, length);
		appendOuterRibs(sides, caps, start, direction, left, up, length);
		return new Mesh(List.copyOf(sides), List.copyOf(caps));
	}

	private static void appendInnerSleeve(List<Quad> quads, Vector3dc start, Vector3dc direction,
			Vector3dc left, Vector3dc up, double length) {
		double cursor = 0.0;
		while (cursor < length - 1.0E-9) {
			double slice = Math.min(1.0, length - cursor);
			Vector3d a = point(start, direction, cursor);
			Vector3d b = point(start, direction, cursor + slice);
			Vec3[] lower = ring(a, left, up, INNER_RADIUS);
			Vec3[] upper = ring(b, left, up, INNER_RADIUS);
			for (int side = 0; side < 4; side++) {
				int next = (side + 1) % 4;
				quads.add(new Quad(new Vec3[] {lower[side], upper[side], upper[next], lower[next]},
					new float[] {INNER_U0, (float) cursor, INNER_U0, (float) (cursor + slice),
						INNER_U1, (float) (cursor + slice), INNER_U1, (float) cursor}));
			}
			cursor += slice;
		}
	}

	private static void appendOuterRibs(List<Quad> sides, List<Quad> caps, Vector3dc start, Vector3dc direction,
			Vector3dc left, Vector3dc up, double length) {
		int first = (int) Math.floor((0.0 - OFFSET) / PERIOD);
		for (int index = first; ; index++) {
			double ribStart = index * PERIOD + OFFSET;
			double ribEnd = ribStart + RIB_LENGTH;
			if (ribStart >= length - 1.0E-9)
				break;
			double from = Math.max(0.0, ribStart);
			double to = Math.min(length, ribEnd);
			if (to <= from + 1.0E-9)
				continue;
			Vec3[] a = ring(point(start, direction, from), left, up, OUTER_RADIUS);
			Vec3[] b = ring(point(start, direction, to), left, up, OUTER_RADIUS);
			float v0 = (float) (from - Math.floor(ribStart));
			float v1 = (float) (to - Math.floor(ribStart));
			for (int side = 0; side < 4; side++) {
				int next = (side + 1) % 4;
				sides.add(new Quad(new Vec3[] {a[side], b[side], b[next], a[next]},
					new float[] {SIDE_U0, v0, SIDE_U0, v1, SIDE_U1, v1, SIDE_U1, v0}));
			}
			if (Math.abs(from - ribStart) < 1.0E-9)
				caps.add(new Quad(a, new float[] {SIDE_U0, SIDE_U0, SIDE_U0, SIDE_U1,
					SIDE_U1, SIDE_U1, SIDE_U1, SIDE_U0}));
			if (Math.abs(to - ribEnd) < 1.0E-9)
				caps.add(new Quad(new Vec3[] {b[3], b[2], b[1], b[0]},
					new float[] {SIDE_U0, SIDE_U0, SIDE_U0, SIDE_U1, SIDE_U1, SIDE_U1, SIDE_U1, SIDE_U0}));
		}
	}

	private static Vector3d point(Vector3dc start, Vector3dc direction, double distance) {
		return new Vector3d(direction).mul(distance).add(start);
	}

	private static Vec3[] ring(Vector3dc center, Vector3dc left, Vector3dc up, double radius) {
		double l = radius;
		return new Vec3[] {
			new Vec3(center.x() - left.x() * l - up.x() * l, center.y() - left.y() * l - up.y() * l,
				center.z() - left.z() * l - up.z() * l),
			new Vec3(center.x() + left.x() * l - up.x() * l, center.y() + left.y() * l - up.y() * l,
				center.z() + left.z() * l - up.z() * l),
			new Vec3(center.x() + left.x() * l + up.x() * l, center.y() + left.y() * l + up.y() * l,
				center.z() + left.z() * l + up.z() * l),
			new Vec3(center.x() - left.x() * l + up.x() * l, center.y() - left.y() * l + up.y() * l,
				center.z() - left.z() * l + up.z() * l)
		};
	}

	/** Both flange frames are preserved, including yaw twist and a tilted end plane. */
	public static void renderConnected(PoseStack pose, MultiBufferSource buffers, Vector3dc start, Vector3dc end,
			ControllerOrientation.Rotation base, ControllerOrientation.Rotation head, int light, int color) {
		Mesh mesh = connectedMesh(start, end, base, head);
		VertexConsumer sides = buffers.getBuffer(SIDES);
		for (Quad quad : mesh.sides) emit(pose, sides, quad, light, color);
		VertexConsumer caps = buffers.getBuffer(CAPS);
		for (Quad quad : mesh.caps) emit(pose, caps, quad, light, color);
	}

	static Mesh connectedMesh(Vector3dc start, Vector3dc end, ControllerOrientation.Rotation base,
			ControllerOrientation.Rotation head) {
		double distance = start.distance(end);
		if (distance < 1e-6) return new Mesh(List.of(), List.of());
		List<Quad> sides = new ArrayList<>(), caps = new ArrayList<>();
		int count = Math.max(8, (int) Math.ceil(distance * 32));
		double arc = 0;
		for (int i = 0; i < count; i++) {
			double t0 = (double) i / count, t1 = (double) (i + 1) / count;
			Vector3d a = curve(start, end, base, head, t0), b = curve(start, end, base, head, t1);
			double length = a.distance(b);
			if (length < 1e-9) continue;
			double cursor = arc, limit = arc + length;
			while (cursor < limit - 1e-9) {
				double cycle = Math.floor((cursor - OFFSET + 1e-9) / PERIOD);
				double ribStart = cycle * PERIOD + OFFSET;
				boolean raised = cursor < ribStart + RIB_LENGTH - 1e-9;
				double boundary = raised ? ribStart + RIB_LENGTH : ribStart + PERIOD;
				double stop = Math.min(limit, Math.min(boundary, Math.floor(cursor + 1e-9) + 1));
				double ta = t0 + (t1-t0)*(cursor-arc)/length, tb = t0+(t1-t0)*(stop-arc)/length;
				Vec3[] innerA = connectedRing(start,end,base,head,ta,INNER_RADIUS);
				Vec3[] innerB = connectedRing(start,end,base,head,tb,INNER_RADIUS);
				float v0 = (float)(cursor-Math.floor(cursor+1e-9)), v1 = v0+(float)(stop-cursor);
				join(sides,innerA,innerB,INNER_U0,INNER_U1,v0,v1);
				if (raised) {
					Vec3[] outerA=connectedRing(start,end,base,head,ta,OUTER_RADIUS);
					Vec3[] outerB=connectedRing(start,end,base,head,tb,OUTER_RADIUS);
					join(sides,outerA,outerB,SIDE_U0,SIDE_U1,v0,v1);
					if (Math.abs(cursor-ribStart)<1e-8) cap(caps,outerA,false);
					if (Math.abs(stop-ribStart-RIB_LENGTH)<1e-8) cap(caps,outerB,true);
				}
				cursor=stop;
			}
			arc=limit;
		}
		return new Mesh(List.copyOf(sides),List.copyOf(caps));
	}

	private static Vector3d curve(Vector3dc a, Vector3dc b, ControllerOrientation.Rotation base,
			ControllerOrientation.Rotation head, double t) {
		double t2=t*t,t3=t2*t, tangent=a.distance(b)*0.5;
		return new Vector3d(a).mul(2*t3-3*t2+1).fma(-2*t3+3*t2,b)
			.add(base.apply(new Vector3d(0,tangent*(t3-2*t2+t),0)))
			.add(head.apply(new Vector3d(0,tangent*(t3-t2),0)));
	}

	static Vec3[] connectedRing(Vector3dc a, Vector3dc b, ControllerOrientation.Rotation base,
			ControllerOrientation.Rotation head, double t, double radius) {
		org.joml.Quaterniond q=base.quaternion().slerp(head.quaternion(),t);
		// Sweep each cross-section perpendicular to the centerline, preserving flange twist.
		double t2 = t*t, length = a.distance(b)*0.5;
		Vector3d tangent = new Vector3d(a).mul(6*t2-6*t).fma(-6*t2+6*t,b)
			.add(base.apply(new Vector3d(0,length*(3*t2-4*t+1),0)))
			.add(head.apply(new Vector3d(0,length*(3*t2-2*t),0)));
		if (tangent.lengthSquared() > 1e-16) {
			Vector3d normal = q.transform(new Vector3d(0,1,0));
			q.premul(new org.joml.Quaterniond().rotationTo(normal,tangent.normalize()));
		}
		Vector3d x=q.transform(new Vector3d(1,0,0)), z=q.transform(new Vector3d(0,0,1));
		return ring(curve(a,b,base,head,t),z,x,radius);
	}

	private static void join(List<Quad> sides, Vec3[] a, Vec3[] b,float u0,float u1,float v0,float v1) {
		for(int i=0;i<4;i++) { int n=(i+1)%4;
			sides.add(new Quad(new Vec3[]{a[i],b[i],b[n],a[n]},new float[]{u0,v0,u0,v1,u1,v1,u1,v0}));
		}
	}
	private static void cap(List<Quad> caps,Vec3[] ring,boolean reverse) {
		caps.add(new Quad(reverse?new Vec3[]{ring[3],ring[2],ring[1],ring[0]}:ring,
			new float[]{0,0,0,SIDE_U1,SIDE_U1,SIDE_U1,SIDE_U1,0}));
	}

	private static void emit(PoseStack pose, VertexConsumer consumer, Quad quad, int light, int color) {
		Vec3 normal = quad.points[1].subtract(quad.points[0]).cross(quad.points[2].subtract(quad.points[0])).normalize();
		for (int i = 0; i < 4; i++) {
			Vec3 point = quad.points[i];
			consumer.addVertex(pose.last().pose(), (float) point.x, (float) point.y, (float) point.z)
				.setColor(color).setUv(quad.uv[i * 2], quad.uv[i * 2 + 1])
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pose.last(), (float) normal.x, (float) normal.y, (float) normal.z);
		}
	}

	static record Quad(Vec3[] points, float[] uv) {
	}

	static record Mesh(List<Quad> sides, List<Quad> caps) {
	}
}
