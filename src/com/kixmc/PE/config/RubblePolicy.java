package com.kixmc.PE.config;

/**
 * Pure-Java configuration clamping and probability helper for deciding whether landed
 * explosion debris remains placed in the world as solid blocks.
 */
public final class RubblePolicy {

    public static final double DEFAULT_REMAIN_PERCENTAGE = 60.0;

    private RubblePolicy() {
    }

    public static double clampPercentage(double rawPercentage) {
        if (!Double.isFinite(rawPercentage)) {
            return DEFAULT_REMAIN_PERCENTAGE;
        }
        return Math.max(0.0, Math.min(100.0, rawPercentage));
    }

    /**
     * @param remainPercentage configured percentage in [0.0, 100.0]
     * @param randomUnit       uniform random double in [0.0, 1.0)
     */
    public static boolean shouldRemainAsBlock(double remainPercentage, double randomUnit) {
        double clamped = clampPercentage(remainPercentage);
        if (clamped <= 0.0) {
            return false;
        }
        if (clamped >= 100.0) {
            return true;
        }
        double unit = Double.isFinite(randomUnit) ? Math.max(0.0, Math.min(0.999999999999, randomUnit)) : 0.5;
        return (unit * 100.0) < clamped;
    }
}
