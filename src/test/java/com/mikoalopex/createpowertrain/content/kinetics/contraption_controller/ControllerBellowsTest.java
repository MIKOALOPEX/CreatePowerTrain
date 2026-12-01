package com.mikoalopex.createpowertrain.content.kinetics.contraption_controller;

import java.util.List;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.LoadingModList;
import org.joml.Vector3d;

/** Geometry checks for the 12 px inner sleeve and 14 px extruded bellows ribs. */
public final class ControllerBellowsTest {
	private static final double INNER = 6.0 / 16.0;
	private static final double OUTER = 7.0 / 16.0;

	public static void main(String[] args) {
		bootstrap();
		ControllerBellowsRenderer.Mesh shortMesh = ControllerBellowsRenderer.mesh(
			new Vector3d(0.5, 0.5, 0.5), new Vector3d(0.5, 1.0, 0.5), new Vector3d(1, 0, 0));
		check(shortMesh.sides().size() == 12, "Short inner sleeve and ribs");
		check(shortMesh.caps().size() == 4, "Short rib caps");
		for (int i = 0; i < 4; i++)
			checkWidth(shortMesh.sides().get(i), INNER, "Inner sleeve width");
		for (int i = 4; i < shortMesh.sides().size(); i++)
			checkWidth(shortMesh.sides().get(i), OUTER, "Outer rib width");
		for (int i = 0; i < 4; i++) {
			float[] uv = shortMesh.sides().get(i).uv();
			close(uv[0], 1.0 / 16.0, "Inner u0");
			close(uv[4], 13.0 / 16.0, "Inner u1");
			close(uv[3] - uv[1], 0.5, "Inner v follows length");
		}
		for (int i = 4; i < shortMesh.sides().size(); i++) {
			float[] uv = shortMesh.sides().get(i).uv();
			close(uv[0], 0.0, "Outer u0");
			close(uv[4], 14.0 / 16.0, "Outer u1");
			check(uv[3] - uv[1] <= 2.0 / 16.0 + 1.0E-6, "Rib v is cropped, not stretched");
		}

		ControllerBellowsRenderer.Mesh longMesh = ControllerBellowsRenderer.mesh(
			new Vector3d(0.5, 0.5, 0.5), new Vector3d(0.5, 2.0, 0.5), new Vector3d(1, 0, 0));
		check(longMesh.sides().size() == 32, "Long inner sleeve repeats per block");
		check(longMesh.caps().size() == 12, "Long rib caps");
		for (int i = 0; i < 8; i++) {
			float[] uv = longMesh.sides().get(i).uv();
			check(uv[3] - uv[1] <= 1.0 + 1.0E-6, "Inner v chunk never exceeds one block");
			close(uv[0], 1.0 / 16.0, "Long inner u0");
			close(uv[4], 13.0 / 16.0, "Long inner u1");
		}
		check(ControllerBellowsRenderer.mesh(new Vector3d(0.5, 0.5, 0.5), new Vector3d(0.5, 0.5, 0.5),
			new Vector3d(1, 0, 0)).sides().isEmpty(), "Zero length emits nothing");
		for (var facing : net.minecraft.core.Direction.values()) {
			var base = ControllerOrientation.basis(facing).rotation();
			for (double pitch : new double[]{0,45,90,179,-90}) {
				var head=ControllerOrientation.headTransform(ControllerOrientation.basis(facing),73,pitch);
				var a=ControllerOrientation.basePoint(); var b=head.apply(ControllerOrientation.headBottomSource());
				var mesh=ControllerBellowsRenderer.connectedMesh(a,b,base,head.rotation());
				for(var q:mesh.sides()) for(var point:q.points())
					check(Double.isFinite(point.x+point.y+point.z),"Finite articulated mesh");
				for(double t:new double[]{0,1}) {
					var ring=ControllerBellowsRenderer.connectedRing(a,b,base,head.rotation(),t,INNER);
					var frame=t==0?base:head.rotation(); var center=t==0?a:b;
					for(var point:ring) {
						var local=frame.reverse(new Vector3d(point.x,point.y,point.z).sub(center));
						close(local.y,0,"Ring seated on flange plane");
						close(Math.abs(local.x),INNER,"Flange width");
						close(Math.abs(local.z),INNER,"Flange depth");
					}
				}
			}
		}
		for (var facing : net.minecraft.core.Direction.values()) {
			var self = new Vector3d(1,2,3);
			var yawAnchor = new Vector3d(2,0,0);
			var pitchAnchor = new Vector3d(0,3,0);
			var shift = ControllerOrientation.anchorDisplacement(facing,90,90,self,yawAnchor,pitchAnchor);
			var local = ControllerOrientation.basis(facing).worldToLocal(shift);
			close(local.distance(new Vector3d(-2,2,5)),0,"Separate yaw and pitch pivot offsets");
		}
		// Lateral offsets must not leave horizontal rings flattened along the centerline.
		var identity = ControllerOrientation.basis(net.minecraft.core.Direction.UP).rotation();
		for (Vector3d offset : List.of(new Vector3d(2,0,0), new Vector3d(0,0,-2),
				new Vector3d(20,0,20), new Vector3d(-0.25,0,0))) {
			Vector3d start = new Vector3d(), end = new Vector3d(offset);
			double t = 0.5, h = 1e-5;
			var ring = ControllerBellowsRenderer.connectedRing(start,end,identity,identity,t,INNER);
			var before = ControllerBellowsRenderer.connectedRing(start,end,identity,identity,t-h,0)[0];
			var after = ControllerBellowsRenderer.connectedRing(start,end,identity,identity,t+h,0)[0];
			var tangent = after.subtract(before).normalize();
			var center = ControllerBellowsRenderer.connectedRing(start,end,identity,identity,t,0)[0];
			for (var point : ring) close(point.subtract(center).dot(tangent),0,"Lateral ring perpendicular to curve");
			close(ring[0].distanceTo(ring[1]),2*INNER,"Lateral sleeve retains width");
		}
		System.out.println("ControllerBellows: 12/14px widths, rib cropping, inner repeat and zero length passed");
	}

	private static void checkWidth(ControllerBellowsRenderer.Quad quad, double expected, String message) {
		for (int i = 0; i < 4; i++) {
			var point = quad.points()[i];
			double halfWidth = Math.max(Math.abs(point.x - 0.5), Math.abs(point.z - 0.5));
			close(halfWidth, expected, message);
		}
	}

	private static void bootstrap() {
		SharedConstants.tryDetectVersion();
		LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static void close(double actual, double expected, String message) {
		if (Math.abs(actual - expected) > 1.0E-6)
			throw new AssertionError(message + ": " + actual + " != " + expected);
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
	}
}
