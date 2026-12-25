package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.StoredItemAnnounce;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.Gathering;
import org.tbc.world.spell.Harvest;
import org.tbc.world.loot.GroupLoot;
import org.tbc.world.loot.LootBag;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.util.List;

/** Corpse loot take, group loot method and rolls. Layout: spec/03-protocol/packets/loot.md */
public final class LootHandler {
    private LootHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_LOOT, LootHandler::loot)
                .register(Opcodes.CMSG_LOOT_RELEASE, LootHandler::lootRelease)
                .register(Opcodes.CMSG_LOOT_METHOD, (s, w, in) -> lootMethod(s, in))
                .register(Opcodes.CMSG_LOOT_ROLL, (s, w, in) -> lootRoll(s, in))
                .register(Opcodes.CMSG_LOOT_MASTER_GIVE, LootHandler::masterGive)
                .register(Opcodes.CMSG_AUTOSTORE_LOOT_ITEM, LootHandler::autostoreLootItem)
                .register(Opcodes.CMSG_LOOT_MONEY, (s, w, in) -> lootMoney(s, w));
    }

    /** CMSG_LOOT — open corpse loot window (SMSG_LOOT_RESPONSE) and maybe start group roll. */
    public static void loot(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        Player player = s.player();
        long guid = in.getU64();
        GameMap map = world.map(player.mapId, player.instanceId);
        Creature c = map.creatures.get(guid);
        if (c == null) {
            GameObject go = map.gameObjects.get(guid);
            if (Gathering.canOpen(world, player, go) && world.spells.rules.locks.byHand(world.objectMgr, go)) {
                player.lootGuid = guid;
                s.send(Opcodes.SMSG_LOOT_RESPONSE, Gathering.openChest(world, player, go));
            }
            return;
        }
        byte[] pkt = world.combat.lootResponse(player, c);
        if (pkt != null) {
            player.lootGuid = guid;
            s.send(Opcodes.SMSG_LOOT_RESPONSE, pkt);
        }
        maybeStartRoll(player, c, guid);
    }

    /** Master-loot give stub: item 25 pushed to the target's first free slot (SMSG_ITEM_PUSH_RESULT). */
    public static void masterGive(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() >= 8) {
            in.getU64();
        }
        if (in.remaining() > 0) {
            in.getU8();
        }
        long target = in.remaining() >= 8 ? in.getU64() : 0;
        Player t = world.playerByGuid(target);
        if (t == null) {
            return;
        }
        Item given = new Item(world.nextItemGuid(), 25);
        given.ownerGuid = (int) t.guid;
        int bag = t.firstFreeBagSlot();
        given.slot = bag < 0 ? 23 : bag;
        t.items.put((int) given.guid, given);
        WowBuffer push = new WowBuffer(48);
        push.putU64(t.guid);
        push.putU32(0);
        push.putU32(0);
        push.putU32(1);
        push.putU8(0);
        push.putU32(given.slot);
        push.putU32(25);
        push.putU32(0);
        push.putU32(0);
        push.putU32(1);
        push.putU32(1);
        if (t.session != null) {
            t.session.send(Opcodes.SMSG_ITEM_PUSH_RESULT, push.array());
        }
    }

    public static void lootMethod(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (p.group == null || p.group.leaderGuid != p.guid || in.remaining() < 16) {
            return;
        }
        int method = in.getU32();
        long looter = in.getU64();
        int threshold = in.getU32();
        GroupLoot.setMethod(p.group, method, looter, threshold);
        for (Player m : p.group.members) {
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_GROUP_LIST, p.group.listFor(m));
            }
        }
    }

    public static void lootRoll(WorldSession s, WowBuffer in) {
        Player p = s.player();
        long lootGuid = in.remaining() >= 8 ? in.getU64() : 0;
        int slot = in.remaining() >= 4 ? in.getU32() : 0;
        int type = in.remaining() > 0 ? in.getU8() : GroupLoot.ROLL_PASS;
        GroupLoot.vote(p, lootGuid, slot, type);
    }

    public static void autostoreLootItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 1) {
            return;
        }
        int slot = in.getU8();
        Player p = s.player();
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(p.lootGuid);
        LootBag bag = LootBag.of(world, p, p.lootGuid);
        List<StoredItem> stored = bag != null ? bag.take(world, p, slot) : c != null
                ? world.combat.takeItem(p, c, slot, world::nextItemGuid, world.objectMgr)
                : Gathering.take(world, p,
                        world.map(p.mapId, p.instanceId).gameObjects.get(p.lootGuid), slot);
        if (stored.isEmpty()) {
            return;
        }
        s.send(Opcodes.SMSG_LOOT_REMOVED, world.combat.encodeLootRemoved(slot));
        announce(s, world, p, stored);
        if (bag != null) {
            return;
        }
        if (c == null) {
            GameMap map = world.map(p.mapId, p.instanceId);
            Gathering.quench(world, p, map.gameObjects.get(p.lootGuid), s::send);
        }
        maybeReleaseEmptyCorpse(s, world, p, c);
    }

    /** The new item or the bigger stack, the line in the chat, and the quests that wanted it. */
    private static void announce(WorldSession s, World world, Player p, List<StoredItem> stored) {
        Item it = stored.get(0).item();
        int added = 0;
        int total = 0;
        for (StoredItem st : stored) {
            added += st.added();
        }
        for (Item x : p.items.values()) {
            if (x.entry == it.entry) {
                total += x.count;
            }
        }
        boolean anyCreated = false;
        for (StoredItem st : stored) {
            if (st.created()) {
                anyCreated = true;
                StoredItemAnnounce.send(p, st.item(), s::send);
            } else {
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(st.item(), UpdateFields.ITEM_FIELD_STACK_COUNT));
                s.send(stack.opcode(), stack.payload());
            }
        }
        int pushSlot = anyCreated ? stored.get(stored.size() - 1).item().slot : 0xFFFFFFFF;
        s.send(Opcodes.SMSG_ITEM_PUSH_RESULT,
                Content.encodePush(p, it, added, 0, total, pushSlot));
        GameMap map = world.map(p.mapId, p.instanceId);
        world.content.itemAddedQuestCheck(p, map, it.entry, added, s::send);
    }

    public static void lootMoney(WorldSession s, World world) {
        Player p = s.player();
        LootBag bag = LootBag.of(world, p, p.lootGuid);
        if (bag != null) {
            bag.takeMoney(p);
            showPurse(p);
            s.send(Opcodes.SMSG_LOOT_CLEAR_MONEY, new byte[0]);
            return;
        }
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(p.lootGuid);
        if (!world.combat.takeMoney(p, c)) {
            return;
        }
        showPurse(p);
        s.send(Opcodes.SMSG_LOOT_CLEAR_MONEY, new byte[0]);
        maybeReleaseEmptyCorpse(s, world, p, c);
    }

    private static void showPurse(Player p) {
        Broadcaster.ownValues(p, UpdateFields.PLAYER_FIELD_COINAGE);
    }

    /**
     * Loot::SendItem / SendGold → IsLootedForAll → SendReleaseFor + ForceLootAnimationClientUpdate
     * (clear UNIT_DYNFLAG_LOOTABLE).
     */
    static void maybeReleaseEmptyCorpse(WorldSession s, World world, Player p, Creature c) {
        if (c == null || c.lootable) {
            return;
        }
        p.lootGuid = 0;
        s.send(Opcodes.SMSG_LOOT_RELEASE_RESPONSE, world.combat.encodeLootRelease(c.guid));
        world.sendLootableFlags(c, p.instanceId);
        markSkinnableOrDecay(s, world, c);
    }

    /**
     * CMSG_LOOT_RELEASE → Loot::Release (HIGHGUID_UNIT, LOOT_CORPSE): always
     * ForceLootAnimationClientUpdate. Remaining copper after the last item is
     * taken into the looter (solo) so SetLootStatus(LOOTED) can clear sparkle.
     */
    public static void lootRelease(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        LootBag bag = LootBag.of(world, p, guid);
        p.lootGuid = 0;
        s.send(Opcodes.SMSG_LOOT_RELEASE_RESPONSE, world.combat.encodeLootRelease(guid));
        if (bag != null) {
            closed(s, world, p, bag, guid);
            return;
        }
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(guid);
        if (c == null) {
            GameObject go = world.map(p.mapId, p.instanceId).gameObjects.get(guid);
            byte[] destroy = Gathering.release(world, go);
            if (destroy != null) {
                s.destroyObject(go.guid, destroy);
            } else {
                Gathering.quench(world, p, go, s::send);
            }
            return;
        }
        if (c.lootItems.isEmpty() && c.lootGold > 0 && world.combat.takeMoney(p, c)) {
            showPurse(p);
            s.send(Opcodes.SMSG_LOOT_CLEAR_MONEY, new byte[0]);
        }
        if (c.lootItems.isEmpty() && c.lootGold == 0) {
            c.lootable = false;
            markSkinnableOrDecay(s, world, c);
        }
        world.sendLootableFlags(c, p.instanceId);
    }

    /** Loot::Release for a bag: what is made of an item goes with it, a container goes when nothing is left. */
    private static void closed(WorldSession s, World world, Player p, LootBag bag, long guid) {
        if (bag.kind == LootBag.Kind.FISHED) {
            world.spells.rules.fishing.released(world, p, world.map(p.mapId, p.instanceId), guid);
            return;
        }
        if (bag.kind == LootBag.Kind.POCKETS) {
            if (bag.empty()) {
                world.map(p.mapId, p.instanceId).creatures.get(guid).pocketsEmptyAtMs = world.nowMs();
            }
            return;
        }
        Item it = LootBag.holder(p, guid);
        if (bag.kind == LootBag.Kind.DISENCHANTED) {
            for (LootSlot slot : List.copyOf(bag.items)) {
                List<StoredItem> stored = bag.take(world, p, slot.slot());
                if (!stored.isEmpty()) {
                    announce(s, world, p, stored);
                }
            }
        } else if (bag.kind == LootBag.Kind.CONTAINER && !bag.empty()) {
            return;
        }
        it.loot = null;
        InventoryHandler.remove(s, world, it, bag.kind == LootBag.Kind.PROSPECTED ? Harvest.ORES : 1);
    }

    /** LOOTED + SkinningLootId sets UNIT_FLAG_SKINNABLE. After the skin is taken, the corpse expires. */
    static void markSkinnableOrDecay(WorldSession s, World world, Creature c) {
        if (c == null) {
            return;
        }
        if (c.skinned) {
            c.clearSkinnableFlag();
            c.corpseExpireAtMs = world.nowMs();
            return;
        }
        Integer skin = world.objectMgr.skinning.lootIdByEntry.get(c.entry);
        if (skin != null && skin > 0) {
            int flags = c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
            if ((flags & Unit.UNIT_FLAG_SKINNABLE) == 0) {
                c.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags | Unit.UNIT_FLAG_SKINNABLE);
                var upd = UpdateBuilder.maybeCompress(
                        UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_FLAGS));
                GameMap map = world.map(c.mapId, s.player().instanceId);
                for (Player pl : map.nearbyPlayers(c, GameMap.VISIBILITY)) {
                    if (pl.session != null) {
                        pl.session.send(upd.opcode(), upd.payload());
                    }
                }
                if (s.player().session != null) {
                    s.player().session.send(upd.opcode(), upd.payload());
                }
            }
            return;
        }
        world.combat.reduceCorpseDecayTimer(c, world.nowMs());
    }

    public static void maybeStartRoll(Player p, Creature c, long guid) {
        if (c != null && p.group != null && GroupLoot.rolling(p.group.lootMethod)) {
            GroupLoot.start(p.group, guid, 0, Content.ITEM_WORN_SHORTSWORD);
        }
    }
}
