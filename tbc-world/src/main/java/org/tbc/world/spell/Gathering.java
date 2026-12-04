package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.util.function.BiConsumer;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Herb Gathering and Mining: CMaNGOS {@code Spell::EffectOpenLock} on a chest,
 * then hide the node until its spawn delay.
 */
public final class Gathering {
    /** loot.md client type for gather and skin windows. */
    public static final int LOOT_CLIENT_GATHER = 2;
    private static final int LOOT_SLOT_OWNER = 4;

    private Gathering() {}

    /**
     * @return true when this cast was a herb or mine on a game object (handled here)
     */
    public static boolean cast(World world, Player p, GameMap map, int spellId, int castCount,
                               SpellCastTargets targets, BiConsumer<Integer, byte[]> send) {
        if (targets == null || targets.gameObjectGuid == 0 || targets.unitGuid != 0) {
            return false;
        }
        SpellEngine.SpellInfo sp = world.spells.info(spellId);
        if (sp == null || sp.effect() != SpellEngine.EFFECT_OPEN_LOCK) {
            return false;
        }
        int skill = SpellEngine.skillForLockType(sp.misc());
        if (skill != Content.SKILL_HERBALISM && skill != Content.SKILL_MINING) {
            return false;
        }
        GameObject go = map.gameObjects.get(targets.gameObjectGuid);
        if (go == null || !go.spawned) {
            world.spells.sendFail(send, spellId, SpellEngine.SPELL_FAILED_BAD_TARGETS, castCount);
            return true;
        }
        if (!p.spells.contains(spellId) || p.skillValue(skill) <= 0) {
            world.spells.sendFail(send, spellId, SpellEngine.SPELL_FAILED_NOT_KNOWN, castCount);
            return true;
        }
        send.accept(Opcodes.SMSG_SPELL_START, world.spells.encodeStart(p.guid, spellId, castCount, 0, targets));
        send.accept(Opcodes.SMSG_SPELL_GO, world.spells.encodeGo(p.guid, go.guid, spellId, world.nowMs(), targets));
        fill(world, p, go);
        if (go.gatherSkilled.add(p.guid)) {
            p.updateGatherSkill(skill, p.skillValue(skill), 1, 1, Gathering::roll);
        }
        p.lootGuid = go.guid;
        send.accept(Opcodes.SMSG_LOOT_RESPONSE, encodeLoot(go));
        return true;
    }

    /** @return destroy payload when the node was up, otherwise null */
    public static byte[] release(World world, GameObject go) {
        if (world == null || go == null || !go.spawned) {
            return null;
        }
        go.spawned = false;
        go.respawnAtMs = world.nowMs() + Math.max(1, go.respawnDelayMs);
        go.lootItems.clear();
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
            if (go.spawned || go.respawnAtMs <= 0 || now < go.respawnAtMs) {
                continue;
            }
            go.spawned = true;
            go.respawnAtMs = 0;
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
                p, found.itemId(), found.count(), world::nextItemGuid);
        if (stored.isEmpty()) {
            return List.of();
        }
        go.lootItems.remove(found);
        return stored;
    }

    private static void fill(World world, Player p, GameObject go) {
        go.lootItems.clear();
        List<LootRow> rows = world.objectMgr.gameObjectLoot.get(go.lootId);
        if (rows == null) {
            return;
        }
        int slot = 0;
        for (LootRow row : rows) {
            if (row.minCount() < 0) {
                continue;
            }
            if (row.needsQuest() && !world.objectMgr.hasQuestForItem(p, row.item())) {
                continue;
            }
            if (row.chance() < 100f && ThreadLocalRandom.current().nextFloat() * 100f >= row.chance()) {
                continue;
            }
            int count = row.minCount();
            if (row.maxCount() > row.minCount()) {
                count += ThreadLocalRandom.current().nextInt(row.maxCount() - row.minCount() + 1);
            }
            ItemTemplate it = world.objectMgr.item(row.item());
            int display = it == null ? 0 : it.displayId;
            go.lootItems.add(new LootSlot(slot, row.item(), Math.max(1, count), display));
            slot++;
        }
    }

    private static byte[] encodeLoot(GameObject go) {
        WowBuffer b = new WowBuffer(16 + go.lootItems.size() * 26);
        b.putU64(go.guid);
        b.putU8(LOOT_CLIENT_GATHER);
        b.putU32(0);
        b.putU8(go.lootItems.size());
        for (LootSlot it : go.lootItems) {
            b.putU8(it.slot());
            b.putU32(it.itemId());
            b.putU32(it.count());
            b.putU32(it.displayId());
            b.putU32(0);
            b.putU32(0);
            b.putU8(LOOT_SLOT_OWNER);
        }
        return b.array();
    }

    private static int roll() {
        return ThreadLocalRandom.current().nextInt(1000) + 1;
    }
}
