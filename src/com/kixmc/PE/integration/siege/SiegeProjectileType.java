package com.kixmc.PE.integration.siege;

/**
 * MvndiSiege projectile types whose impact algorithm breaks blocks directly without firing Bukkit explosion events.
 */
public enum SiegeProjectileType {
    CANNONBALL("cannonball", 1, 8, false),
    BOULDER("boulder", 6, 4, true),
    STONES("stones", 1, 1, false);

    private final String tag;
    private final int defaultRadius;
    private final int defaultPenetration;
    private final boolean trebuchetSliceDecay;

    SiegeProjectileType(String tag, int defaultRadius, int defaultPenetration, boolean trebuchetSliceDecay) {
        this.tag = tag;
        this.defaultRadius = defaultRadius;
        this.defaultPenetration = defaultPenetration;
        this.trebuchetSliceDecay = trebuchetSliceDecay;
    }

    public String getTag() {
        return tag;
    }

    public int getDefaultRadius() {
        return defaultRadius;
    }

    public int getDefaultPenetration() {
        return defaultPenetration;
    }

    public boolean isTrebuchetSliceDecay() {
        return trebuchetSliceDecay;
    }

    public static SiegeProjectileType fromTag(String rawTag) {
        if (rawTag == null) {
            return null;
        }
        for (SiegeProjectileType type : values()) {
            if (type.tag.equalsIgnoreCase(rawTag)) {
                return type;
            }
        }
        return null;
    }
}
