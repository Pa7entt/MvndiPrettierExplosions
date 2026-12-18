package com.kixmc.PE.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RubblePolicyTest {

    @Test
    void clampsInvalidAndOutOfRangePercentages() {
        assertEquals(0.0, RubblePolicy.clampPercentage(-15.0));
        assertEquals(100.0, RubblePolicy.clampPercentage(140.0));
        assertEquals(60.0, RubblePolicy.clampPercentage(60.0));
        assertEquals(RubblePolicy.DEFAULT_REMAIN_PERCENTAGE, RubblePolicy.clampPercentage(Double.NaN));
        assertEquals(RubblePolicy.DEFAULT_REMAIN_PERCENTAGE, RubblePolicy.clampPercentage(Double.POSITIVE_INFINITY));
    }

    @Test
    void zeroAndHundredBehaveDeterministically() {
        assertFalse(RubblePolicy.shouldRemainAsBlock(0.0, 0.0));
        assertFalse(RubblePolicy.shouldRemainAsBlock(0.0, 0.99));
        assertTrue(RubblePolicy.shouldRemainAsBlock(100.0, 0.0));
        assertTrue(RubblePolicy.shouldRemainAsBlock(100.0, 0.999));
    }

    @Test
    void sixtyPercentThresholdMatchesExpectedSplit() {
        assertTrue(RubblePolicy.shouldRemainAsBlock(60.0, 0.0));
        assertTrue(RubblePolicy.shouldRemainAsBlock(60.0, 0.599));
        assertFalse(RubblePolicy.shouldRemainAsBlock(60.0, 0.60));
        assertFalse(RubblePolicy.shouldRemainAsBlock(60.0, 0.95));
    }
}
