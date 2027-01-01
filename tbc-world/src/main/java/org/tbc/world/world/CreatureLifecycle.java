package org.tbc.world.world;

import org.tbc.world.ai.NpcEvents;
import org.tbc.world.combat.Combat;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.script.ScriptRegistry;

import java.util.function.BiConsumer;

/**
 * Dead-creature branch of CMaNGOS {@code Map::Update}: corpse expiry then respawn.
 * Alive simulation stays in {@link World}.
 *
 * <p>Changes when: the steps between the death of a creature and its return change.
 * <p>Works with: {@link Combat} (takes the corpse away and heals the creature), {@link GameMap} (has to know that it is
 * at its spawn again), {@link Allies} and {@code SpawnGroupRotation} (may hold it back or send another),
 * {@code CreatureSight} (shows it).
 */
public final class CreatureLifecycle {
    private CreatureLifecycle() {}

    /**
     * @return {@code true} when the creature is dead (caller should {@code continue} the tick loop)
     */
    public static boolean tickDead(GameMap m, Creature c, long nowMs, Combat combat, ObjectMgr objectMgr,
                                   BiConsumer<GameMap, Creature> destroyObject,
                                   BiConsumer<GameMap, Creature> createObject,
                                   BiConsumer<GameMap, Creature> broadcastHealth) {
        return tickDead(m, c, nowMs, combat, objectMgr, null, destroyObject, createObject, broadcastHealth);
    }

    /** {@code scripts} feeds the AI of a creature rebuilt with a new entry on respawn (id-0 rows). */
    public static boolean tickDead(GameMap m, Creature c, long nowMs, Combat combat, ObjectMgr objectMgr,
                                   ScriptRegistry scripts,
                                   BiConsumer<GameMap, Creature> destroyObject,
                                   BiConsumer<GameMap, Creature> createObject,
                                   BiConsumer<GameMap, Creature> broadcastHealth) {
        if (c.alive()) {
            return false;
        }
        Fleeing.dead(m, c);
        if (c.shared != null) {
            c.shared.finishRolls(nowMs);
        }
        if (!c.corpseRemoved && c.corpseExpireAtMs > 0 && nowMs >= c.corpseExpireAtMs) {
            if (c.shared != null) {
                c.shared.gone();
            }
            float x = c.x;
            float y = c.y;
            combat.removeCorpse(c);
            m.reindex(c, x, y);
            destroyObject.accept(m, c);
        }
        if (c.respawnAtMs > 0 && nowMs >= c.respawnAtMs && Allies.maySpawn(objectMgr.spawnGroups.links, m, c, nowMs)
                && org.tbc.world.content.SpawnGroupRotation.respawnHere(m, c, objectMgr.spawnGroups, nowMs)) {
            boolean wasRemoved = c.corpseRemoved;
            if (wasRemoved) {
                Creature fresh = org.tbc.world.content.CreatureRespawnEntry.reroll(m, c, objectMgr, scripts);
                if (fresh != c) {
                    createObject.accept(m, fresh);
                    return true;
                }
            }
            float x = c.x;
            float y = c.y;
            combat.respawn(c);
            m.reindex(c, x, y);
            objectMgr.changeEntry(c, c.spawnEntry, scripts);
            c.gossipMenu = 0;
            c.helpCall = null;
            org.tbc.world.content.CreatureTemplateFields.reapplyOnRespawn(objectMgr, c);
            objectMgr.models.addons.pose(c);
            c.addonRenew = c.addon != null || !c.spawnCasts.isEmpty();
            objectMgr.fireEventAiSpawned(c);
            NpcEvents.respawned(c);
            if (wasRemoved) {
                createObject.accept(m, c);
            } else {
                broadcastHealth.accept(m, c);
            }
        }
        return true;
    }
}
