package org.tbc.world.spell;

import org.tbc.world.content.Content;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.util.function.BiConsumer;

/** CMaNGOS GameObjectFocusCheck — SPELL_FOCUS (type 8) within data1 radius. */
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
        if (p == null || map == null || focusId <= 0) {
            return false;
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
                return true;
            }
        }
        return false;
    }
}
