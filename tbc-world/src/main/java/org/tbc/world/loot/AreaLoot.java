package org.tbc.world.loot;

import org.tbc.world.session.ChatHandler;
import org.tbc.world.world.CreatureSight;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.tbc.world.Deviation;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionUpgrades;
import org.tbc.world.content.Content;
import org.tbc.world.content.CorpseSkin;
import org.tbc.world.content.ItemBinding;
import org.tbc.world.content.ItemStore;
import org.tbc.world.content.StoredItemAnnounce;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/**
 * Custom: while a companion is out, the loot of the player's own kills nearby is picked up at once. What a group
 * shares is left alone. Every corpse is the player's; what does not fit goes to the companions in slot order. Higher
 * rarity wins a slot; inside a rarity the fitting stack worth the most copper wins. Quest items go to whoever needs
 * them, by turns. docs/features/companion-looting.md
 *
 * <p>Changes when: what is picked up, from how far, or who gets it changes.
 * <p>Works with: {@code CompanionBehavior} (asks every so often), {@link LootSlot} (what lies on a corpse),
 * {@code Content} (puts items in bags), {@link Deviation} (whether it is on).
 */
public final class AreaLoot {
    public static final float RANGE = 15f;
    public static final int INTERVAL_MS = 5_000;
    /** Above item quality 0..6 so a needed quest item beats a green. */
    static final int QUEST_TIER = 7;

    private static final Map<Long, Integer> WAIT = new HashMap<>();

    private AreaLoot() {}

    public static void tick(World world, Player owner, int diff) {
        if (world == null || owner == null || owner.companions == null || diff <= 0) {
            return;
        }
        if (!Deviation.COMPANION_LOOT.on() || !companionsOut(owner) || !owner.alive()) {
            return;
        }
        int waited = WAIT.getOrDefault(owner.guid, 0) + diff;
        if (waited < INTERVAL_MS) {
            WAIT.put(owner.guid, waited);
            return;
        }
        WAIT.put(owner.guid, 0);
        scan(world, owner);
    }

