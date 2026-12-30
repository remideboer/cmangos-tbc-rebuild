package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.CorpseSkin;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.Gathering;
import org.tbc.world.spell.Harvest;
import org.tbc.world.loot.LootBag;
import org.tbc.world.loot.LootReceipt;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.loot.SharedLoot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CreatureSight;
import org.tbc.world.world.World;

import java.util.List;

/**
 * Taking loot: from a corpse, a chest, a vein or an item, for one player or shared by a group with rolls and a loot
 * master. Layout: spec/03-protocol/packets/loot.md
 *
 * <p>Changes when: the rules for who may take what, or the packets of the loot window change. What there is to find is
 * decided in the `loot` package.
 * <p>Works with: {@link LootBag} (what is left in the window), {@link LootReceipt} (gives the item and tells the
 * group), {@link Gathering}, {@link CorpseSkin} and {@link Harvest} (loot that is not a kill), {@link WorldSession}
 * (who has the window open).
 */
public final class LootHandler {
    private LootHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_LOOT, LootHandler::loot)
                .register(Opcodes.CMSG_LOOT_RELEASE, LootHandler::lootRelease)
                .register(Opcodes.CMSG_LOOT_METHOD, (s, w, in) -> lootMethod(s, in))
                .register(Opcodes.CMSG_LOOT_ROLL, LootHandler::lootRoll)
                .register(Opcodes.CMSG_LOOT_MASTER_GIVE, LootHandler::masterGive)
                .register(Opcodes.CMSG_AUTOSTORE_LOOT_ITEM, LootHandler::autostoreLootItem)
                .register(Opcodes.CMSG_LOOT_MONEY, (s, w, in) -> lootMoney(s, w));
    }

    /** CMSG_LOOT — open corpse loot window (SMSG_LOOT_RESPONSE) ; the first look of a group starts the rolls. */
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
        if (c.shared != null) {
            c.shared.open(player);
            return;
        }
        byte[] pkt = CorpseLoot.lootResponse(player, c);
        if (pkt != null) {
            player.lootGuid = guid;
            s.send(Opcodes.SMSG_LOOT_RESPONSE, pkt);
        }
    }

    /** The master looter gives an item of the corpse to somebody of the group. */
    public static void masterGive(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 17) {
            return;
        }
        long guid = in.getU64();
        int slot = in.getU8();
        Player to = world.maps.playerByGuid(in.getU64());
        Player p = s.player();
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(guid);
        if (c == null || c.shared == null) {
            return;
        }
        int error = to == null ? SharedLoot.PLAYER_NOT_FOUND : c.shared.masterGives(p, slot, to);
        if (error >= 0) {
            WowBuffer b = new WowBuffer(10);
            b.putU64(guid);
            b.putU8(0);
            b.putU8(error);
            s.send(Opcodes.SMSG_LOOT_RESPONSE, b.array());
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
        p.group.lootMethod = method;
        p.group.looterGuid = looter;
        p.group.lootThreshold = threshold;
        for (Player m : p.group.members) {
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_GROUP_LIST, p.group.listFor(m));
            }
        }
    }

    public static void lootRoll(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 13) {
            return;
        }
        Player p = s.player();
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(in.getU64());
        int slot = in.getU32();
        if (c != null && c.shared != null) {
            c.shared.vote(p, slot, in.getU8());
        }
    }

    public static void autostoreLootItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 1) {
            return;
        }
        int slot = in.getU8();
        Player p = s.player();
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(p.lootGuid);
        if (c != null && c.shared != null) {
            c.shared.take(p, slot);
            return;
        }
        LootBag bag = LootBag.of(world, p, p.lootGuid);
        List<StoredItem> stored = bag != null ? bag.take(world, p, slot) : c != null
                ? CorpseLoot.takeItem(p, c, slot, world::nextItemGuid, world.objectMgr)
                : Gathering.take(world, p,
                        world.map(p.mapId, p.instanceId).gameObjects.get(p.lootGuid), slot);
        if (stored.isEmpty()) {
            return;
        }
        s.send(Opcodes.SMSG_LOOT_REMOVED, CorpseLoot.encodeLootRemoved(slot));
        LootReceipt.show(world, p, stored);
        if (bag != null) {
            return;
        }
        if (c == null) {
            GameMap map = world.map(p.mapId, p.instanceId);
            Gathering.quench(world, p, map.gameObjects.get(p.lootGuid), s::send);
        }
        maybeReleaseEmptyCorpse(s, world, p, c);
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
        if (c != null && c.shared != null) {
            c.shared.takeMoney(p);
            return;
        }
        if (!CorpseLoot.takeMoney(p, c)) {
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
        s.send(Opcodes.SMSG_LOOT_RELEASE_RESPONSE, CorpseLoot.encodeLootRelease(c.guid));
        CreatureSight.lootable(world, c, p.instanceId);
        CorpseSkin.looted(world, c, p.instanceId);
    }

    /**
     * CMSG_LOOT_RELEASE → Loot::Release (HIGHGUID_UNIT, LOOT_CORPSE): always
     * ForceLootAnimationClientUpdate. Remaining copper after the last item is
     * taken into the looter (solo) so SetLootStatus(LOOTED) can clear sparkle.
     */
    public static void lootRelease(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        Creature shared = world.map(p.mapId, p.instanceId).creatures.get(guid);
        if (shared != null && shared.shared != null) {
            shared.shared.release(p);
            return;
        }
        LootBag bag = LootBag.of(world, p, guid);
        p.lootGuid = 0;
        s.send(Opcodes.SMSG_LOOT_RELEASE_RESPONSE, CorpseLoot.encodeLootRelease(guid));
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
        if (c.lootItems.isEmpty() && c.lootGold > 0 && CorpseLoot.takeMoney(p, c)) {
            showPurse(p);
            s.send(Opcodes.SMSG_LOOT_CLEAR_MONEY, new byte[0]);
        }
        if (c.lootItems.isEmpty() && c.lootGold == 0) {
            c.lootable = false;
            CorpseSkin.looted(world, c, p.instanceId);
        }
        CreatureSight.lootable(world, c, p.instanceId);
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
                    LootReceipt.show(world, p, stored);
                }
            }
        } else if (bag.kind == LootBag.Kind.CONTAINER && !bag.empty()) {
            return;
        }
        it.loot = null;
        InventoryHandler.remove(s, world, it, bag.kind == LootBag.Kind.PROSPECTED ? Harvest.ORES : 1);
    }
}
