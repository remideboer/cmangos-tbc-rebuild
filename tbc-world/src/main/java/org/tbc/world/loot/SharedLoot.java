package org.tbc.world.loot;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CorpseSkin;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CreatureSight;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The corpse of an enemy that a group killed: whose turn it is, what is rolled for and who shares the money. CMaNGOS
 * Loot with Group::GetLootMethod. A corpse of one player has none. Rules: docs/features/group-loot.md.
 *
 * <p>Changes when: the rules for dividing loot change.
 * <p>Works with: {@code Group} (the method and the members), {@link LootRoll} (one roll), {@code LootTables} (fills
 * it), {@code LootHandler} (the clicks of the players).
 */
public final class SharedLoot {
    public static final int FREE_FOR_ALL = 0;
    public static final int ROUND_ROBIN = 1;
    public static final int MASTER_LOOT = 2;
    public static final int GROUP_LOOT = 3;
    public static final int NEED_BEFORE_GREED = 4;

    /** LootError. */
    public static final int NOT_YOURS = 0;
    public static final int PLAYER_NOT_FOUND = 10;
    public static final int MASTER_BAGS_FULL = 12;
    public static final int MASTER_UNIQUE = 13;
    public static final int MASTER_OTHER = 14;

    /** InventoryResult. */
    private static final int ONLY_ONE = 17;
    private static final int BAGS_FULL = 50;

    /** LootSlotType, and what a player does not see at all. */
    private static final int NORMAL = 0;
    private static final int VIEW = 1;
    private static final int MASTER = 2;
    private static final int OWNER = 4;
    private static final int HIDDEN = -1;
    /** ITEM_FLAG_MULTI_DROP: everyone who needs it takes one. */
    private static final int FLAG_ONE_EACH = 0x800;

    /** Who may have an item, and whether it drops for a quest or on a condition. */
    public record Right(Set<Long> players, boolean quest, boolean conditional) {
    }

    private static final class Line {
        private final LootSlot item;
        private final Right right;
        private final boolean oneEach;
        /** Of the quality that the group rolls for or that the master gives. */
        private boolean good;
        private boolean blocked;
        /** The one whose turn it is left it, or cannot have it. */
        private boolean released;
        private LootRoll roll;

        private Line(LootSlot item, Right right, ItemTemplate t, int threshold, long turn) {
            this.item = item;
            this.right = right;
            this.oneEach = t != null && (t.flags & FLAG_ONE_EACH) != 0;
            this.good = !oneEach && !right.quest && t != null && t.quality >= threshold;
            this.released = !right.players.contains(turn);
        }
    }

    private final World world;
    private final Creature corpse;
    private final int instanceId;
    private final int method;
    private final long master;
    private final List<Long> owners;
    private final List<Line> lines = new ArrayList<>();
    private final Set<Long> looking = new HashSet<>();
    private long turn;
    private boolean opened;

    private SharedLoot(World world, Creature corpse, Group group, List<Player> near, Map<Integer, Right> rights) {
        this.world = world;
        this.corpse = corpse;
        this.instanceId = near.get(0).instanceId;
        this.owners = near.stream().map(p -> p.guid).toList();
        this.master = group.looterGuid;
        this.method = group.lootMethod == MASTER_LOOT && !owners.contains(master)
                ? GROUP_LOOT : group.lootMethod;
        this.turn = nextTurn(group);
        for (LootSlot item : corpse.lootItems) {
            Line line = new Line(item, rights.get(item.slot()), world.objectMgr.item(item.itemId()),
                    group.lootThreshold, turn);
            line.blocked = line.good && rolls();
            lines.add(line);
        }
    }

    /** Fills the corpse for {@code tapper}, or for everyone of the group that was near. */
    public static void fill(World world, Creature c, Player tapper) {
        List<Player> near = tapper == null || tapper.group == null ? List.of() : tapper.group.members.stream()
                .filter(m -> m.session != null && m.instanceId == tapper.instanceId && m.isAtGroupRewardDistance(c))
                .toList();
        if (near.size() < 2 || !near.contains(tapper)) {
            world.objectMgr.fillCorpseLoot(c, tapper);
            return;
        }
        Map<Integer, Right> rights = new HashMap<>();
        world.objectMgr.loot.fillCorpse(c, near, rights);
        c.shared = new SharedLoot(world, c, tapper.group, near, rights);
        c.shared.tellTurn();
    }

