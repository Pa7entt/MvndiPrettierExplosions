package com.kixmc.PE.integration.siege;

/**
 * Pure-Java spawn shift and ejection velocity computed for a single broken siege block.
 */
public record SiegeDebrisMotion(
        double spawnShiftX,
        double spawnShiftY,
        double spawnShiftZ,
        double velX,
        double velY,
        double velZ,
        boolean exitSide
) {
}
