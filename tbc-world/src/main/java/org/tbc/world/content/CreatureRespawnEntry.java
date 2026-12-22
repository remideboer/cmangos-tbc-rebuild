package org.tbc.world.content;

import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.script.ScriptRegistry;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Creature::ResetEntry(respawn): a creature row with id = 0 rolls its entry again on every respawn
 * (creature_spawn_entry, or the spawn group's entries). A new entry rebuilds the creature from the spawn row
 * (template, display, equipment, AI, EventAI) under the same guid; the same entry respawns in place.
 */
public final class CreatureRespawnEntry {
    static IntUnaryOperator rnd = CreatureDisplayPicker.RANDOM;

    private CreatureRespawnEntry() {
    }

    /** @return {@code c} when it respawns as is, else the rebuilt creature that replaced it on {@code map}. */
    public static Creature reroll(GameMap map, Creature c, ObjectMgr m, ScriptRegistry scripts) {
        if (map == null || c == null || m == null || c.pet || c.temporarySummon) {
            return c;
        }
        Spawn row = m.spawnGroups.randomCreatureRow(c.spawnId);
        if (row == null) {
            return c;
        }
        Map<Integer, Integer> up = new HashMap<>();
        SpawnGroups.Group g = m.spawnGroups.creatureGroup(c.spawnId);
        if (g != null) {
            for (int guid : g.guids) {
                Creature o = map.creatures.get(org.tbc.world.entity.Guid.HIGH_CREATURE | (guid & 0xFFFFFFFFL));
                if (o != null && o != c && (o.alive() || o.respawnAtMs > 0)) {
                    up.merge(o.entry, 1, Integer::sum);
                }
            }
        }
        int entry = m.spawnGroups.rollCreatureEntry(c.spawnId, up, rnd);
        if (entry == 0 || entry == c.entry || m.creature(entry) == null) {
            return c;
        }
        Creature fresh = m.spawnCreature(row.withEntry(entry), scripts);
        map.remove(c);
        map.add(fresh);
        return fresh;
    }
}
