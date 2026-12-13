package com.kixmc.PE.integration.siege;

/**
 * Resolved parameters for a single siege projectile impact, mirroring MvndiSiege's ship multiplier scaling.
 */
public record SiegeExplosionSpec(
        SiegeProjectileType type,
        int baseRadius,
        int basePenetration,
        boolean shipWeapon,
        double shipMultiplier,
        int maxAffectedBlocks
) {
    public int effectiveRadius() {
        int raw = shipWeapon ? (int) (baseRadius * shipMultiplier) : baseRadius;
        return Math.max(0, raw);
    }

    public int effectivePenetration() {
        int raw = shipWeapon ? (int) (basePenetration * shipMultiplier) : basePenetration;
        return Math.max(1, raw);
    }
}
