package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

/** Standalone boundary checks for the registration-independent winch math. */
public final class HoseWinchMotionTest {
    private static int checks;

    public static void main(String[] args) {
        conversion();
        payoutAndRetraction();
        pointAndLengthBounds();
        stretchBounds();
        fixedBracket();
        invalidInputs();
        sweep();
        continuousMotion();
        System.out.println("Hose winch motion passed: " + checks + " checks");
    }

    private static void continuousMotion() {
        for (double rpm : new double[] {250.88, 256, 100, 32}) {
            double extension = 1;
            int points = 4;
            for (int tick = 0; tick < 4000; tick++) {
                double speed = (tick / 100) % 2 == 0 ? rpm : -rpm;
                var result = HoseWinchMotion.compute(extension, points, speed, 128, 10, false);
                extension = result.firstSegmentExtension();
                points = result.pointCount();
                expect(extension >= 0 && extension <= 1, "Every emitted extension must be valid next tick: " + extension);
            }
        }
        var boundary = HoseWinchMotion.compute(Math.nextUp(0.75), 4, 128, 64, 10, false);
        expect(boundary.firstSegmentExtension() <= 1, "Fractional addition cannot emit an out-of-domain value");
        HoseWinchMotion.compute(boundary.firstSegmentExtension(), boundary.pointCount(), 128, 64, 10, false);
        // A prior version could persist a value a few ULPs beyond the endpoint.
        for (double persisted : new double[] {Math.nextUp(1.0), -Math.ulp(1.0)}) {
            var result = HoseWinchMotion.compute(persisted, 4, 32, 64, 10, false);
            expect(result.firstSegmentExtension() >= 0 && result.firstSegmentExtension() <= 1,
                "Saved roundoff is normalized without changing point count");
        }
    }

    private static void conversion() {
        close(HoseWinchMotion.convertToLinear(512), 1.0);
        close(HoseWinchMotion.movementPerTick(0), 0.0);
        close(HoseWinchMotion.movementPerTick(100), 0.1953125);
        close(HoseWinchMotion.movementPerTick(250.88), 0.49);
        close(HoseWinchMotion.movementPerTick(512), 0.49);
        close(HoseWinchMotion.movementPerTick(-512), -0.49);
        close(HoseWinchMotion.movementPerTick(1_000_000), 0.49);
        expectThrows(() -> HoseWinchMotion.movementPerTick(Double.NaN),
                "Non-finite RPM must be rejected");
    }

    private static void payoutAndRetraction() {
        var extend = HoseWinchMotion.compute(1.0, 2, 1.0, 512, 64, 10, false);
        close(extend.firstSegmentExtension(), 0.49);
        expect(extend.pointCount() == 3, "Paying out must add one point");
        expect(extend.pointsToAdd() == 1 && extend.pointsToRemove() == 0,
                "Payout must report exactly one added point");
        close(extend.targetTotalLength(), 1.49);
        expect(!extend.unchanged(), "A real payout must not be reported as unchanged");
        close(extend.requestedMovementPerTick(), 0.49);

        var retractAtMinimum = HoseWinchMotion.compute(1.0, 2, 1.0, -512, 64, 10, false);
        close(retractAtMinimum.firstSegmentExtension(), 1.0);
        expect(retractAtMinimum.pointCount() == 2, "Two points are the absolute minimum");
        expect(retractAtMinimum.pointsToAdd() == 0 && retractAtMinimum.pointsToRemove() == 0,
                "A two-point hose cannot lose another point");
        close(retractAtMinimum.targetTotalLength(), 1.0);
        expect(retractAtMinimum.unchanged(), "Reeling in at the minimum must change nothing");

        var retractOne = HoseWinchMotion.compute(0.2, 3, 1.2, -512, 64, 10, false);
        close(retractOne.firstSegmentExtension(), 1.0);
        expect(retractOne.pointCount() == 2, "Removing the last removable point must leave two");
        expect(retractOne.pointsToRemove() == 1, "One point must be removed at this step");
        close(retractOne.targetTotalLength(), 1.0);
        expect(!retractOne.unchanged(), "Removing a point is a real change");

        var noMovementPreservesZeroExtension = HoseWinchMotion.compute(0.0, 3, 1.0, 0, 64, 10, false);
        close(noMovementPreservesZeroExtension.firstSegmentExtension(), 0.0);
        expect(noMovementPreservesZeroExtension.pointCount() == 3,
                "Zero RPM must not collapse an equivalent three-point layout");
        expect(noMovementPreservesZeroExtension.unchanged(),
                "Zero RPM must not command point changes");
        close(noMovementPreservesZeroExtension.targetTotalLength(), 1.0);

        var extendZeroExtension = HoseWinchMotion.compute(0.0, 3, 1.0, 512, 64, 10, false);
        close(extendZeroExtension.firstSegmentExtension(), 0.49);
        expect(extendZeroExtension.pointCount() == 3, "A sub-block payout keeps the point count");
        close(extendZeroExtension.targetTotalLength(), 1.49);
    }

