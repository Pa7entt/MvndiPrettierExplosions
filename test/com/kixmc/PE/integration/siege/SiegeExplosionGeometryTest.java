package com.kixmc.PE.integration.siege;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SiegeExplosionGeometryTest {

    @Test
    void cannonballMatchesMvndiSiegeConfigCountsAndDirections() {
        SiegeExplosionSpec spec = new SiegeExplosionSpec(
                SiegeProjectileType.CANNONBALL, 1, 8, false, 4.0, 512
        );

        for (HitFace face : HitFace.values()) {
            List<BlockOffset> offsets = SiegeExplosionGeometry.computeCandidateOffsets(face, spec);
            // depth 0: 5 blocks (r=1), depth 1: 5 blocks (r=1), depths 2..7: 1 block each (r=0.3) -> 16
            assertEquals(16, offsets.size(), "Unexpected count for face " + face);
            assertEquals(offsets.size(), Set.copyOf(offsets).size(), "Duplicate offsets for face " + face);
            assertTrue(offsets.contains(new BlockOffset(0, 0, 0)));
            // Deepest point must sit 7 blocks inward from hitBlock
            assertTrue(offsets.contains(new BlockOffset(
                    7 * face.inwardX(),
                    7 * face.inwardY(),
                    7 * face.inwardZ()
            )));
        }
    }

    @Test
    void shipCannonballAppliesFourTimesMultiplier() {
        SiegeExplosionSpec spec = new SiegeExplosionSpec(
                SiegeProjectileType.CANNONBALL, 1, 8, true, 4.0, 512
        );

        assertEquals(4, spec.effectiveRadius());
        assertEquals(32, spec.effectivePenetration());

        List<BlockOffset> offsets = SiegeExplosionGeometry.computeCandidateOffsets(HitFace.NORTH, spec);
        // disk(r=4) = 49 blocks for depth 0 and depth 1, plus 1 block each for depths 2..31 -> 128
        assertEquals(128, offsets.size());
        assertEquals(128, new HashSet<>(offsets).size());
        // NORTH inward is +Z
        assertTrue(offsets.contains(new BlockOffset(0, 0, 31)));
        assertTrue(offsets.contains(new BlockOffset(4, 0, 0)));
        assertFalse(offsets.contains(new BlockOffset(4, 0, 2)));
    }

    @Test
    void boulderMatchesTrebuchetSliceDecay() {
        SiegeExplosionSpec spec = new SiegeExplosionSpec(
                SiegeProjectileType.BOULDER, 6, 4, false, 4.0, 512
        );

        List<BlockOffset> offsets = SiegeExplosionGeometry.computeCandidateOffsets(HitFace.UP, spec);
        // depth 0: disk(r=6) = 113 blocks; depths 1..3: disk(r=2) = 13 * 3 = 39 blocks -> 152
        assertEquals(152, offsets.size());
        assertEquals(152, new HashSet<>(offsets).size());
        // UP inward is -Y
        assertTrue(offsets.contains(new BlockOffset(6, 0, 0)));
        assertTrue(offsets.contains(new BlockOffset(2, -1, 0)));
        assertFalse(offsets.contains(new BlockOffset(3, -1, 0)));
    }

    @Test
    void shipBoulderFourTimesMultiplierIsUncappedWhenBoundIsHighAndCappedAtDefault512() {
        SiegeExplosionSpec uncapped = new SiegeExplosionSpec(
                SiegeProjectileType.BOULDER, 6, 4, true, 4.0, 10_000
        );
        assertEquals(24, uncapped.effectiveRadius());
        assertEquals(16, uncapped.effectivePenetration());

        List<BlockOffset> allOffsets = SiegeExplosionGeometry.computeCandidateOffsets(HitFace.SOUTH, uncapped);
        // disk(r=24) = 1793; depths 1..15 disk(r=2) = 15 * 13 = 195 -> 1988
        assertEquals(1988, allOffsets.size());
        assertEquals(1988, new HashSet<>(allOffsets).size());

        SiegeExplosionSpec capped = new SiegeExplosionSpec(
                SiegeProjectileType.BOULDER, 6, 4, true, 4.0, 512
        );
        List<BlockOffset> cappedOffsets = SiegeExplosionGeometry.computeCandidateOffsets(HitFace.SOUTH, capped);
        assertEquals(512, cappedOffsets.size());
        assertEquals(new BlockOffset(0, 0, 0), cappedOffsets.get(0));
        // Capped results are ordered non-decreasing by distance squared from the hit block
        for (int i = 1; i < cappedOffsets.size(); i++) {
            assertTrue(cappedOffsets.get(i - 1).distanceSquared() <= cappedOffsets.get(i).distanceSquared());
        }
    }

    @Test
    void stonesMatchesCatapultConfigBothLandAndShip() {
        SiegeExplosionSpec land = new SiegeExplosionSpec(
                SiegeProjectileType.STONES, 1, 1, false, 4.0, 512
        );
        assertEquals(5, SiegeExplosionGeometry.computeCandidateOffsets(HitFace.EAST, land).size());

        SiegeExplosionSpec ship = new SiegeExplosionSpec(
                SiegeProjectileType.STONES, 1, 1, true, 4.0, 512
        );
        // depth 0: 49, depth 1: 49, depths 2..3: 1 each -> 100
        assertEquals(100, SiegeExplosionGeometry.computeCandidateOffsets(HitFace.WEST, ship).size());
    }

    @Test
    void edgeCasesAndTagParsing() {
        SiegeExplosionSpec zeroRadius = new SiegeExplosionSpec(
                SiegeProjectileType.CANNONBALL, 0, 8, false, 4.0, 512
        );
        assertEquals(List.of(new BlockOffset(0, 0, 0)),
                SiegeExplosionGeometry.computeCandidateOffsets(HitFace.DOWN, zeroRadius));

        SiegeExplosionSpec zeroMax = new SiegeExplosionSpec(
                SiegeProjectileType.CANNONBALL, 1, 8, false, 4.0, 0
        );
        assertTrue(SiegeExplosionGeometry.computeCandidateOffsets(HitFace.DOWN, zeroMax).isEmpty());
        assertTrue(SiegeExplosionGeometry.computeCandidateOffsets(null, zeroRadius).isEmpty());

        assertEquals(SiegeProjectileType.CANNONBALL, SiegeProjectileType.fromTag("CannonBall"));
        assertEquals(SiegeProjectileType.BOULDER, SiegeProjectileType.fromTag("boulder"));
        assertEquals(SiegeProjectileType.STONES, SiegeProjectileType.fromTag("stones"));
        assertNull(SiegeProjectileType.fromTag("canister"));
        assertNull(SiegeProjectileType.fromTag("greekfire"));
        assertNull(SiegeProjectileType.fromTag("ballista"));
        assertNull(HitFace.fromName("SELF"));
    }
}
