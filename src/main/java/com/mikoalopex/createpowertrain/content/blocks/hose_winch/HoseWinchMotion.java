package com.mikoalopex.createpowertrain.content.blocks.hose_winch;

/**
 * Pure arithmetic core for a retractable physical hose winch.
 *
 * <p>This class has no Minecraft, Create or Simulated imports. The caller reads
 * the live strand state, calls {@link #compute}, then applies the returned
 * point delta at the owner end and writes the returned first-segment extension.
 * The calculation is independent of registration, block entities and models.</p>
 *
 * <p>Directions follow the native rope winch: a positive RPM pays hose out
 * (extension grows), a negative RPM reels it in. The RPM conversion mirrors
 * Create's {@code KineticBlockEntity.convertToLinear} ({@code rpm / 512}) and
 * is clamped to {@value #MAX_LINEAR_PER_TICK} blocks per tick.</p>
 *
 * <p>The strand is expected to keep at least {@value #MIN_POINT_COUNT} points.
 * The commanded total length ({@code extension + points - 2}) never drops below
 * {@value #MIN_TOTAL_LENGTH} and payout never grows beyond the supplied hose
 * maximum. The maximum caps payout only: a strand already longer than the
 * maximum may still retract at the normal per-tick rate instead of jumping. A
 * fixed bracket means the strand is pinned and no command is produced. An
 * over-stretched strand may not be reeled in further; paying out remains
 * possible.</p>
 */
public final class HoseWinchMotion {

    /** Create's {@code KineticBlockEntity.convertToLinear} divisor. */
    public static final double RPM_PER_LINEAR = 512.0;
    /** Native rope winch movement clamp, in blocks per tick. */
    public static final double MAX_LINEAR_PER_TICK = 0.49;
    /** A strand needs a start and an end point. */
    public static final int MIN_POINT_COUNT = 2;
    /** Shortest commandable hose length, in blocks. */
    public static final double MIN_TOTAL_LENGTH = 1.0;

    private static final double EPSILON = 1e-9;

    private HoseWinchMotion() {
    }

    /**
     * Result of one winch tick.
     *
     * @param firstSegmentExtension  commanded first-segment length
     * @param pointCount             resulting point count
     * @param pointsToAdd            points to prepend at the owner end
     * @param pointsToRemove         points to remove from the owner end
     * @param targetTotalLength      {@code firstSegmentExtension + pointCount - 2}
     * @param requestedMovementPerTick clamped RPM movement before anchor/stretch/max guards
     * @param fixedBracket           a fixed bracket kept the strand unchanged
     * @param stretchBlocked         over-stretch prevented further retraction
     * @param maxLengthBlocked       the hose maximum prevented further payout
     * @param unchanged              no extension or point-count change was commanded
     */
    public record Motion(
            double firstSegmentExtension,
            int pointCount,
            int pointsToAdd,
            int pointsToRemove,
            double targetTotalLength,
            double requestedMovementPerTick,
            boolean fixedBracket,
            boolean stretchBlocked,
            boolean maxLengthBlocked,
            boolean unchanged) {
    }

    /** Create-compatible RPM to linear blocks-per-tick conversion. */
    public static double convertToLinear(double rpm) {
        requireFinite(rpm, "rpm");
        return rpm / RPM_PER_LINEAR;
    }

    /** Clamped per-tick movement used by the winch. */
    public static double movementPerTick(double rpm) {
        double linear = convertToLinear(rpm);
        return Math.max(-MAX_LINEAR_PER_TICK, Math.min(MAX_LINEAR_PER_TICK, linear));
    }

    /**
     * Convenience overload for callers that do not track physical stretch. The
     * current total is assumed to equal the nominal point layout, so the
     * over-stretch guard cannot trigger.
     */
    public static Motion compute(double firstSegmentExtension, int pointCount, double rpm,
            double hoseMaxLength, double maxStretchPercent, boolean fixedBracket) {
        return compute(firstSegmentExtension, pointCount,
                firstSegmentExtension + pointCount - MIN_POINT_COUNT,
                rpm, hoseMaxLength, maxStretchPercent, fixedBracket);
    }