    private static void pointAndLengthBounds() {
        var capped = HoseWinchMotion.compute(0.8, 3, 1.8, 512, 2.0, 10, false);
        close(capped.firstSegmentExtension(), 1.0);
        expect(capped.pointCount() == 3, "The target length cap must not add a point");
        close(capped.targetTotalLength(), 2.0);
        expect(capped.maxLengthBlocked(), "The hose maximum must be reported");
        expect(!capped.unchanged(), "A partial payout is still a change");

        var atMaximum = HoseWinchMotion.compute(1.0, 3, 2.0, 512, 2.0, 10, false);
        close(atMaximum.firstSegmentExtension(), 1.0);
        expect(atMaximum.pointCount() == 3, "At the maximum the layout must not change");
        expect(atMaximum.maxLengthBlocked(), "Payout at the maximum must be blocked");
        expect(atMaximum.unchanged(), "Payout at the maximum must be a no-op");

        var retractFromMaximum = HoseWinchMotion.compute(1.0, 3, 2.0, -512, 2.0, 10, false);
        close(retractFromMaximum.firstSegmentExtension(), 0.51);
        expect(retractFromMaximum.pointCount() == 3, "Retraction below the maximum keeps points");
        close(retractFromMaximum.targetTotalLength(), 1.51);
        expect(!retractFromMaximum.maxLengthBlocked(), "Retraction is never blocked by the maximum");
        expect(!retractFromMaximum.unchanged(), "Retraction from the maximum must move");

        var maximumOne = HoseWinchMotion.compute(1.0, 2, 1.0, 512, 1.0, 10, false);
        close(maximumOne.firstSegmentExtension(), 1.0);
        expect(maximumOne.pointCount() == 2 && maximumOne.maxLengthBlocked(),
                "A one-block maximum leaves no room to pay out");
        expect(maximumOne.unchanged(), "A one-block maximum payout must be a no-op");

        var minimumOne = HoseWinchMotion.compute(0.0, 3, 1.0, -100, 64, 10, false);
        close(minimumOne.firstSegmentExtension(), 1.0);
        expect(minimumOne.pointCount() == 2, "The minimum one-block hose has two points");
        expect(minimumOne.pointsToRemove() == 1, "The last fractional segment removes a point");
        close(minimumOne.targetTotalLength(), 1.0);
    }

    private static void stretchBounds() {
        var blocked = HoseWinchMotion.compute(0.5, 3, 1.7, -512, 64, 10, false);
        close(blocked.firstSegmentExtension(), 0.5);
        expect(blocked.pointCount() == 3, "Over-stretch must not change the point count");
        expect(blocked.stretchBlocked(), "Over-stretch must block further retraction");
        expect(blocked.unchanged(), "Blocked retraction must be a no-op");
        close(blocked.requestedMovementPerTick(), -0.49);

        var allowed = HoseWinchMotion.compute(0.5, 3, 1.6, -512, 64, 10, false);
        close(allowed.firstSegmentExtension(), 0.01);
        expect(allowed.pointCount() == 3, "Retraction below the stretch threshold keeps points");
        expect(!allowed.stretchBlocked(), "Retraction below the threshold must be allowed");
        close(allowed.targetTotalLength(), 1.01);

        var payoutWhileStretched = HoseWinchMotion.compute(0.5, 3, 1.7, 512, 64, 10, false);
        close(payoutWhileStretched.firstSegmentExtension(), 0.99);
        expect(payoutWhileStretched.pointCount() == 3, "Payout while stretched keeps the layout");
        expect(!payoutWhileStretched.stretchBlocked(), "Over-stretch must not block payout");
        close(payoutWhileStretched.targetTotalLength(), 1.99);
    }