    /** Whose turn it is by now, and the next one of the group that was near for the next corpse. */
    private long nextTurn(Group group) {
        List<Player> all = group.members;
        int at = 0;
        while (at < all.size() - 1 && all.get(at).guid != group.turnGuid) {
            at++;
        }
        at = all.get(at).guid == group.turnGuid ? at : 0;
        List<Player> order = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Player p = all.get((at + i) % all.size());
            if (owners.contains(p.guid)) {
                order.add(p);
            }
        }
        group.turnGuid = order.get(1).guid;
        return order.get(0).guid;
    }

    private boolean rolls() {
        return method == GROUP_LOOT || method == NEED_BEFORE_GREED;
    }

    private int slotType(Player p, Line line) {
        boolean gives = method == MASTER_LOOT && line.good;
        if (!line.right.players.contains(p.guid)) {
            return gives && line.right.conditional && p.guid == master ? MASTER : HIDDEN;
        }
        if (method == FREE_FOR_ALL) {
            return OWNER;
        }
        if (line.oneEach) {
            return NORMAL;
        }
        if (line.blocked) {
            return VIEW;
        }
        if (gives) {
            return p.guid == master ? MASTER : HIDDEN;
        }
        if (!line.released && p.guid != turn) {
            return HIDDEN;
        }
        return rolls() && !line.right.quest && !line.right.conditional ? NORMAL : OWNER;
    }

    /** Whether the corpse glitters for this player. */
    public boolean canLoot(Player p) {
        return owners.contains(p.guid) && (corpse.lootGold > 0 || lines.stream().anyMatch(l -> slotType(p, l) != HIDDEN));
    }

    /** The first look starts the rolls. */
    public void open(Player p) {
        if (!canLoot(p)) {
            release(p);
            return;
        }
        looking.add(p.guid);
        p.lootGuid = corpse.guid;
        if (!opened) {
            opened = true;
            lines.forEach(this::startRoll);
            if (method == MASTER_LOOT) {
                tellMaster();
            }
        }
        WowBuffer items = new WowBuffer(lines.size() * 26);
        int shown = 0;
        for (Line line : lines) {
            int type = slotType(p, line);
            if (type != HIDDEN) {
                line.item.write(items, type);
                shown++;
            }
        }
        WowBuffer b = new WowBuffer(16 + lines.size() * 26);
        b.putU64(corpse.guid);
        b.putU8(1);
        b.putU32(corpse.lootGold);
        b.putU8(shown);
        b.putBytes(items.array());
        p.session.send(Opcodes.SMSG_LOOT_RESPONSE, b.array());
    }

    private void startRoll(Line line) {
        if (!line.blocked) {
            return;
        }
        List<Player> voters = online(line.right.players);
        if (voters.size() < 2) {
            line.blocked = false;
            line.good = false;
            return;
        }
        ItemTemplate t = world.objectMgr.item(line.item.itemId());
        line.roll = new LootRoll(corpse.guid, line.item, voters, this::online, world.nowMs(),
                o -> method != NEED_BEFORE_GREED || EquipRules.click(o, t) == EquipRules.OK);
    }

    public void vote(Player p, int slot, int kind) {
        Line line = line(slot);
        if (line != null && line.roll != null) {
            line.roll.vote(p, kind);
            finishRolls(world.nowMs());
        }
    }

    /** Ends the rolls whose time is up. */
    public void finishRolls(long nowMs) {
        for (Line line : List.copyOf(lines)) {
            if (line.roll != null && line.roll.over(nowMs)) {
                Player winner = online(line.roll.finish());
                line.roll = null;
                line.blocked = false;
                line.released = true;
                if (winner != null) {
                    give(winner, line);
                }
                showWhoMayLoot();
            }
        }
    }

    /** The corpse goes away: nobody gets what was still being rolled for. */
    public void gone() {
        for (Line line : lines) {
            if (line.roll != null) {
                line.roll.passAll();
            }
        }
        online(looking).forEach(this::close);
    }

    public void take(Player p, int slot) {
        Line line = line(slot);
        int type = line == null || !looking.contains(p.guid) ? HIDDEN : slotType(p, line);
        if (type == NORMAL || type == OWNER) {
            give(p, line);
            showWhoMayLoot();
        }
    }

    /** What the master is told when it does not work, or -1. */
    public int masterGives(Player from, int slot, Player to) {
        if (from.guid != master || method != MASTER_LOOT) {
            return NOT_YOURS;
        }
        Line line = line(slot);
        if (line == null || !line.good || !line.right.players.contains(to.guid)) {
            return MASTER_OTHER;
        }
        List<StoredItem> stored = store(to, line);
        if (stored.isEmpty()) {
            return carriesTheOnlyOne(to, line) ? MASTER_UNIQUE : MASTER_BAGS_FULL;
        }
        received(to, line, stored);
        showWhoMayLoot();
        return -1;
    }

    private void give(Player p, Line line) {
        List<StoredItem> stored = store(p, line);
        if (!stored.isEmpty()) {
            received(p, line, stored);
            return;
        }
        // It stays for this player alone, until there is room.
        p.session.send(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE,
                Content.encodeEquipErr(carriesTheOnlyOne(p, line) ? ONLY_ONE : BAGS_FULL));
        line.released = false;
        turn = p.guid;
        tellTurn();
    }

    private boolean carriesTheOnlyOne(Player p, Line line) {
        ItemTemplate t = world.objectMgr.item(line.item.itemId());
        return t != null && t.maxCount > 0
                && ItemStore.carried(p, line.item.itemId()) >= t.maxCount;
    }

    private List<StoredItem> store(Player p, Line line) {
        return world.objectMgr.storeNewItem(p, line.item.itemId(), line.item.count(), world::nextItemGuid,
                line.item.property());
    }

    private void received(Player p, Line line, List<StoredItem> stored) {
        byte[] removed = {(byte) line.item.slot()};
        for (Player o : line.oneEach ? List.of(p) : online(looking)) {
            o.session.send(Opcodes.SMSG_LOOT_REMOVED, removed);
        }
        LootReceipt.show(world, p, stored);
        line.right.players.remove(p.guid);
        if (!line.oneEach || line.right.players.isEmpty()) {
            lines.remove(line);
            corpse.lootItems.remove(line.item);
        }
    }

    /** Everyone who was near gets the same share, far away by now or not. */
    public void takeMoney(Player p) {
        if (corpse.lootGold == 0 || !looking.contains(p.guid)) {
            return;
        }
        int gold = corpse.lootGold;
        corpse.lootGold = 0;
        online(looking).forEach(o -> o.session.send(Opcodes.SMSG_LOOT_CLEAR_MONEY, new byte[0]));
        List<Long> paid = method == FREE_FOR_ALL ? List.of(p.guid) : owners;
        int share = gold / paid.size();
        for (Player o : online(paid)) {
            o.setMoney(o.money + share);
            Broadcaster.ownValues(o, UpdateFields.PLAYER_FIELD_COINAGE);
            if (paid.size() > 1) {
                WowBuffer b = new WowBuffer(4);
                b.putU32(share);
                o.session.send(Opcodes.SMSG_LOOT_MONEY_NOTIFY, b.array());
            }
        }
        showWhoMayLoot();
    }

    /** The window closes. What the one whose turn it is leaves behind is for everyone. */
    public void release(Player p) {
        if (p.guid == turn && looking.contains(p.guid)) {
            lines.stream().filter(l -> !l.blocked).forEach(l -> l.released = true);
        }
        close(p);
        showWhoMayLoot();
    }

    private void close(Player p) {
        looking.remove(p.guid);
        p.lootGuid = p.lootGuid == corpse.guid ? 0 : p.lootGuid;
        p.session.send(Opcodes.SMSG_LOOT_RELEASE_RESPONSE, CorpseLoot.encodeLootRelease(corpse.guid));
    }

    /** The glitter, or the end of it: then the windows close and the hide can come off. */
    private void showWhoMayLoot() {
        if (corpse.lootable && lines.isEmpty() && corpse.lootGold == 0) {
            corpse.lootable = false;
            CorpseSkin.looted(world, corpse, instanceId);
        }
        online(looking).stream().filter(p -> !canLoot(p)).forEach(this::close);
        CreatureSight.lootable(world, corpse, instanceId);
    }

    private Line line(int slot) {
        return lines.stream().filter(l -> l.item.slot() == slot).findFirst().orElse(null);
    }

    private void tellTurn() {
        if (method == FREE_FOR_ALL) {
            return;
        }
        WowBuffer b = new WowBuffer(26);
        b.putU64(corpse.guid);
        b.putPackedGuid(method == MASTER_LOOT ? master : 0);
        b.putPackedGuid(turn);
        online(owners).forEach(o -> o.session.send(Opcodes.SMSG_LOOT_LIST, b.array()));
    }

    private void tellMaster() {
        List<Player> here = online(owners);
        WowBuffer b = new WowBuffer(1 + here.size() * 8);
        b.putU8(here.size());
        here.forEach(o -> b.putU64(o.guid));
        here.stream().filter(o -> o.guid == master)
                .forEach(o -> o.session.send(Opcodes.SMSG_LOOT_MASTER_LIST, b.array()));
    }

    /** Somebody who comes back is another {@link Player} with the same guid. */
    private Player online(long guid) {
        Player p = world.maps.playerByGuid(guid);
        return p == null || p.session == null ? null : p;
    }

    private List<Player> online(Collection<Long> guids) {
        return guids.stream().map(this::online).filter(Objects::nonNull).toList();
    }
}
