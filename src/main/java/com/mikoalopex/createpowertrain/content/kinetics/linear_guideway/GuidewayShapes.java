package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class GuidewayShapes {
    static final double HALF_SLIDER = 6 / 16.0;
    static final double STOP_DEPTH = 2 / 16.0;
    private static final VoxelShape[][] TRACK = new VoxelShape[6][4];
    private static final VoxelShape[] SLIDER = new VoxelShape[6];

    private static final VoxelShape[] SLIDER_COLLIDER = new VoxelShape[6];

    static {
        for (Direction facing : Direction.values()) {
            VoxelShape base = Shapes.or(box(facing, 0, 0, 0, 16, 2, 16), box(facing, 0, 2, 0, 2, 10, 16),
                box(facing, 14, 2, 0, 16, 10, 16), box(facing, 0, 10, 0, 4, 12, 16),
                box(facing, 12, 10, 0, 16, 12, 16));
            for (int caps = 0; caps < 4; caps++) {
                VoxelShape shape = base;
                if ((caps & 1) != 0) shape = Shapes.or(shape, box(facing, 2, 2, 14, 14, 12, 16));
                if ((caps & 2) != 0) shape = Shapes.or(shape, box(facing, 2, 2, 0, 14, 12, 2));
                TRACK[facing.ordinal()][caps] = shape;
            }
            // Leave clearance between the moving collider and the floor and lips of the guide.
            SLIDER_COLLIDER[facing.ordinal()] = Shapes.or(box(facing, 4.5, 2.5, 2, 11.5, 12.5, 14),
                box(facing, 0, 12.5, 0, 16, 16, 16));
            SLIDER[facing.ordinal()] = Shapes.or(box(facing, 2, 2, 2, 14, 10, 14),
                box(facing, 4, 10, 2, 12, 12, 14), box(facing, 0, 12, 0, 16, 16, 16));
        }
    }

    private GuidewayShapes() {}

    static VoxelShape track(Direction facing, int caps, boolean embedded) {
        VoxelShape shape = TRACK[facing.ordinal()][caps];
        return embedded ? Shapes.or(shape, slider(facing)) : shape;
    }

    static VoxelShape slider(Direction facing) {
        return SLIDER[facing.ordinal()];
    }

    static VoxelShape sliderCollider(Direction facing, int roll) {
        String key = "collider/" + facing + "/" + roll;
        return ORIENTED.computeIfAbsent(key, ignored -> {
            VoxelShape result = Shapes.empty();
            for (AABB box : SLIDER_COLLIDER[Direction.SOUTH.ordinal()].toAabbs())
                result = Shapes.or(result, Shapes.create(new AABB(
                    rolled(facing, roll, box.minX, box.minY, box.minZ),
                    rolled(facing, roll, box.maxX, box.maxY, box.maxZ))));
            return result;
        });
    }

    static Direction top(Direction facing, int roll) {
        Vec3 point = rolled(facing, roll, .5, 1, .5).subtract(.5, .5, .5);
        return Direction.getNearest(point.x, point.y, point.z);
    }

    private static Vec3 rolled(Direction facing, int roll, double x, double y, double z) {
        for (int i = 0; i < roll; i++) {
            double oldX = x;
            x = 1 - y;
            y = oldX;
        }
        return rotate(facing, x, y, z);
    }

    private static final java.util.Map<String, VoxelShape> ORIENTED = new java.util.HashMap<>();

    static VoxelShape oriented(Direction facing, int roll, int caps, boolean embedded, boolean sliderOnly) {
        String key = facing + "/" + roll + "/" + caps + "/" + embedded + "/" + sliderOnly;
        return ORIENTED.computeIfAbsent(key, ignored -> {
            VoxelShape base = sliderOnly ? slider(Direction.SOUTH) : track(Direction.SOUTH, caps, embedded);
            VoxelShape result = Shapes.empty();
            for (AABB box : base.toAabbs()) {
                Vec3 a = rolled(facing, roll, box.minX, box.minY, box.minZ);
                Vec3 b = rolled(facing, roll, box.maxX, box.maxY, box.maxZ);
                result = Shapes.or(result, Shapes.create(new AABB(a, b)));
            }
            return result;
        });
    }

    private static VoxelShape box(Direction facing, double x, double y, double z, double X, double Y, double Z) {
        Vec3 a = rotate(facing, x / 16, y / 16, z / 16);
        Vec3 b = rotate(facing, X / 16, Y / 16, Z / 16);
        return Shapes.create(new AABB(a, b));
    }

    private static Vec3 rotate(Direction facing, double x, double y, double z) {
        return switch (facing) {
            case SOUTH -> new Vec3(x, y, z);
            case WEST -> new Vec3(1 - z, y, x);
            case NORTH -> new Vec3(1 - x, y, 1 - z);
            case EAST -> new Vec3(z, y, 1 - x);
            case UP -> new Vec3(x, z, 1 - y);
            case DOWN -> new Vec3(x, 1 - z, y);
        };
    }
}
