package org.tbc.world.spell;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.profession.CoinFromOre;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellFocusCheckTest {

    @Test
    void nearbyWhenNullOrBadFocusShouldBeFalse() {
        assertFalse(SpellFocusCheck.nearby(null, new GameMap(0, 0), 4));
        assertFalse(SpellFocusCheck.nearby(new Player(), null, 4));
        assertFalse(SpellFocusCheck.nearby(new Player(), new GameMap(0, 0), 0));
    }

    @Test
    void nearbyWhenWrongTypeOrFocusOrRangeShouldBeFalse() {
        Player p = new Player();
        p.relocate(0f, 0f, 0f, 0f);
        GameMap map = new GameMap(0, 0);
        map.add(p);
        GameObject chest = go(1, 3, 4, 10, 0f, 0f);
        chest.type = 3;
        map.add(chest);
        assertFalse(SpellFocusCheck.nearby(p, map, 4));
        map.gameObjects.clear();
        map.add(go(2, GameObjectUse.TYPE_SPELL_FOCUS, 3, 10, 0f, 0f));
        assertFalse(SpellFocusCheck.nearby(p, map, 4));
        map.gameObjects.clear();
        map.add(go(3, GameObjectUse.TYPE_SPELL_FOCUS, 4, 5, 100f, 0f));
        assertFalse(SpellFocusCheck.nearby(p, map, 4));
    }

    @Test
    void nearbyWhenCookingFocusInRangeShouldBeTrue() {
        Player p = new Player();
        p.relocate(0f, 0f, 0f, 0f);
        GameMap map = new GameMap(0, 0);
        map.add(go(4, GameObjectUse.TYPE_SPELL_FOCUS, CoinFromOre.SPELL_FOCUS_COOKING, 0, 1f, 1f));
        assertTrue(SpellFocusCheck.nearby(p, map, CoinFromOre.SPELL_FOCUS_COOKING));
    }

    private static GameObject go(long low, int type, int focus, int dist, float x, float y) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | low;
        go.type = type;
        go.spellFocusId = focus;
        go.spellFocusDist = dist;
        go.relocate(x, y, 0f, 0f);
        return go;
    }
}
