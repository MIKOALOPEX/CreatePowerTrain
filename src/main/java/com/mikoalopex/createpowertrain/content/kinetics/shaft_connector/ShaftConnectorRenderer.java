package com.mikoalopex.createpowertrain.content.kinetics.shaft_connector;

import com.mikoalopex.createpowertrain.CreatePowertrain;
import com.mikoalopex.createpowertrain.content.kinetics.coupling.CouplingJointKinematics;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.BellowsHoseRenderer;
import com.mikoalopex.createpowertrain.content.blocks.fire_hose.FireHoseDynamicRenderer;
import com.mikoalopex.createpowertrain.integration.sable.SableStructureClientCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.joml.*;
import java.util.*;
import static com.mikoalopex.createpowertrain.content.kinetics.shaft_connector.ShaftConnectorGeometry.*;

public class ShaftConnectorRenderer extends KineticBlockEntityRenderer<ShaftConnectorBlockEntity> {
    private static final Map<String, PartialModel> MODELS = new LinkedHashMap<>();
    static {
        for (String part : new String[]{"shaft", "hookhand", "bellowshand"})
            MODELS.put(part, PartialModel.of(CreatePowertrain.path("block/shaft_connector/" + part)));
    }
    private static final RenderType AXIS = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("create", "textures/block/axis.png"));
    private static final RenderType BELLOWS = RenderType.entityCutoutNoCull(CreatePowertrain.path("textures/block/phys_hose_black.png"));
    public ShaftConnectorRenderer(BlockEntityRendererProvider.Context context) { super(context); }
    public static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        MODELS.values().forEach(m -> event.register(ModelResourceLocation.standalone(m.modelLocation())));
    }
    @Override protected void renderSafe(ShaftConnectorBlockEntity be, float partial, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        var facing = be.getBlockState().getValue(ShaftConnectorBlock.FACING);
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        Vec3 a = be.localAnchor().subtract(origin);
        Vec3 axisA = Vec3.atLowerCornerOf(facing.getNormal());
        double phase = getAngleForBe(be, be.getBlockPos(), facing.getAxis()) * facing.getAxisDirection().getStep();
        var orientation = facing.getRotation();
        Vector3f reference = orientation.transform(new Vector3f(1, 0, 0));
        Vec3 pin = vec(new Vector3d(reference.x, reference.y, reference.z)
            .rotateAxis(phase, axisA.x, axisA.y, axisA.z));
        var shaftBuffer = CachedBuffers.partialFacing(MODELS.get("shaft"), be.getBlockState(), facing);
        renderRotatingBuffer(be, shaftBuffer, pose, buffers.getBuffer(RenderType.cutoutMipped()), light);
        boolean linked = be.partnerId() != null && be.renderPartnerAnchor() != null
            && SableStructureClientCompat.renderTargetAvailable(be.renderPartnerBody());
        if (!linked || be.bellows())
            draw(be.bellows() ? "bellowshand" : "hookhand", a, axisA, pin, 5.0/16, pose, buffers, light, overlay);
        if (!linked) return;
        if (be.endpointId().compareTo(be.partnerId()) > 0) return;
        var transform = SableStructureClientCompat.transformFireHoseTarget(be, be.renderPartnerBody(),
            vector(be.renderPartnerAnchor()), vector(be.renderPartnerNormal()));
        Vec3 b = vec(transform.partnerCenter()).subtract(origin);
        Vec3 axisB = vec(transform.partnerNormal()).normalize();
        Vec3 delta = b.subtract(a);
        if (delta.lengthSqr() < 1e-8) return;
        Vec3 direction = delta.normalize();
        int stressColor = stressColor(delta.length(), net.createmod.catnip.animation.AnimationTickHolder.getRenderTime(be.getLevel()));
        if (be.bellows()) {
            bellows(a.subtract(axisA.scale(2.25/16)), b.subtract(axisB.scale(2.25/16)), axisA, axisB, pin,
                pose, buffers, light, stressColor);
            return;
        }
        Vector3d referenceA = new Vector3d(reference.x, reference.y, reference.z);
        Vector3d referenceB = ShaftConnectorJointKinematics.transport(referenceA, vector(axisA), vector(axisB.scale(-1)));
        var jointA = ShaftConnectorJointKinematics.solve(vector(axisA), vector(direction.scale(-1)), referenceA, phase);
        var jointB = ShaftConnectorJointKinematics.solve(vector(axisB), vector(direction), referenceB, -phase);
        Vec3 middleAxisA = vec(jointA.middleAxis()), middleAxisB = vec(jointB.middleAxis());
        draw("hookhand", a, axisA, vec(jointA.endpointPin()), 5.0/16, pose, buffers, light, overlay);
        draw("hookhand", b, axisB, vec(jointB.endpointPin()), 5.0/16, pose, buffers, light, overlay);
        draw("hookhand", a, middleAxisA, vec(jointA.middlePin()), 5.0/16, pose, buffers, light, overlay);
        draw("hookhand", b, middleAxisB, vec(jointB.middlePin()), 5.0/16, pose, buffers, light, overlay);
        Vec3 start = a.subtract(middleAxisA.scale(5.0/16));
        Vec3 end = b.subtract(middleAxisB.scale(5.0/16));
        if (end.distanceToSqr(start) > 1e-8) {
            Vec3 shaftAxis = end.subtract(start).normalize();
            Vector3d shaftPin = ShaftConnectorJointKinematics.transport(referenceA, vector(axisA), vector(shaftAxis))
                .rotateAxis(phase, shaftAxis.x, shaftAxis.y, shaftAxis.z);
            renderAxis(start, end, shaftAxis, vec(shaftPin), jointA, jointB, pose, buffers, light, stressColor);
        }
    }
    private static void renderAxis(Vec3 a, Vec3 b, Vec3 normal, Vec3 up,
            ShaftConnectorJointKinematics.Joint jointA, ShaftConnectorJointKinematics.Joint jointB,
            PoseStack pose, MultiBufferSource buffers, int light, int color) {
        Vec3 side = up.cross(normal).normalize().scale(.125);
        Vec3 vertical = up.scale(.125);
        Vec3[] corners = {side.subtract(vertical), side.scale(-1).subtract(vertical), side.scale(-1).add(vertical), side.add(vertical)};
        double length = a.distanceTo(b);
        double[] starts = new double[4], ends = new double[4];
        double fromDistance = 0, toDistance = length;
        for (int i = 0; i < 4; i++) {
            Vector3d offsetA = new Vector3d(jointA.middleAxis()).mul(-5.0 / 16).add(vector(corners[i]));
            Vector3d offsetB = new Vector3d(jointB.middleAxis()).mul(-5.0 / 16).add(vector(corners[i]));
            starts[i] = -ShaftConnectorJointKinematics.socketInset(offsetA, vector(normal.scale(-1)), jointA.middleAxis(), jointA.middlePin());
            ends[i] = length + ShaftConnectorJointKinematics.socketInset(offsetB, vector(normal), jointB.middleAxis(), jointB.middlePin());
            fromDistance = java.lang.Math.min(fromDistance, starts[i]);
            toDistance = java.lang.Math.max(toDistance, ends[i]);
        }
        double first = fromDistance, span = toDistance - fromDistance;
        var consumer = buffers.getBuffer(AXIS);
        com.mikoalopex.createpowertrain.content.blocks.fire_hose.HoseTexture.split(0, span, (from,to,v0,v1) -> {
            for(int i=0;i<4;i++) {
                int next=(i+1)%4;
                Vec3[] points={axisCorner(a,normal,corners[i],first+span*from,starts[i],ends[i]),
                    axisCorner(a,normal,corners[i],first+span*to,starts[i],ends[i]),
                    axisCorner(a,normal,corners[next],first+span*to,starts[next],ends[next]),
                    axisCorner(a,normal,corners[next],first+span*from,starts[next],ends[next])};
                Vec3 n=points[1].subtract(points[0]).cross(points[2].subtract(points[0])).normalize();
                float[] us={6f/16,6f/16,10f/16,10f/16}, vs={v0,v1,v1,v0};
                for(int j=0;j<4;j++) consumer.addVertex(pose.last().pose(),(float)points[j].x,(float)points[j].y,(float)points[j].z)
                    .setColor(color).setUv(us[j],vs[j]).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose.last(),(float)n.x,(float)n.y,(float)n.z);
            }
        });
    }
    private static int stressColor(double distance, double renderTime) {
        double snapDistance = ShaftConnectorBlockEntity.snappingDistance();
        if (distance <= snapDistance) return 0xffffffff;
        double alpha = 0.3;
        double pulse = java.lang.Math.sin(renderTime / 3) * 0.5 + 0.5;
        alpha *= pulse * 0.75 + 0.25;
        int channel = net.minecraft.util.Mth.clamp((int) (255 * (1 - alpha * 2)), 0, 255);
        return 0xffff0000 | channel << 8 | channel;
    }

    private static Vec3 axisCorner(Vec3 origin, Vec3 axis, Vec3 corner, double distance, double min, double max) {
        return origin.add(axis.scale(java.lang.Math.max(min, java.lang.Math.min(max, distance)))).add(corner);
    }
    private static void bellows(Vec3 a, Vec3 b, Vec3 na, Vec3 nb, Vec3 initialUp,
            PoseStack pose, MultiBufferSource buffers, int light, int color) {
        Vec3 portA = a, portB = b;
        // The first quarter pixel is embedded in the head, leaving two pixels exposed.
        float straightLength = 2.25f / 16;
        a = a.add(na.scale(straightLength));
        b = b.add(nb.scale(straightLength));
        double influence = java.lang.Math.min(.5, a.distanceTo(b)/3);
        Vec3 ca = a.add(na.scale(influence)), cb = b.add(nb.scale(influence));
        int count = java.lang.Math.max(8, (int) java.lang.Math.ceil(a.distanceTo(b)*8));
        var ribs = new ArrayList<BellowsHoseRenderer.Segment>();
        var tube = buffers.getBuffer(BELLOWS);
        FireHoseDynamicRenderer.renderSegment(pose,vector(na),vector(na),vector(initialUp),vector(initialUp),
            vector(portA),vector(a),0,straightLength,light,color,tube,4,4);
        Vec3 previous = a, previousNormal = na, up = initialUp;
        float distance = 0;
        for (int i=1; i<=count; i++) {
            double t=(double)i/count, s=1-t;
            Vec3 point=a.scale(s*s*s).add(ca.scale(3*s*s*t)).add(cb.scale(3*s*t*t)).add(b.scale(t*t*t));
            Vec3 normal=ca.subtract(a).scale(3*s*s).add(cb.subtract(ca).scale(6*s*t)).add(b.subtract(cb).scale(3*t*t)).normalize();
            if (normal.lengthSqr()<1e-10) normal=point.subtract(previous).normalize();
            Vec3 nextUp=up.subtract(normal.scale(up.dot(normal))).normalize();
            if(nextUp.lengthSqr()<1e-10) nextUp=transverse(normal,0);
            float nextDistance=distance+(float)previous.distanceTo(point);
            FireHoseDynamicRenderer.renderSegment(pose,vector(previousNormal),vector(normal),vector(up),vector(nextUp),
                vector(previous),vector(point),distance,nextDistance,light,color,tube,4,4);
            ribs.add(BellowsHoseRenderer.segment(vector(previous),vector(point),vector(previousNormal),vector(normal),vector(up),vector(nextUp),distance,4,light,color));
            previous=point; previousNormal=normal; up=nextUp; distance=nextDistance;
        }
        Vec3 inwardB = nb.scale(-1);
        FireHoseDynamicRenderer.renderSegment(pose,vector(inwardB),vector(inwardB),vector(up),vector(up),
            vector(b),vector(portB),distance,distance+straightLength,light,color,tube,4,4);
        BellowsHoseRenderer.render(pose,buffers,ribs);
    }
    private static void draw(String part, Vec3 center, Vec3 axis, Vec3 pin, double pivotY,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose(); pose.translate(center.x,center.y,center.z);
        pose.mulPose(new Quaternionf(CouplingJointKinematics.frame(vector(pin),vector(axis))));
        pose.translate(-.5,-pivotY,-.5);
        CachedBuffers.partial(MODELS.get(part),Blocks.AIR.defaultBlockState()).light(light).overlay(overlay)
            .renderInto(pose,buffers.getBuffer(RenderType.cutoutMipped()));
        pose.popPose();
    }
    private static Vector3d vector(Vec3 v) {return new Vector3d(v.x,v.y,v.z);}
    private static Vec3 vec(Vector3dc v) {return new Vec3(v.x(),v.y(),v.z());}
    @Override public boolean shouldRenderOffScreen(ShaftConnectorBlockEntity be) {return true;}
    @Override public boolean shouldRender(ShaftConnectorBlockEntity be, Vec3 camera) {
        return true;
    }
    @Override public AABB getRenderBoundingBox(ShaftConnectorBlockEntity be) {
        if (be.renderPartnerAnchor()==null) return new AABB(be.getBlockPos()).inflate(1);
        var target=SableStructureClientCompat.transformFireHoseTarget(be,be.renderPartnerBody(),vector(be.renderPartnerAnchor()),vector(be.renderPartnerNormal()));
        return new AABB(be.localAnchor(),vec(target.partnerCenter())).inflate(1);
    }
}