    static boolean companionsOut(Player owner) {
        for (Companion c : owner.companions) {
            if (c != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param offers loot lines still on corpses
     * @param bags player, then each companion snapshot, in fill order
     */
    public static List<Pick> choose(List<Offer> offers, List<Bag> bags) {
        List<Pick> picks = new ArrayList<>();
        if (offers == null || bags == null) {
            return picks;
        }
        List<Offer> left = new ArrayList<>();
        for (Offer o : offers) {
            if (o != null && o.count > 0) {
                left.add(o.copy());
            }
        }
        for (int bagIndex = 0; bagIndex < bags.size(); bagIndex++) {
            Bag bag = bags.get(bagIndex);
            if (bag == null) {
                continue;
            }
            for (Offer o : left) {
                int room = bag.stackRoom.getOrDefault(o.itemId, 0);
                int cap = cap(bag, o);
                if (room <= 0 || o.count <= 0 || o.count > room || o.count > cap) {
                    continue;
                }
                take(picks, bag, bagIndex, o, o.count, 0);
            }
            while (bag.freeSlots > 0) {
                Offer best = null;
                int bestFit = 0;
                int bestValue = -1;
                int bestTier = -1;
                for (Offer o : left) {
                    if (o.count <= 0) {
                        continue;
                    }
                    int cap = cap(bag, o);
                    int room = bag.stackRoom.getOrDefault(o.itemId, 0);
                    int fit = Math.min(o.count, Math.min(cap, room + bag.freeSlots * o.stackable));
                    if (fit <= 0) {
                        continue;
                    }
                    int tier = o.quest ? QUEST_TIER : o.quality;
                    int value = o.sellPrice * fit;
                    if (tier > bestTier || (tier == bestTier && value > bestValue)) {
                        best = o;
                        bestFit = fit;
                        bestValue = value;
                        bestTier = tier;
                    }
                }
                if (best == null) {
                    break;
                }
                int room = bag.stackRoom.getOrDefault(best.itemId, 0);
                int fromRoom = Math.min(room, bestFit);
                int fresh = bestFit - fromRoom;
                int slots = (fresh + best.stackable - 1) / best.stackable;
                take(picks, bag, bagIndex, best, bestFit, slots);
            }
        }
        return picks;
    }

    private static int cap(Bag bag, Offer o) {
        if (o.maxCount <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, o.maxCount - bag.owned.getOrDefault(o.itemId, 0));
    }

    private static void take(List<Pick> picks, Bag bag, int bagIndex, Offer o, int count, int slots) {
        int room = bag.stackRoom.getOrDefault(o.itemId, 0);
        int fromRoom = Math.min(room, count);
        int fresh = count - fromRoom;
        int leftover = slots * o.stackable - fresh;
        bag.stackRoom.put(o.itemId, room - fromRoom + Math.max(0, leftover));
        bag.freeSlots -= slots;
        bag.owned.merge(o.itemId, count, Integer::sum);
        o.count -= count;
        picks.add(new Pick(o.corpse, o.slot, o.itemId, count, bagIndex));
    }

    private static void scan(World world, Player owner) {
        GameMap map = world.map(owner.mapId, owner.instanceId);
        List<Creature> corpses = new ArrayList<>();
        for (Creature c : map.creaturesNear(owner, RANGE)) {
            if (c == null || !c.lootable || c.alive() || c.taggedBy != owner.guid || c.shared != null
                    || c.guid == owner.lootGuid) {
                continue;
            }
            if (dist(owner, c) > RANGE) {
                continue;
            }
            corpses.add(c);
        }
        corpses.sort(Comparator.comparingLong(c -> c.guid));
        List<Player> who = recipients(owner);
        for (Creature c : corpses) {
            Set<Integer> waiting = shareBound(world, owner, map, c, who);
            shareQuestItems(world, owner, map, c, who);
            takeCorpse(world, owner, map, c, who, waiting);
        }
        for (Creature c : corpses) {
            if (c.lootItems.isEmpty() && c.lootGold == 0) {
                c.lootable = false;
                CreatureSight.lootable(world, c, owner.instanceId);
                CorpseSkin.looted(world, c, owner.instanceId);
            }
        }
    }

    /**
     * Gear that binds to whoever picks it up goes to the one that it helps most, before the player gets the rest. What helps the player
     * most stays on the corpse, because that is a choice of the player.
     *
     * @return the slots that wait for the player
     */
    private static Set<Integer> shareBound(World world, Player owner, GameMap map, Creature c, List<Player> who) {
        Set<Integer> waiting = new HashSet<>();
        for (LootSlot line : Deviation.COMPANION_UPGRADES.on() ? List.copyOf(c.lootItems) : List.<LootSlot>of()) {
            ItemTemplate t = world.objectMgr.item(line.itemId());
            if (t == null || !ItemBinding.bindsWhenPickedUp(t) || t.inventoryType == 0 || anyoneNeeds(world, who, t.entry)) {
                continue;
            }
            Item sample = new Item(0, t.entry);
            ItemStore.fill(sample, t);
            Player best = null;
            double most = 0;
            for (Player p : who) {
                boolean room = !choose(List.of(Offer.of(0, line, t, false)), List.of(Bag.of(p, world))).isEmpty();
                double gain = room || p == owner ? CompanionUpgrades.gain(world, owner, p, sample) : 0;
                if (gain > most) {
                    best = p;
                    most = gain;
                }
            }
            if (best == owner) {
                waiting.add(line.slot());
                if (c.lootOffered.add(line.slot())) {
                    say(owner, t.name + " is an upgrade for you. It stays on the corpse.");
                }
            } else if (best != null) {
                store(world, owner, map, c, best, new Pick(0, line.slot(), t.entry, line.count(), 0));
                world.characters.save(best);
            }
        }
        return waiting;
    }

    /** Each to the next one in turn who still needs it. With full bags it stays on the corpse. */
    private static void shareQuestItems(World world, Player owner, GameMap map, Creature c, List<Player> who) {
        for (LootSlot line : List.copyOf(c.lootItems)) {
            Offer offer = Offer.of(0, line, world.objectMgr.item(line.itemId()), true);
            for (int i = 0; i < who.size(); i++) {
                int at = Math.floorMod(owner.questLootTurn + i, who.size());
                Player next = who.get(at);
                if (!needsQuest(world, next, line.itemId())) {
                    continue;
                }
                List<Pick> picks = choose(List.of(offer), List.of(Bag.of(next, world)));
                if (!picks.isEmpty() && store(world, owner, map, c, next, picks.get(0))) {
                    owner.questLootTurn = at + 1;
                    save(world, owner, next);
                    break;
                }
            }
        }
    }

    /** The money and the rest: to the player, and to the companions what the player cannot carry. */
    private static void takeCorpse(World world, Player owner, GameMap map, Creature c, List<Player> who,
                                   Set<Integer> waiting) {
        if (c.lootGold > 0) {
            int copper = c.lootGold;
            c.lootGold = 0;
            owner.setMoney(owner.money + copper);
            Broadcaster.ownValues(owner, UpdateFields.PLAYER_FIELD_COINAGE);
            say(owner, owner.name + " loots " + copper + " copper.");
        }
        List<Offer> offers = new ArrayList<>();
        for (LootSlot line : c.lootItems) {
            ItemTemplate t = world.objectMgr.item(line.itemId());
            boolean another = t != null && t.maxCount > 0 && ItemStore.carried(owner, line.itemId()) >= t.maxCount;
            if (!another && !waiting.contains(line.slot()) && !anyoneNeeds(world, who, line.itemId())) {
                offers.add(Offer.of(0, line, t, false));
            }
        }
        Set<Player> stored = new HashSet<>();
        for (Pick pick : choose(offers, who.stream().map(p -> Bag.of(p, world)).toList())) {
            Player dest = who.get(pick.bag);
            if (store(world, owner, map, c, dest, pick)) {
                stored.add(dest);
            }
        }
        stored.forEach(p -> save(world, owner, p));
    }

    private static void save(World world, Player owner, Player dest) {
        if (dest != owner) {
            world.characters.save(dest);
        }
    }

    /** @return false when it did not fit */
    private static boolean store(World world, Player owner, GameMap map, Creature c, Player dest, Pick pick) {
        List<StoredItem> got = world.objectMgr.storeNewItem(
                dest, pick.itemId, pick.count, world::nextItemGuid, propertyOf(c, pick.slot));
        int added = 0;
        for (StoredItem st : got) {
            added += st.added();
        }
        if (added <= 0) {
            return false;
        }
        consume(c, pick.slot, added);
        for (StoredItem st : got) {
            CompanionUpgrades.got(owner, dest, st.item());
        }
        String qty = added > 1 ? " x" + added : "";
        say(owner, dest.name + " loots " + nameOf(world, pick.itemId) + qty + ".");
        if (dest == owner && owner.session != null) {
            sendBagUpdate(owner, got, added);
            world.content.itemAddedQuestCheck(owner, map, pick.itemId, added, owner.session::send);
        } else {
            world.content.itemAddedQuestCheck(dest, map, pick.itemId, added, (op, bytes) -> { });
            if (owner.session != null) {
                world.content.itemAddedQuestCheck(owner, map, pick.itemId, added, owner.session::send);
            }
        }
        return true;
    }

    private static boolean anyoneNeeds(World world, List<Player> who, int itemId) {
        for (Player p : who) {
            if (needsQuest(world, p, itemId)) {
                return true;
            }
        }
        return false;
    }

    private static void sendBagUpdate(Player owner, List<StoredItem> stored, int added) {
        WorldSession s = owner.session;
        Item it = stored.get(0).item();
        int total = 0;
        for (Item x : owner.items.values()) {
            if (x.entry == it.entry) {
                total += x.count;
            }
        }
        boolean anyCreated = false;
        for (StoredItem st : stored) {
            if (st.created()) {
                anyCreated = true;
                StoredItemAnnounce.send(owner, st.item(), s::send);
            } else {
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(st.item(), UpdateFields.ITEM_FIELD_STACK_COUNT));
                s.send(stack.opcode(), stack.payload());
            }
        }
        int pushSlot = anyCreated ? stored.get(stored.size() - 1).item().slot : 0xFFFFFFFF;
        s.send(Opcodes.SMSG_ITEM_PUSH_RESULT, Content.encodePush(owner, it, added, 0, total, pushSlot));
    }

    private static List<Player> recipients(Player owner) {
        List<Player> who = new ArrayList<>();
        who.add(owner);
        for (org.tbc.world.companion.Companion c : owner.companions) {
            if (c != null && c.snapshot() != null) {
                who.add(c.snapshot());
            }
        }
        return who;
    }

    private static boolean needsQuest(World world, Player owner, int itemId) {
        if (itemId <= 0) {
            return false;
        }
        for (int slot = 0; slot < owner.questLogId.length; slot++) {
            int questId = owner.questLogId[slot];
            if (questId == 0 || owner.questLogState[slot] == Content.QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestTemplate q = world.objectMgr.quest(questId);
            if (q == null) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                if (q.reqItemId(i) == itemId && owner.questLogItemCount[slot][i] < q.reqItemCount(i)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int propertyOf(Creature c, int slot) {
        return c.lootItems.stream().filter(it -> it.slot() == slot).mapToInt(LootSlot::property).findFirst().orElse(0);
    }

    private static void consume(Creature c, int slot, int taken) {
        for (int i = 0; i < c.lootItems.size(); i++) {
            LootSlot line = c.lootItems.get(i);
            if (line.slot() != slot) {
                continue;
            }
            int left = line.count() - taken;
            c.lootItems.remove(i);
            if (left > 0) {
                c.lootItems.add(i, new LootSlot(line.slot(), line.itemId(), left, line.displayId(),
                        line.property(), line.seed()));
            }
            return;
        }
    }

    private static String nameOf(World world, int itemId) {
        ItemTemplate t = world.objectMgr.item(itemId);
        if (t == null || t.name == null || t.name.isEmpty()) {
            return Integer.toString(itemId);
        }
        return t.name;
    }

    private static void say(Player owner, String msg) {
        if (owner.session == null || msg == null || msg.isEmpty()) {
            return;
        }
        owner.session.send(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(0, 0, 0, 0, msg, 0));
    }

    private static float dist(Player owner, Creature c) {
        float dx = c.x - owner.x;
        float dy = c.y - owner.y;
        float dz = c.z - owner.z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static final class Offer {
        final int corpse;
        final int slot;
        final int itemId;
        int count;
        final int quality;
        final int sellPrice;
        final int stackable;
        final int maxCount;
        final boolean quest;

        Offer(int corpse, int slot, int itemId, int count, int quality, int sellPrice,
                int stackable, int maxCount, boolean quest) {
            this.corpse = corpse;
            this.slot = slot;
            this.itemId = itemId;
            this.count = count;
            this.quality = quality;
            this.sellPrice = sellPrice;
            this.stackable = Math.max(1, stackable);
            this.maxCount = maxCount;
            this.quest = quest;
        }

        static Offer of(int corpse, LootSlot line, ItemTemplate t, boolean quest) {
            int quality = t == null ? 0 : t.quality;
            int sell = t == null ? 0 : t.sellPrice;
            int stack = t == null ? 1 : t.stackable;
            int max = t == null ? 0 : t.maxCount;
            return new Offer(corpse, line.slot(), line.itemId(), line.count(), quality, sell, stack, max, quest);
        }

        Offer copy() {
            return new Offer(corpse, slot, itemId, count, quality, sellPrice, stackable, maxCount, quest);
        }
    }

    public static final class Bag {
        int freeSlots;
        final Map<Integer, Integer> stackRoom = new HashMap<>();
        final Map<Integer, Integer> owned = new HashMap<>();

        public static Bag of(Player p, World world) {
            Bag bag = new Bag();
            bag.freeSlots = 0;
            for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
                Item it = p.itemAt(0, s);
                if (it == null) {
                    bag.freeSlots++;
                    continue;
                }
                bag.owned.merge(it.entry, it.count, Integer::sum);
                ItemTemplate t = world.objectMgr.item(it.entry);
                int max = t == null ? 1 : Math.max(1, t.stackable);
                int space = max - it.count;
                if (space > 0) {
                    bag.stackRoom.merge(it.entry, space, Integer::sum);
                }
            }
            return bag;
        }

        public static Bag empty(int slots) {
            Bag bag = new Bag();
            bag.freeSlots = slots;
            return bag;
        }
    }

    public record Pick(int corpse, int slot, int itemId, int count, int bag) {}
}
