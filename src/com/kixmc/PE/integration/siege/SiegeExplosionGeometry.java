package com.kixmc.PE.integration.siege;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure-Java geometry matching MvndiSiege's ProjectileUtil slice &amp; radial destruction bounds.
 * Kept free of Bukkit imports for direct unit testing.
 */
public final class SiegeExplosionGeometry {

    private static final Comparator<BlockOffset> IMPACT_PROXIMITY_ORDER =
            Comparator.comparingInt(BlockOffset::distanceSquared)
                    .thenComparingInt(BlockOffset::dx)
                    .thenComparingInt(BlockOffset::dy)
                    .thenComparingInt(BlockOffset::dz);

    private SiegeExplosionGeometry() {
    }

    /**
     * Computes candidate block offsets that MvndiSiege's algorithm can break on impact,
     * ordered by proximity to the impact block and capped at {@code spec.maxAffectedBlocks()}.
     */
    public static List<BlockOffset> computeCandidateOffsets(HitFace face, SiegeExplosionSpec spec) {
        if (face == null || spec == null || spec.type() == null || spec.maxAffectedBlocks() <= 0) {
            return List.of();
        }

        int radius = spec.effectiveRadius();
        int depth = spec.effectivePenetration();

        // Mirrors ProjectileUtil.getSurroundingBlocks: when r == 0, only the single hit block exists (depth 1).
        if (radius == 0) {
            return List.of(new BlockOffset(0, 0, 0));
        }

        int ix = face.inwardX();
        int iy = face.inwardY();
        int iz = face.inwardZ();

        List<BlockOffset> candidates = new ArrayList<>();

        for (int d = 0; d < depth; d++) {
            double maxSliceRadius = maxRadiusForDepth(spec.type(), radius, d);
            double maxSliceRadiusSq = maxSliceRadius * maxSliceRadius;
            int loopBound = Math.min(radius, (int) Math.floor(maxSliceRadius));

            int depthX = d * ix;
            int depthY = d * iy;
            int depthZ = d * iz;

            for (int u = -loopBound; u <= loopBound; u++) {
                for (int v = -loopBound; v <= loopBound; v++) {
                    if ((double) (u * u + v * v) > maxSliceRadiusSq) {
                        continue;
                    }
                    candidates.add(toOffset(face, depthX, depthY, depthZ, u, v));
                }
            }
        }

        if (candidates.size() > spec.maxAffectedBlocks()) {
            candidates.sort(IMPACT_PROXIMITY_ORDER);
            return List.copyOf(candidates.subList(0, spec.maxAffectedBlocks()));
        }

        return List.copyOf(candidates);
    }

    public static double maxRadiusForDepth(SiegeProjectileType type, int effectiveRadius, int depth) {
        if (type.isTrebuchetSliceDecay()) {
            return depth > 0 ? 2.0 : effectiveRadius;
        }
        return depth > 1 ? 0.3 : effectiveRadius;
    }

    private static BlockOffset toOffset(HitFace face, int depthX, int depthY, int depthZ, int u, int v) {
        return switch (face) {
            case NORTH, SOUTH -> new BlockOffset(depthX + u, depthY + v, depthZ);
            case EAST, WEST -> new BlockOffset(depthX, depthY + v, depthZ + u);
            case UP, DOWN -> new BlockOffset(depthX + u, depthY, depthZ + v);
        };
    }
}