    /**
     * Computes the next winch command.
     *
     * @param firstSegmentExtension current first-segment length, in [0, 1]
     * @param pointCount            current strand point count, at least 2
     * @param currentTotalLength    live sum of point distances; may include solver stretch
     * @param rpm                   kinetic speed in RPM
     * @param hoseMaxLength         largest allowed commanded length, at least 1
     * @param maxStretchPercent     allowed stretch before retraction is refused, at least 0
     * @param fixedBracket          true when a bracket pins the strand
     */
    public static Motion compute(double firstSegmentExtension, int pointCount, double currentTotalLength,
            double rpm, double hoseMaxLength, double maxStretchPercent, boolean fixedBracket) {
        requireFinite(firstSegmentExtension, "firstSegmentExtension");
        requireFinite(currentTotalLength, "currentTotalLength");
        requireFinite(hoseMaxLength, "hoseMaxLength");
        requireFinite(maxStretchPercent, "maxStretchPercent");
        if (pointCount < MIN_POINT_COUNT) {
            throw new IllegalArgumentException("pointCount must be at least " + MIN_POINT_COUNT);
        }
        if (firstSegmentExtension < -EPSILON || firstSegmentExtension > 1.0 + EPSILON) {
            throw new IllegalArgumentException("firstSegmentExtension must be in [0, 1]");
        }
        // Native strand persistence preserves doubles, including boundary roundoff.
        firstSegmentExtension = Math.max(0.0, Math.min(1.0, firstSegmentExtension));
        if (currentTotalLength < 0.0) {
            throw new IllegalArgumentException("currentTotalLength must be non-negative");
        }
        if (hoseMaxLength < MIN_TOTAL_LENGTH) {
            throw new IllegalArgumentException("hoseMaxLength must be at least " + MIN_TOTAL_LENGTH);
        }
        if (maxStretchPercent < 0.0) {
            throw new IllegalArgumentException("maxStretchPercent must be non-negative");
        }
        if (firstSegmentExtension + pointCount - MIN_POINT_COUNT < MIN_TOTAL_LENGTH - EPSILON) {
            throw new IllegalArgumentException("nominal total length must be at least " + MIN_TOTAL_LENGTH);
        }

        double requested = movementPerTick(rpm);
        double desiredTotal = firstSegmentExtension + pointCount - MIN_POINT_COUNT;

        if (fixedBracket) {
            return held(firstSegmentExtension, pointCount, requested, true, false, false);
        }

        boolean overStretched = currentTotalLength
                > desiredTotal * (1.0 + maxStretchPercent / 100.0);
        if (requested < 0.0 && overStretched) {
            return held(firstSegmentExtension, pointCount, requested, false, true, false);
        }

        double applied = requested;
        boolean maxLengthBlocked = false;
        if (applied > 0.0) {
            double maxAllowed = hoseMaxLength - desiredTotal;
            boolean atLimit = currentTotalLength >= hoseMaxLength - EPSILON;
            boolean wouldExceed = desiredTotal + applied > hoseMaxLength + EPSILON;
            if (atLimit || wouldExceed) {
                applied = Math.max(0.0, Math.min(applied, maxAllowed));
                maxLengthBlocked = true;
            }
        }
        if (applied <= EPSILON && applied >= -EPSILON) {
            applied = 0.0;
        }
        if (applied == 0.0) {
            return held(firstSegmentExtension, pointCount, requested, false, false, maxLengthBlocked);
        }

        // Move the fractional first segment, then normalize point counts. Points
        // live at the owner end, so additions and removals always affect index 0.
        double extension = firstSegmentExtension + applied;
        int points = pointCount;
        int pointsToAdd = 0;
        int pointsToRemove = 0;

        if (points <= MIN_POINT_COUNT && extension < MIN_TOTAL_LENGTH) {
            extension = MIN_TOTAL_LENGTH;
        }
        while (extension > 1.0 + EPSILON) {
            extension -= 1.0;
            points++;
            pointsToAdd++;
        }
        while (extension < -EPSILON) {
            if (points <= MIN_POINT_COUNT) {
                extension = MIN_TOTAL_LENGTH;
                break;
            }
            extension += 1.0;
            points--;
            pointsToRemove++;
            if (points <= MIN_POINT_COUNT && extension < MIN_TOTAL_LENGTH) {
                extension = MIN_TOTAL_LENGTH;
                break;
            }
        }
        if (points <= MIN_POINT_COUNT && extension < MIN_TOTAL_LENGTH) {
            extension = MIN_TOTAL_LENGTH;
        }
        // Normalization tolerates roundoff; never emit a value outside the input domain.
        extension = Math.max(0.0, Math.min(1.0, extension));
        if (Math.abs(extension) < EPSILON) extension = 0.0;

        double targetTotal = extension + points - MIN_POINT_COUNT;
        if (targetTotal < MIN_TOTAL_LENGTH - EPSILON) {
            // Defensive fallback; the normalization above should already prevent it.
            extension = MIN_TOTAL_LENGTH;
            points = MIN_POINT_COUNT;
            pointsToAdd = 0;
            pointsToRemove = pointCount - MIN_POINT_COUNT;
            targetTotal = MIN_TOTAL_LENGTH;
        }

        boolean unchanged = points == pointCount
                && pointsToAdd == 0
                && pointsToRemove == 0
                && Math.abs(extension - firstSegmentExtension) < EPSILON;
        return new Motion(extension, points, pointsToAdd, pointsToRemove, targetTotal,
                requested, false, false, maxLengthBlocked, unchanged);
    }

    private static Motion held(double extension, int pointCount, double requested,
            boolean fixedBracket, boolean stretchBlocked, boolean maxLengthBlocked) {
        return new Motion(extension, pointCount, 0, 0,
                extension + pointCount - MIN_POINT_COUNT, requested,
                fixedBracket, stretchBlocked, maxLengthBlocked, true);
    }

    private static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}
