package com.kixmc.PE.integration.siege;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SiegeDebrisPhysicsTest {

    @Test
    void blindWallHitAlwaysEjectsBlocksOutwardFromStruckFace() {
        HitFace[] wallFaces = {HitFace.NORTH, HitFace.SOUTH, HitFace.EAST, HitFace.WEST};
        for (HitFace face : wallFaces) {
            for (int depth = 0; depth <= 7; depth++) {
                BlockOffset offset = new BlockOffset(
                        depth * face.inwardX(),
                        depth == 0 ? 1 : 0,
                        depth * face.inwardZ()
                );
                SiegeDebrisMotion motion = SiegeDebrisPhysics.computeMotion(
                        face, offset, 7, false, 1.25, 0.4, 0.6, 0.25
                );

                assertFalse(motion.exitSide(), "Blind crater should eject out of struck face " + face);

                double outwardVelDot = motion.velX() * face.normalX()
                        + motion.velY() * face.normalY()
                        + motion.velZ() * face.normalZ();
                assertTrue(outwardVelDot > 0.5,
                        "Expected strong outward velocity for " + face + " at depth " + depth + ", got " + outwardVelDot);
                assertTrue(motion.velY() > 0.1,
                        "Expected positive upward arc for wall debris at depth " + depth + ", got " + motion.velY());

                // Deep tunnel blocks must be shifted near the open crater mouth rather than trapped inside
                double shiftedDepth = (offset.dx() + motion.spawnShiftX()) * face.inwardX()
                        + (offset.dy() + motion.spawnShiftY()) * face.inwardY()
                        + (offset.dz() + motion.spawnShiftZ()) * face.inwardZ();
                assertTrue(shiftedDepth <= 0.2,
                        "Debris spawned too deep inside wall (" + shiftedDepth + ") for face " + face);
            }
        }
    }

    @Test
    void breachedThinWallSplitsFrontSpallAndBackExitDebris() {
        // NORTH wall 4 blocks thick (depths 0..3) breached cleanly through
        BlockOffset frontBlock = new BlockOffset(0, 0, 1); // depth 1
        BlockOffset backBlock = new BlockOffset(0, 0, 3);  // depth 3

        SiegeDebrisMotion frontMotion = SiegeDebrisPhysics.computeMotion(
                HitFace.NORTH, frontBlock, 3, true, 1.25, 0.5, 0.5, 0.5
        );
        assertFalse(frontMotion.exitSide());
        assertTrue(frontMotion.velZ() < -0.5, "Front spall should fly North (-Z), got " + frontMotion.velZ());

        SiegeDebrisMotion backMotion = SiegeDebrisPhysics.computeMotion(
                HitFace.NORTH, backBlock, 3, true, 1.25, 0.5, 0.5, 0.5
        );
        assertTrue(backMotion.exitSide());
        assertTrue(backMotion.velZ() > 0.5, "Exit debris should blast South (+Z) out the back, got " + backMotion.velZ());
    }

    @Test
    void groundAndCeilingImpactsEjectTowardOpenAir() {
        SiegeDebrisMotion ground = SiegeDebrisPhysics.computeMotion(
                HitFace.UP, new BlockOffset(2, -1, -1), 3, false, 1.25, 0.5, 0.5, 0.5
        );
        assertTrue(ground.velY() > 0.5, "Ground impact must launch upward, got " + ground.velY());
        assertTrue(ground.velX() > 0.0 && ground.velZ() < 0.0, "Ground radial spray should fan outward");

        SiegeDebrisMotion ceiling = SiegeDebrisPhysics.computeMotion(
                HitFace.DOWN, new BlockOffset(1, 1, 0), 2, false, 1.25, 0.5, 0.5, 0.5
        );
        assertTrue(ceiling.velY() < -0.1, "Ceiling impact must drop downward, got " + ceiling.velY());
    }

    @Test
    void extremeVelocityMultiplierIsSafelyClamped() {
        SiegeDebrisMotion motion = SiegeDebrisPhysics.computeMotion(
                HitFace.EAST, new BlockOffset(-4, 1, 1), 7, false, 100.0, 0.9, 0.9, 0.9
        );
        double speed = Math.sqrt(
                motion.velX() * motion.velX()
                        + motion.velY() * motion.velY()
                        + motion.velZ() * motion.velZ()
        );
        assertTrue(speed <= SiegeDebrisPhysics.MAX_DEBRIS_SPEED + 1.0e-6);
        assertTrue(motion.velY() <= SiegeDebrisPhysics.MAX_VERTICAL_SPEED + 1.0e-6);
    }
}
