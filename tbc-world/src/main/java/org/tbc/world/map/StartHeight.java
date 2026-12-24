package org.tbc.world.map;

/** The floor in front of an npc, for a character that is put there. */
public final class StartHeight {
    private StartHeight() {
    }

    /**
     * On a slope the npc can stand lower than the place in front of it. A search from the height of the npc then starts
     * under the terrain and finds a mine or cellar, or nothing. So an npc on the surface gets a search from the surface;
     * one that stands under the terrain itself is in a cave.
     */
    public static float of(SurfaceQuery surfaces, Terrain.Height terrain, int map, float npcX, float npcY, float npcZ,
                           float x, float y) {
        boolean cave = npcZ < terrain.at(map, npcX, npcY, Terrain.INVALID) - LineOfSight.FLOOR_STEP_YARDS;
        float hint = cave ? npcZ : Math.max(npcZ, terrain.at(map, x, y, Terrain.INVALID));
        return SurfaceQuery.resolveOrHint(surfaces.query(map, x, y, hint, CreatureGrounding.INHABIT_GROUND), hint);
    }
}
