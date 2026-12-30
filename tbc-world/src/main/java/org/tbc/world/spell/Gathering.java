package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.util.function.BiConsumer;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Chests, herbs and veins: what opens, what is in it and when it comes back.
 *
 * <p>Changes when: something opens, fills or comes back in another way. The kinds of locks are in {@link Locks}.
 * <p>Works with: {@code InteractionHandler} and {@code CombatHandler} (a player who uses or opens it), {@link Locks}
 * (whether it opens), {@code CreatureTickService} (brings it back in time), {@link GameObjectUse} (types and states).
 */
public final class Gathering {
    /** loot.md client type for gather and skin windows. */
    public static final int LOOT_CLIENT_GATHER = 2;
    /** GameObject::SetChestDespawn. */
    private static final long ABANDONED_MS = 300_000;

    private Gathering() {}

    /**
     * What Lock.dbc does not say about a chest, a herb or a vein: it must be up and hold something for this player.
     *
     * @return true when the cast ends here
     */
    public static boolean refuses(World world, Player p, GameMap map, int spellId, int castCount,
                                  SpellCastTargets targets, BiConsumer<Integer, byte[]> send) {
        SpellEngine.SpellInfo sp = world.spells.info(spellId);
        if (targets.gameObjectGuid == 0 || !Locks.opens(sp)) {
            return false;
        }
        int skill = SpellEngine.skillForLockType(sp.misc());
        boolean gather = skill == Content.SKILL_HERBALISM || skill == Content.SKILL_MINING;
        GameObject go = map.gameObjects.get(targets.gameObjectGuid);
        if (go == null || !go.spawned) {
            world.spells.sendFail(send, spellId, SpellEngine.SPELL_FAILED_BAD_TARGETS, castCount);
            return true;
        }
        if (gather && p.skillValue(skill) <= 0) {
            world.spells.sendFail(send, spellId, SpellEngine.SPELL_FAILED_NOT_KNOWN, castCount);
            return true;
        }
        if (GameObjectUse.isChest(go) && !canOpen(world, p, go)) {
            world.spells.sendFail(send, spellId, SpellEngine.SPELL_FAILED_BAD_TARGETS, castCount);
            quench(world, p, go, send);
            return true;
        }
        return false;
    }

    /** Spell::EffectOpenLock on an object: skill once per spawn, then the loot window of a chest. */
    static void opened(World world, Player p, GameObject go, SpellEngine.SpellInfo sp, boolean byKey,
                       BiConsumer<Integer, byte[]> send) {
        int skill = byKey ? 0 : SpellEngine.skillForLockType(sp.misc());
        if (skill != 0 && p.skillValue(skill) > 0 && go.gatherSkilled.add(p.guid)) {
            int lock = Locks.lockId(world.objectMgr, go);
            p.updateGatherSkill(skill, p.skillValue(skill), world.spells.rules.locks.required(lock, sp.misc()), 1,
                    Gathering::roll);
        }
        if (!GameObjectUse.isChest(go)) {
            return;
        }
        if (canOpen(world, p, go)) {
            send.accept(Opcodes.SMSG_LOOT_RESPONSE, openChest(world, p, go));
        } else {
            quench(world, p, go, send);
        }
    }

    /**
     * A chest opens while it still has plain loot, or a quest item this log still needs.
     */
    public static boolean canOpen(World world, Player p, GameObject go) {
        if (world == null || p == null || go == null || !go.spawned || !GameObjectUse.isChest(go)) {
            return false;
        }
        if (go.filled && !go.lootItems.isEmpty()) {
            return true;
        }
        if (world.nowMs() < go.restockAtMs) {
            return false;
        }
        List<LootRow> rows = world.objectMgr.gameObjectLoot.get(go.lootId);
        if (rows == null || rows.isEmpty()) {
            return (go.flags & GameObjectUse.GO_FLAG_INTERACT_COND) == 0;
        }
        return world.objectMgr.loot.offers(rows, p);
    }

    /**
     * Chest click: quest-only rows appear only while the log still needs that item.
     * The object stays spawned when the window is empty. What was left in it the last time is still there.
     */
    public static byte[] openChest(World world, Player p, GameObject go) {
        if (!go.filled) {
            go.lootItems.clear();
            world.objectMgr.loot.roll(world.objectMgr.gameObjectLoot.get(go.lootId), p, go.lootItems);
            go.filled = true;
        }
        if (p != null && go != null) {
            p.lootGuid = go.guid;
        }
        return encodeLoot(go);
    }