    private static void fixedBracket() {
        var fixed = HoseWinchMotion.compute(0.4, 4, 2.4, -512, 64, 10, true);
        close(fixed.firstSegmentExtension(), 0.4);
        expect(fixed.pointCount() == 4, "A fixed bracket must keep every point");
        expect(fixed.pointsToAdd() == 0 && fixed.pointsToRemove() == 0,
                "A fixed bracket must not add or remove points");
        close(fixed.targetTotalLength(), 2.4);
        expect(fixed.fixedBracket() && fixed.unchanged(),
                "A fixed bracket must report an unchanged command");
        close(fixed.requestedMovementPerTick(), -0.49);
    }

    private static void invalidInputs() {
        expectThrows(() -> HoseWinchMotion.compute(1.0, 1, 1.0, 512, 64, 10, false),
                "A strand needs at least two points");
        expectThrows(() -> HoseWinchMotion.compute(1.0, 2, 1.0, 512, 0.5, 10, false),
                "The hose maximum cannot be below one block");
        expectThrows(() -> HoseWinchMotion.compute(-0.1, 3, 1.9, 512, 64, 10, false),
                "A negative first segment is invalid");
        expectThrows(() -> HoseWinchMotion.compute(1.1, 3, 2.1, 512, 64, 10, false),
                "A first segment above one is invalid");
        expectThrows(() -> HoseWinchMotion.compute(0.5, 2, 0.5, 512, 64, 10, false),
                "A two-point hose below one block is invalid");
        expectThrows(() -> HoseWinchMotion.compute(1.0, 2, 1.0, 512, 64, -1, false),
                "A negative stretch allowance is invalid");
        expectThrows(() -> HoseWinchMotion.compute(Double.NaN, 2, 1.0, 512, 64, 10, false),
                "NaN extension must be rejected");
        expectThrows(() -> HoseWinchMotion.compute(1.0, 2, Double.NaN, 512, 64, 10, false),
                "NaN length must be rejected");
        expectThrows(() -> HoseWinchMotion.compute(1.0, 2, 1.0, Double.NaN, 64, 10, false),
                "NaN RPM must be rejected");
        expectThrows(() -> HoseWinchMotion.compute(1.0, 2, 1.0, 512, Double.POSITIVE_INFINITY, 10, false),
                "An infinite hose maximum must be rejected");
        expectThrows(() -> HoseWinchMotion.compute(1.0, 2, 1.0, 512, 64, Double.NaN, false),
                "A NaN stretch allowance must be rejected");
    }

    private static void sweep() {
        for (int points = 2; points <= 7; points++) {
            double[] extensions = points == 2 ? new double[] {1.0} : new double[] {0.0, 0.25, 0.5, 1.0};
            for (double extension : extensions) {
                for (double extra : new double[] {0.0, 0.1, 0.49}) {
                    double current = extension + points - 2 + extra;
                    for (double rpm : new double[] {-1024, -512, -100, 0, 100, 512, 1024}) {
                        for (double maximum : new double[] {1.0, 2.0, 8.0, 64.0}) {
                            var motion = HoseWinchMotion.compute(extension, points, current,
                                    rpm, maximum, 10, false);
                            expect(motion.pointCount() >= 2, "Result must keep two points");
                            expect(motion.firstSegmentExtension() >= -1e-9
                                            && motion.firstSegmentExtension() <= 1 + 1e-9,
                                    "Result extension must stay in [0, 1]");
                            close(motion.targetTotalLength(),
                                    motion.firstSegmentExtension() + motion.pointCount() - 2);
                            expect(motion.targetTotalLength() >= 1 - 1e-9,
                                    "Result length must stay at or above one block");
                            expect(Math.abs(motion.requestedMovementPerTick()) <= 0.49 + 1e-9,
                                    "Requested movement must respect the per-tick clamp");
                            expect(motion.pointCount() == points + motion.pointsToAdd() - motion.pointsToRemove(),
                                    "Reported point delta must match the resulting count");
                            expect(motion.pointsToAdd() >= 0 && motion.pointsToRemove() >= 0,
                                    "Point deltas must be non-negative");
                            if (motion.stretchBlocked() || motion.fixedBracket()) {
                                expect(motion.unchanged(), "Blocked commands must be no-ops");
                            }
                        }
                    }
                }
            }
        }
    }

    private static void close(double actual, double expected) {
        expect(Math.abs(actual - expected) < 1e-6, actual + " != " + expected);
    }

    private static void expect(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expectThrows(Runnable action, String message) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError(message);
    }
}
