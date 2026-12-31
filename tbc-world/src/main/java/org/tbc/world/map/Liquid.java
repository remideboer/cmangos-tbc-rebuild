package org.tbc.world.map;

/** Water, lava or slime above a point of the terrain (GridMapLiquidData). {@code kind}: MAP_LIQUID_TYPE flags. */
public record Liquid(int kind, float surface, float ground) {
    private static final int MAGMA = 0x01;
    private static final int DEEP_WATER = 0x10;
    /** Feet this far under the terrain are in a cave, not in the lake above it. */
    private static final float CAVE = 2f;
    private static final float ABOVE_LAVA = 1f;
    /** Deeper than this, nobody stands in it any more. */
    private static final float WADING = LineOfSight.DEFAULT_COLLISION_HEIGHT * 0.75f;

    /** GridMap::getLiquidStatus: false in a cave below. */
    public boolean reaches(float z) {
        return z >= ground - CAVE;
    }

    public boolean covers(float z) {
        return reaches(z) && surface - z > LineOfSight.DEFAULT_COLLISION_HEIGHT;
    }

    /** Player::UpdateTerrainEnvironmentFlags, HIGH_LIQUID: in it, where it is deep enough to swim. */
    public boolean swimmable(float z) {
        return reaches(z) && surface > z && surface - ground > WADING;
    }

    /** In lava, or close above it. */
    public boolean burns(float z) {
        return (kind & MAGMA) != 0 && reaches(z) && surface - z > -ABOVE_LAVA;
    }

    /** Far out at sea, on the water as well as in it. */
    public boolean highSea(float z) {
        return (kind & DEEP_WATER) != 0 && reaches(z);
    }
}
