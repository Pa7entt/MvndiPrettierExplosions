package com.kixmc.PE.integration.siege;

/**
 * Pure-Java directional crater-ejection math for MvndiSiege wall, ground, and breach impacts.
 * Ensures broken blocks blast cleanly out of the impact crater toward open air instead of
 * colliding inside the penetration tunnel.
 */
public final class SiegeDebrisPhysics {

    public static final double MAX_DEBRIS_SPEED = 4.0;
    public static final double MAX_VERTICAL_SPEED = 2.5;

    private SiegeDebrisPhysics() {
    }

    /**
     * Computes spawn position adjustments and ejection velocity for a block broken by a siege projectile.
     *
     * @param face               struck face (normal points outward from wall into open air)
     * @param offset             broken block's integer offset from hitBlock
     * @param maxBrokenDepth     deepest broken depth (>= 0) along face.inward
     * @param breachedThrough    true if open air exists immediately behind the crater exit
     * @param velocityMultiplier configured siege-weapons.velocity-multiplier
     * @param randOut            uniform random in [0, 1) controlling outward speed variation
     * @param randCone           uniform random in [0, 1) controlling radial cone spread
     * @param randAngle          uniform random in [0, 1) for center-axis scatter direction
     */
    public static SiegeDebrisMotion computeMotion(
            HitFace face,
            BlockOffset offset,
            int maxBrokenDepth,
            boolean breachedThrough,
            double velocityMultiplier,
            double randOut,
            double randCone,
            double randAngle
    ) {
        if (face == null || offset == null) {
            return new SiegeDebrisMotion(0.0, 0.0, 0.0, 0.0, 0.4, 0.0, false);
        }

        double uOut = clamp01(randOut);
        double uCone = clamp01(randCone);
        double uAngle = clamp01(randAngle);

        int depth = offset.dx() * face.inwardX()
                + offset.dy() * face.inwardY()
                + offset.dz() * face.inwardZ();
        int clampedMaxDepth = Math.max(0, maxBrokenDepth);
        boolean exitSide = breachedThrough && clampedMaxDepth > 0 && depth > (clampedMaxDepth / 2.0);

        int ex = exitSide ? face.inwardX() : face.normalX();
        int ey = exitSide ? face.inwardY() : face.normalY();
        int ez = exitSide ? face.inwardZ() : face.normalZ();

        double depthFromOpenMouth = exitSide
                ? Math.max(0, clampedMaxDepth - depth)
                : Math.max(0, depth);
        double shiftAlongEject = depthFromOpenMouth > 0.0
                ? Math.max(0.25, depthFromOpenMouth - 0.15)
                : 0.35;

        double spawnShiftX = ex * shiftAlongEject;
        double spawnShiftY = ey * shiftAlongEject;
        double spawnShiftZ = ez * shiftAlongEject;

        // Radial offset perpendicular to the shot axis
        double radX = offset.dx() - (double) depth * face.inwardX();
        double radY = offset.dy() - (double) depth * face.inwardY();
        double radZ = offset.dz() - (double) depth * face.inwardZ();
        double radLen = Math.sqrt(radX * radX + radY * radY + radZ * radZ);

        double radUnitX;
        double radUnitY;
        double radUnitZ;
        if (radLen > 1.0e-6) {
            radUnitX = radX / radLen;
            radUnitY = radY / radLen;
            radUnitZ = radZ / radLen;
        } else {
            double theta = uAngle * Math.PI * 2.0;
            double cos = Math.cos(theta);
            double sin = Math.sin(theta);
            if (ey != 0) {
                radUnitX = cos;
                radUnitY = 0.0;
                radUnitZ = sin;
            } else if (ex != 0) {
                radUnitX = 0.0;
                radUnitY = sin;
                radUnitZ = cos;
            } else {
                radUnitX = cos;
                radUnitY = sin;
                radUnitZ = 0.0;
            }
        }

        double jitter1 = (uOut * 2.0) - 1.0;
        double jitter2 = (uCone * 2.0) - 1.0;

        double vx;
        double vy;
        double vz;
        if (ey == 0) {
            // Vertical wall hit: launch cleanly out of the wall in a forward arc
            double outSpeed = 0.55 + (0.30 * uOut);
            double coneSpeed = 0.16 + (0.20 * uCone);
            vx = ex * outSpeed + radUnitX * coneSpeed + (ex == 0 ? jitter1 * 0.06 : 0.0);
            vz = ez * outSpeed + radUnitZ * coneSpeed + (ez == 0 ? jitter2 * 0.06 : 0.0);
            vy = Math.max(0.12, 0.24 + (0.18 * uOut) + (radUnitY * coneSpeed * 0.65));
        } else if (ey > 0) {
            // Ground/floor hit: upward fountain with outward radial scatter
            double outSpeed = 0.45 + (0.35 * uOut);
            double coneSpeed = 0.24 + (0.26 * uCone);
            vx = radUnitX * coneSpeed + jitter1 * 0.08;
            vy = outSpeed;
            vz = radUnitZ * coneSpeed + jitter2 * 0.08;
        } else {
            // Ceiling hit: spray downward and outward
            double downSpeed = 0.18 + (0.22 * uOut);
            double coneSpeed = 0.22 + (0.22 * uCone);
            vx = radUnitX * coneSpeed + jitter1 * 0.08;
            vy = -downSpeed;
            vz = radUnitZ * coneSpeed + jitter2 * 0.08;
        }

        double scale = Double.isFinite(velocityMultiplier) ? Math.max(0.0, velocityMultiplier) : 1.0;
        vx *= scale;
        vy *= scale;
        vz *= scale;

        if (vy > MAX_VERTICAL_SPEED) {
            vy = MAX_VERTICAL_SPEED;
        } else if (vy < -MAX_DEBRIS_SPEED) {
            vy = -MAX_DEBRIS_SPEED;
        }

        double speedSq = vx * vx + vy * vy + vz * vz;
        if (speedSq > MAX_DEBRIS_SPEED * MAX_DEBRIS_SPEED) {
            double factor = MAX_DEBRIS_SPEED / Math.sqrt(speedSq);
            vx *= factor;
            vy *= factor;
            vz *= factor;
        }

        return new SiegeDebrisMotion(spawnShiftX, spawnShiftY, spawnShiftZ, vx, vy, vz, exitSide);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) {
            return 0.5;
        }
        return Math.max(0.0, Math.min(0.999999, value));
    }
}
