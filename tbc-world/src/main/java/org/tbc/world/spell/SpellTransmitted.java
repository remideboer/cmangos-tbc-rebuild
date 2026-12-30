package org.tbc.world.spell;

import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.profession.CoinFromOre;
import org.tbc.world.world.Broadcaster;

/**
 * A spell that puts an object in front of the caster, such as a campfire or a portal (effect 50, CMaNGOS
 * Spell::EffectTransmitted).
 */
public final class SpellTransmitted {

    /** CMaNGOS GetClosePoint offset when EffectRadius / range places the GO ahead of the caster. */
    static final float PLACE_AHEAD_YARDS = 2.0f;
    /** gameobject_template 29784 displayId (TBCDB). */
    static final int CAMPFIRE_DISPLAY_ID = 192;

    private SpellTransmitted() {
    }

    public static void place(SpellEngine engine, Unit caster, int goEntry) {
        if (caster == null || goEntry <= 0) {
            return;
        }
        float fx = caster.x + (float) Math.cos(caster.o) * PLACE_AHEAD_YARDS;
        float fy = caster.y + (float) Math.sin(caster.o) * PLACE_AHEAD_YARDS;
        place(engine, caster, goEntry, fx, fy, caster.z);
    }

    static GameObject place(SpellEngine engine, Unit caster, int goEntry, float x, float y, float z) {
        GameObject go = new GameObject();
        go.entry = goEntry;
        go.guid = engine.rules.objects.nextGuid();
        go.setGuid(UpdateFields.OBJECT_FIELD_CREATED_BY, caster.guid);
        go.mapId = caster.mapId;
        go.faction = caster instanceof Player ? 0 : caster.faction;
        go.relocate(x, y, z, caster.o);
        applyTemplate(engine.wiring().objectMgr(), go, goEntry);
        caster.setLastTransmittedObject(go);
        GameMap map = engine.effectMap;
        if (map != null) {
            map.add(go);
            announce(map, caster, go);
        }
        return go;
    }

    /** Map::Add visibility — standing casters never get NearbyReveal until they move. */
    private static void announce(GameMap map, Unit caster, GameObject go) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createGameObject(go));
        if (caster instanceof Player self && self.session != null) {
            self.session.markSeen(go.guid);
        }
        for (Player pl : map.nearbyPlayers(caster, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                pl.session.markSeen(go.guid);
            }
        }
        Broadcaster.nearbyAndSelf(map, caster, GameMap.VISIBILITY, pkt.opcode(), pkt.payload());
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
            if (t.type == GameObjectUse.TYPE_CHEST) {
                GameObject chest = mgr.spawnGameObject(new Spawn(0, goEntry, 0, 0f, 0f, 0f, 0f));
                go.lootId = chest.lootId;
                go.restockMs = chest.restockMs;
                go.consumable = chest.consumable;
                go.minOpens = chest.minOpens;
                go.maxOpens = chest.maxOpens;
                go.respawnDelayMs = Integer.MAX_VALUE;
            }
            return;
        }
        if (goEntry == SpellProfessionSeed.GO_BASIC_CAMPFIRE) {
            go.type = GameObjectUse.TYPE_SPELL_FOCUS;
            go.displayId = CAMPFIRE_DISPLAY_ID;
            go.name = "Basic Campfire";
            go.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
            go.spellFocusDist = 10;
        }
    }
}
