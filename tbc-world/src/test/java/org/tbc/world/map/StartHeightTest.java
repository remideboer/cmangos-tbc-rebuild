package org.tbc.world.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL35-077: the npc is at x 0, the character starts at x 28. */
class StartHeightTest {
    private static final float NPC_Z = 53f;

    @Test
    void onASlopeTheCharacterStandsOnTheTerrainAndNotOnTheMineBelow() {
        Terrain.Height hill = (map, x, y, hint) -> x < 1 ? NPC_Z : 64.9f;
        assertEquals(64.9f, start(hill, (map, x, y, z, search) -> 53.5f), 0.01f);
    }

    @Test
    void onASlopeWithoutAnythingBelowItIsTheTerrainToo() {
        Terrain.Height hill = (map, x, y, hint) -> x < 1 ? NPC_Z : 64.9f;
        assertEquals(64.9f, start(hill, (map, x, y, z, search) -> Terrain.INVALID), 0.01f);
    }

    @Test
    void inABuildingItIsTheFloorOfTheBuilding() {
        Terrain.Height plain = (map, x, y, hint) -> 40f;
        assertEquals(52.8f, start(plain, (map, x, y, z, search) -> 52.8f), 0.01f);
    }

    @Test
    void inACaveItIsTheFloorOfTheCave() {
        Terrain.Height hill = (map, x, y, hint) -> x < 1 ? 80f : 90f;
        assertEquals(54f, start(hill, (map, x, y, z, search) -> 54f), 0.01f);
    }

    @Test
    void withoutMapDataItIsTheHeightOfTheNpc() {
        assertEquals(NPC_Z, StartHeight.of(SurfaceQuery.fromHeight(Terrain.NONE), Terrain.NONE, 0, 0f, 0f, NPC_Z, 28f, 0f), 0.01f);
    }

    private static float start(Terrain.Height terrain, SurfaceQuery.VmapHeight floors) {
        return StartHeight.of(SurfaceQuery.combineHeights(terrain, floors), terrain, 0, 0f, 0f, NPC_Z, 28f, 0f);
    }
}
