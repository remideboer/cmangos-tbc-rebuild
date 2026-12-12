package org.tbc.world.spell;

import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.profession.CoinFromOre;

/**
 * SPELL_EFFECT_TRANS_DOOR — CMaNGOS EffectTransmitted: GO at caster on the map.
 * Basic Campfire 818 → GO 29784 cooking SPELL_FOCUS.
 */
final class SpellTransmitted {

    private SpellTransmitted() {
    }

    static void place(SpellEngine engine, Unit caster, int goEntry) {
        if (caster == null || goEntry <= 0) {
            return;
        }
        GameObject go = new GameObject();
        go.entry = goEntry;
        go.guid = Guid.HIGH_GAMEOBJECT | (caster.guid & 0xFFFFFFFFL);
        go.mapId = caster.mapId;
        go.relocate(caster.x, caster.y, caster.z, caster.o);
        applyTemplate(engine.wiring().objectMgr(), go, goEntry);
        caster.setLastTransmittedObject(go);
        GameMap map = engine.effectMap;
        if (map != null) {
            map.add(go);
        }
    }

    static void applyTemplate(ObjectMgr mgr, GameObject go, int goEntry) {
        GameObjectTemplate t = mgr != null ? mgr.gameObject(goEntry) : null;
        if (t != null) {
            go.type = t.type;
            go.displayId = t.displayId;
            go.name = t.name;
            go.size = t.size > 0f ? t.size : 1f;
            if (t.type == GameObjectUse.TYPE_SPELL_FOCUS && t.data != null && t.data.length > 1) {
                go.spellFocusId = t.data[0];
                go.spellFocusDist = t.data[1];
            }
            return;
        }
        if (goEntry == SpellProfessionSeed.GO_BASIC_CAMPFIRE) {
            go.type = GameObjectUse.TYPE_SPELL_FOCUS;
            go.name = "Basic Campfire";
            go.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
            go.spellFocusDist = 10;
        }
    }
}
