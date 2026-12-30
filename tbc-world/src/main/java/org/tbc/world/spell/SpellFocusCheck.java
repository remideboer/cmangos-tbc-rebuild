package org.tbc.world.spell;

import org.tbc.world.content.Content;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.function.BiConsumer;

/**
 * Whether a spell that needs a forge, a fire or an altar has one near enough (CMaNGOS GameObjectFocusCheck; objects of
 * type 8).
 */
final class SpellFocusCheck {

    private SpellFocusCheck() {
    }

    /** @return true when cast must abort (missing required focus). */
    static boolean refuse(Player p, GameMap map, int focusId, int spellId, int castCount,
            BiConsumer<Integer, byte[]> send) {
        if (focusId <= 0) {
            return false;
        }
        if (nearby(p, map, focusId)) {
            return false;
        }
        SpellCastFail.send(send, spellId, SpellEngine.SPELL_FAILED_REQUIRES_SPELL_FOCUS, castCount, focusId);
        return true;
    }

    static boolean nearby(Player p, GameMap map, int focusId) {
        return nearest(p, map, focusId) != null;
    }

    /** The object that {@code focusId} asks for, null when none is in reach. */
    static GameObject nearest(Unit p, GameMap map, int focusId) {
        if (p == null || map == null || focusId <= 0) {
            return null;
        }
        for (GameObject go : map.gameObjects.values()) {
            if (go.type != GameObjectUse.TYPE_SPELL_FOCUS) {
                continue;
            }
            if (go.spellFocusId != focusId) {
                continue;
            }
            double reach = go.spellFocusDist > 0 ? go.spellFocusDist : Content.INTERACT_RANGE;
            if (p.distance2d(go) <= reach) {
                return go;
            }
        }
        return null;
    }
}
