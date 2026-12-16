package com.kixmc.PE.integration.siege;

/**
 * Pure-Java representation of the six cardinal block faces used by MvndiSiege's slice geometry.
 */
public enum HitFace {
    NORTH(0, 0, -1),
    SOUTH(0, 0, 1),
    EAST(1, 0, 0),
    WEST(-1, 0, 0),
    UP(0, 1, 0),
    DOWN(0, -1, 0);

    private final int normalX;
    private final int normalY;
    private final int normalZ;

    HitFace(int normalX, int normalY, int normalZ) {
        this.normalX = normalX;
        this.normalY = normalY;
        this.normalZ = normalZ;
    }

    public int normalX() {
        return normalX;
    }

    public int normalY() {
        return normalY;
    }

    public int normalZ() {
        return normalZ;
    }

    public int inwardX() {
        return -normalX;
    }

    public int inwardY() {
        return -normalY;
    }

    public int inwardZ() {
        return -normalZ;
    }

    public static HitFace fromName(String name) {
        if (name == null) {
            return null;
        }
        return switch (name.toUpperCase()) {
            case "NORTH" -> NORTH;
            case "SOUTH" -> SOUTH;
            case "EAST" -> EAST;
            case "WEST" -> WEST;
            case "UP" -> UP;
            case "DOWN" -> DOWN;
            default -> null;
        };
    }
}