    /**
     * The client keeps the chest sparkle until the object is created again without it.
     * The spawn stays in the world for anyone who still needs the item.
     */
    public static void quench(World world, Player p, GameObject go, BiConsumer<Integer, byte[]> send) {
        if (send == null || p == null || go == null || go.consumable || !GameObjectUse.isChest(go)) {
            return;
        }
        if (canOpen(world, p, go) || !p.chestSparkleCleared.add(go.guid)) {
            return;
        }
        WowBuffer d = new WowBuffer(8);
        d.putU64(go.guid);
        send.accept(Opcodes.SMSG_DESTROY_OBJECT, d.array());
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createGameObject(go, false));
        send.accept(pkt.opcode(), pkt.payload());
    }

    /**
     * The loot window closed, as in CMaNGOS Loot::Release: what is left stays five minutes, a vein may hold more,
     * and a chest that is not consumable restocks.
     *
     * @return destroy payload when an empty consumable node was up, otherwise null
     */
    public static byte[] release(World world, GameObject go) {
        if (world == null || go == null || !go.spawned || !go.filled) {
            return null;
        }
        if (!go.lootItems.isEmpty()) {
            if (go.abandonedAtMs == 0) {
                go.abandonedAtMs = world.nowMs() + ABANDONED_MS;
            }
            return null;
        }
        go.filled = false;
        go.abandonedAtMs = 0;
        go.opens++;
        if (holdsMore(go)) {
            return null;
        }
        return empty(world, go);
    }

    /** Only a vein has fewer sure opens than possible ones. The chance falls with every ore taken. */
    private static boolean holdsMore(GameObject go) {
        return go.minOpens > 0 && go.maxOpens > go.minOpens && go.opens < go.maxOpens && (go.opens < go.minOpens
                || ThreadLocalRandom.current().nextDouble() < Math.pow(0.8, 4.0 * go.opens / go.maxOpens));
    }

    static byte[] empty(World world, GameObject go) {
        go.filled = false;
        go.abandonedAtMs = 0;
        go.opens = 0;
        go.lootItems.clear();
        if (!go.consumable) {
            go.restockAtMs = world.nowMs() + go.restockMs;
            return null;
        }
        go.spawned = false;
        go.respawnAtMs = world.nowMs() + Math.max(1, go.respawnDelayMs);
        WowBuffer d = new WowBuffer(8);
        d.putU64(go.guid);
        return d.array();
    }

    public static void tickRespawn(World world, GameMap map) {
        if (world == null || map == null) {
            return;
        }
        long now = world.nowMs();
        for (GameObject go : map.gameObjects.values()) {
            if (go.spawned && go.abandonedAtMs > 0 && now >= go.abandonedAtMs) {
                byte[] destroy = empty(world, go);
                for (Player pl : map.players.values()) {
                    if (destroy != null && pl.session != null) {
                        pl.session.destroyObject(go.guid, destroy);
                    }
                }
            }
            if (go.spawned || go.respawnAtMs <= 0 || now < go.respawnAtMs) {
                continue;
            }
            go = org.tbc.world.content.SpawnGroupRotation.respawn(map, go, world.objectMgr.spawnGroups,
                    world.objectMgr::gameObject);
            go.gatherSkilled.clear();
            for (Player pl : map.players.values()) {
                if (pl.session != null && pl.distance2d(go) <= GameMap.VISIBILITY) {
                    pl.session.revealNearby(world);
                }
            }
        }
    }

    public static List<StoredItem> take(World world, Player p, GameObject go, int slot) {
        if (world == null || p == null || go == null || !go.spawned) {
            return List.of();
        }
        LootSlot found = null;
        for (LootSlot it : go.lootItems) {
            if (it.slot() == slot) {
                found = it;
                break;
            }
        }
        if (found == null) {
            return List.of();
        }
        List<StoredItem> stored = world.objectMgr.storeNewItem(
                p, found.itemId(), found.count(), world::nextItemGuid, found.property());
        if (stored.isEmpty()) {
            return List.of();
        }
        go.lootItems.remove(found);
        return stored;
    }

    private static byte[] encodeLoot(GameObject go) {
        WowBuffer b = new WowBuffer(16 + go.lootItems.size() * 26);
        b.putU64(go.guid);
        b.putU8(LOOT_CLIENT_GATHER);
        b.putU32(0);
        b.putU8(go.lootItems.size());
        for (LootSlot it : go.lootItems) {
            it.write(b);
        }
        return b.array();
    }

    private static int roll() {
        return ThreadLocalRandom.current().nextInt(1000) + 1;
    }
}
