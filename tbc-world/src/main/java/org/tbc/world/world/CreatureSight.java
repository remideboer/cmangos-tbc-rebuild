package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Shows nearby players what becomes of a creature: its health, that its corpse can be looted, that the corpse is gone,
 * and that it is back.
 *
 * <p>Changes when: the client has to be told something else about the life and death of a creature.
 * <p>Works with: {@link CreatureLifecycle} (says when), {@link CorpseLoot} (which player sees the corpse sparkle),
 * {@code WorldSession} (what its client has seen), {@link Broadcaster} (reaches whoever is near).
 */
public final class CreatureSight {
    private CreatureSight() {
    }

    /** Loot::ForceLootAnimationClientUpdate — UNIT_DYNAMIC_FLAGS only, per viewer. */
    public static void lootable(World world, Creature c, int instanceId) {
        GameMap m = world.map(c.mapId, instanceId);
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session == null) {
                continue;
            }
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(c,
                    i -> i == UpdateFields.UNIT_DYNAMIC_FLAGS ? CorpseLoot.dynamicFlagsFor(c, pl) : c.values[i],
                    UpdateFields.UNIT_DYNAMIC_FLAGS));
            pl.session.send(upd.opcode(), upd.payload());
        }
    }

    static void health(GameMap m, Creature c) {
        var hp = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_HEALTH));
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, hp.opcode(), hp.payload());
    }

    /** Creature::RemoveCorpse client path — SMSG_DESTROY_OBJECT and drop from seen. */
    static void gone(World world, GameMap m, Creature c) {
        WowBuffer d = new WowBuffer(8);
        d.putU64(c.guid);
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                pl.session.destroyObject(c.guid, d.array());
            }
        }
        Allies.left(world, m, c);
    }

    /** After respawn from DEAD — CREATE_OBJECT for nearby (was destroyed on corpse expire). */
    static void back(World world, GameMap m, Creature c) {
        int t = (int) world.nowMs();
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                pl.session.revealCreature(c, t);
            }
        }
    }
}
