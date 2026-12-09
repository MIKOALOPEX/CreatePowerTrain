package com.mikoalopex.createpowertrain.content.kinetics.linear_guideway;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Optional speed overrides for controllers, in blocks per second along the track direction. */
public final class GuidewayDriveInputs {
    @FunctionalInterface
    public interface Controller {
        OptionalDouble targetSpeed(ServerLevel level, BlockPos rail, int redstoneSignal);
    }

    private static final List<Controller> CONTROLLERS = new ArrayList<>();

    private GuidewayDriveInputs() {}

    public static void register(Controller controller) { CONTROLLERS.add(controller); }

    static double targetSpeed(ServerLevel level, BlockPos rail, double kineticSpeed) {
        for (Controller controller : CONTROLLERS) {
            OptionalDouble override = controller.targetSpeed(level, rail, level.getBestNeighborSignal(rail));
            if (override.isPresent() && Double.isFinite(override.getAsDouble()))
                return override.getAsDouble();
        }
        return kineticSpeed;
    }
}
