package org.tbc.world.map;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.FactorySelector;
import org.tbc.world.combat.Factions;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Engagement uses the same ray as a ground step, plus a floor between two heights.
 * A slope and a missing vmap stay open.
 */
class LineOfSightEngageTest {
    @Test
    void canEngageWhenFloorBetweenHeightsShouldBeFalse() {
        LineOfSight los = openRay(90f);
        assertFalse(los.canEngage(0, 0f, 0f, 100f, 1f, 0f, 88f));
    }

    @Test
    void canEngageWhenSlopeWithinStepShouldBeTrue() {
        LineOfSight los = openRay(50f);
        assertTrue(los.canEngage(0, 0f, 0f, 10f, 3f, 0f, 12f));
    }

    @Test
    void canEngageWhenHeightMissingShouldBeTrue() {
        LineOfSight los = openRay(Terrain.INVALID);
        assertTrue(los.canEngage(0, 0f, 0f, 100f, 1f, 0f, 88f));
    }

    @Test
    void canEngageWhenMoveRayHitsWallShouldBeFalse() {
        LineOfSight los = LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> ignoreM2,
                (map, x, y, z, dist) -> Terrain.INVALID);
        assertFalse(los.canEngage(0, 0f, 0f, 10f, 4f, 0f, 10f));
        LineOfSight open = openRay(Terrain.INVALID);
        assertTrue(open.canEngage(0, 0f, 0f, 10f, 4f, 0f, 10f));
    }

    @Test
    void updateOocWhenFloorOrWallBlocksShouldNotEngage() {
        Factions factions = Factions.seeded();
        Creature mob = kobold();
        Player player = playerAt(0f, 0f, 88f);
        mob.relocate(1f, 0f, 100f, 0f);
        List<Unit> engaged = new ArrayList<>();
        mob.ai.updateOoc(mob, List.of(player), List.of(), factions,
                LineOfSight.probe((map, x1, y1, z1, x2, y2, z2, ignoreM2) -> true,
                        (map, x, y, z, dist) -> 94f)::canEngage,
                engaged::add);
        assertTrue(engaged.isEmpty(), "cave floor between them");

        mob.relocate(0f, 0f, 10f, 0f);
        player.relocate(2f, 0f, 10f, 0f);
        mob.ai.updateOoc(mob, List.of(player), List.of(), factions,
                LineOfSight.probe((map, x1, y1, z1, x2, y2, z2, ignoreM2) -> ignoreM2,
                        (map, x, y, z, dist) -> Terrain.INVALID)::canEngage,
                engaged::add);
        assertTrue(engaged.isEmpty(), "doodad wall blocks the step ray");

        mob.ai.updateOoc(mob, List.of(player), List.of(), factions,
                openRay(Terrain.INVALID)::canEngage, engaged::add);
        assertEquals(1, engaged.size());
        assertEquals(player, engaged.get(0));
    }

    private static LineOfSight openRay(float height) {
        return LineOfSight.probe(
                (map, x1, y1, z1, x2, y2, z2, ignoreM2) -> true,
                (map, x, y, z, dist) -> height);
    }

    private static Creature kobold() {
        Creature c = new Creature();
        c.guid = 2;
        c.mapId = 0;
        c.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        FactorySelector.selectAI(c, null);
        c.faction = 7;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 7);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        c.setHealth(40);
        return c;
    }

    private static Player playerAt(float x, float y, float z) {
        Player p = new Player();
        p.guid = 1;
        p.mapId = 0;
        p.level = 1;
        p.faction = 1;
        p.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 1);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(x, y, z, 0f);
        return p;
    }
}
