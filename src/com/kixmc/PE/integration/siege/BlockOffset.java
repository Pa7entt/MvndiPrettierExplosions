package com.kixmc.PE.integration.siege;

/**
 * Immutable relative block offset from the hit block of a siege projectile.
 */
public record BlockOffset(int dx, int dy, int dz) {

    public int distanceSquared() {
        return dx * dx + dy * dy + dz * dz;
    }
}
