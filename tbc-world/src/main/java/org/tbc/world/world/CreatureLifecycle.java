package org.tbc.world.world;

import org.tbc.world.combat.Combat;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;

import java.util.function.BiConsumer;

/**
 * Dead-creature branch of CMaNGOS {@code Map::Update}: corpse expiry then respawn.
 * Alive simulation stays in {@link World}.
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
        if (c.alive()) {
            return false;
        }
        if (!c.corpseRemoved && c.corpseExpireAtMs > 0 && nowMs >= c.corpseExpireAtMs) {
            combat.removeCorpse(c);
            destroyObject.accept(m, c);
        }
        if (c.respawnAtMs > 0 && nowMs >= c.respawnAtMs
                && org.tbc.world.content.SpawnGroupRotation.respawnHere(m, c, objectMgr.spawnGroups, nowMs)) {
            boolean wasRemoved = c.corpseRemoved;
            combat.respawn(c);
            org.tbc.world.content.CreatureTemplateFields.reapplyOnRespawn(objectMgr, c);
            objectMgr.fireEventAiSpawned(c);
            if (wasRemoved) {
                createObject.accept(m, c);
            } else {
                broadcastHealth.accept(m, c);
            }
        }
        return true;
    }
}
