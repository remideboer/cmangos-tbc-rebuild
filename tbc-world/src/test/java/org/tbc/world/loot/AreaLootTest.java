package org.tbc.world.loot;

import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.Deviation;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.loot.AreaLoot.Bag;
import org.tbc.world.loot.AreaLoot.Offer;
import org.tbc.world.loot.AreaLoot.Pick;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

class AreaLootTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void chooseWhenThreeSlotsShouldKeepGreenWhiteAndRichestGrey() {
        List<Offer> offers = List.of(
                offer(0, 1, 2, 1, 5, 1),
                offer(1, 2, 1, 1, 4, 1),
                offer(2, 3, 0, 1, 50, 1),
                offer(3, 4, 0, 1, 10, 1),
                offer(4, 5, 0, 1, 9, 1),
                offer(5, 6, 0, 1, 8, 1),
                offer(6, 7, 0, 1, 7, 1));
        List<Pick> picks = AreaLoot.choose(offers, List.of(Bag.empty(3)));
        assertEquals(List.of(1, 2, 3), ids(picks));
    }

    @Test
    void chooseWhenGreysStackShouldPreferTheHigherStackedValue() {
        Offer pile = offer(0, 10, 0, 5, 30, 20);
        Offer rich = offer(1, 11, 0, 1, 100, 1);
        List<Pick> picks = AreaLoot.choose(List.of(pile, rich), List.of(Bag.empty(1)));
        assertEquals(1, picks.size());
        assertEquals(10, picks.get(0).itemId());
        assertEquals(5, picks.get(0).count());
    }

    @Test
    void chooseWhenQuestItemNeedsASlotShouldBeatAGreen() {
        Offer green = offer(0, 1, 2, 1, 500, 1);
        Offer quest = new Offer(0, 0, 2, 1, 0, 1, 1, 0, true);
        List<Pick> picks = AreaLoot.choose(List.of(green, quest), List.of(Bag.empty(1)));
        assertEquals(2, picks.get(0).itemId());
    }

    @Test
    void chooseWhenOwnerFullShouldOverflowToTheNextBag() {
        Offer a = offer(0, 1, 2, 1, 5, 1);
        Offer b = offer(1, 2, 1, 1, 4, 1);
        Offer c = offer(2, 3, 0, 1, 3, 1);
        List<Pick> picks = AreaLoot.choose(List.of(a, b, c), List.of(Bag.empty(0), Bag.empty(1), Bag.empty(1)));
        assertEquals(2, picks.size());
        assertEquals(1, picks.get(0).itemId());
        assertEquals(1, picks.get(0).bag());
        assertEquals(2, picks.get(1).itemId());
        assertEquals(2, picks.get(1).bag());
    }

    @Test
    void chooseWhenStackRoomExistsShouldSpendNoSlot() {
        Bag bag = Bag.empty(0);
        bag.stackRoom.put(10, 5);
        List<Pick> picks = AreaLoot.choose(List.of(offer(0, 10, 0, 3, 1, 20)), List.of(bag));
        assertEquals(1, picks.size());
        assertEquals(3, picks.get(0).count());
        assertEquals(0, bag.freeSlots);
    }

    @Test
    void chooseWhenUniqueAlreadyOwnedShouldRefuse() {
        Bag bag = Bag.empty(3);
        bag.owned.put(8, 1);
        Offer unique = new Offer(0, 0, 8, 1, 4, 100, 1, 1, false);
        assertTrue(AreaLoot.choose(List.of(unique), List.of(bag)).isEmpty());
    }

    @Test
    void tickWhenTaggedCorpseWithinFifteenYardsShouldBagItAndSayLoots() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature near = corpse(owner, 10f, 4242);
        Creature far = corpse(owner, 16f, 4243);
        world.map(owner.mapId, owner.instanceId).add(near);
        world.map(owner.mapId, owner.instanceId).add(far);
        sink.ops.clear();
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        assertEquals(1, carried(owner, 4242));
        assertEquals(0, carried(owner, 4243));
        assertFalse(near.lootable);
        assertTrue(far.lootable);
        assertTrue(chatContains(sink, "loots"));
    }

    /** TP-SL34-1018 */
    @Test
    void tickWhenTheSettingIsOffShouldLeaveTheCorpse() {
        World world = World.inMemory();
        Player owner = login(world, "Owner").session.player();
        world.characters.save(world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        world.companions.summon(world, owner, "Alt");
        Creature near = corpse(owner, 2f, 4242);
        world.map(owner.mapId, owner.instanceId).add(near);
        Deviation.COMPANION_LOOT.set(false);
        try {
            AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        } finally {
            Deviation.reset();
        }
        assertEquals(0, carried(owner, 4242));
        assertTrue(near.lootable);
    }

    @Test
    void tickWhenNoCompanionShouldLeaveTheCorpse() {
        World world = World.inMemory();
        Sink sink = login(world, "Solo");
        Player owner = sink.session.player();
        Creature near = corpse(owner, 2f, 4242);
        world.map(owner.mapId, owner.instanceId).add(near);
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        assertEquals(0, carried(owner, 4242));
        assertTrue(near.lootable);
    }

    @Test
    void tickWhenTwoCorpsesShouldGiveTheNextQuestItemToTheCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        world.objectMgr.quests.put(88021, questNeeding(88021, 200));
        owner.companion.snapshot().questLogId[0] = 88021;
        Creature plain = corpse(owner, 2f, 100);
        Creature quest = corpse(owner, 3f, 200);
        world.map(owner.mapId, owner.instanceId).add(plain);
        world.map(owner.mapId, owner.instanceId).add(quest);
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        assertEquals(1, carried(owner, 100));
        assertEquals(0, carried(owner, 200));
        assertEquals(1, carried(owner.companion.snapshot(), 200));
        assertEquals(1, owner.companion.snapshot().questLogItemCount[0][0]);
    }

    /** TP-SL34-1334: no turns any more. */
    @Test
    void tickWhenManyCorpsesShouldGiveThemAllToTheOwner() {
        World world = World.inMemory();
        Player owner = login(world, "Owner").session.player();
        Player alt = companion(world, owner);
        int purse = owner.money;
        int altPurse = alt.money;
        for (int i = 0; i < 4; i++) {
            Creature c = corpse(owner, 2f + i, 4242 + i);
            c.lootGold = 10;
            world.map(owner.mapId, owner.instanceId).add(c);
        }
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        for (int i = 0; i < 4; i++) {
            assertEquals(1, carried(owner, 4242 + i));
            assertEquals(0, carried(alt, 4242 + i));
        }
        assertEquals(purse + 40, owner.money);
        assertEquals(altPurse, alt.money);
    }

    /** TP-SL34-1335 */
    @Test
    void tickWhenTheBagsOfTheOwnerAreFullShouldLetTheCompanionCarry() {
        World world = World.inMemory();
        Player owner = login(world, "Owner").session.player();
        Player alt = companion(world, owner);
        for (int slot = owner.firstFreeBagSlot(); slot >= 0; slot = owner.firstFreeBagSlot()) {
            Item it = new Item(world.nextItemGuid(), 9_000 + slot);
            it.slot = slot;
            it.count = 1;
            owner.items.put(org.tbc.world.entity.Guid.low(it.guid), it);
            owner.setGuid(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2, it.guid);
        }
        Creature near = corpse(owner, 2f, 4242);
        near.lootGold = 10;
        int purse = owner.money;
        world.map(owner.mapId, owner.instanceId).add(near);
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        assertEquals(0, carried(owner, 4242));
        assertEquals(1, carried(alt, 4242));
        assertEquals(purse + 10, owner.money);
        assertFalse(near.lootable);
    }

    /** TP-SL34-1336: the items of the whole group count for the quest; who needs them picks them up by turns. */
    @Test
    void tickWhenOwnerAndCompanionNeedAQuestItemShouldServeBoth() {
        World world = World.inMemory();
        Player owner = login(world, "Owner").session.player();
        Player alt = companion(world, owner);
        world.objectMgr.quests.put(88021, questNeeding(88021, 200, 2));
        owner.questLogId[0] = 88021;
        alt.questLogId[0] = 88021;
        for (int i = 0; i < 2; i++) {
            Creature c = corpse(owner, 2f + i, 200);
            c.guid += 1_000 + i;
            world.map(owner.mapId, owner.instanceId).add(c);
        }
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        assertEquals(1, carried(owner, 200));
        assertEquals(1, carried(alt, 200));
    }

    private static Player companion(World world, Player owner) {
        world.characters.save(world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        world.companions.summon(world, owner, "Alt");
        return owner.companion.snapshot();
    }

    /** TP-SL34-1337 */
    @Test
    void tickWhenOnlyACompanionNeedsTheQuestItemShouldGiveItAtOnce() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        world.objectMgr.quests.put(88021, questNeeding(88021, 200));
        owner.companion.snapshot().questLogId[0] = 88021;
        Creature quest = corpse(owner, 2f, 200);
        world.map(owner.mapId, owner.instanceId).add(quest);
        AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        assertEquals(0, carried(owner, 200));
        assertEquals(1, carried(owner.companion.snapshot(), 200));
        assertFalse(quest.lootable);
    }

    @Test
    void tickWhenQuestItemIsForALaterSlotShouldReachThatCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "One", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Two", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Three", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "One", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Two", 1));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Three", 2));
        world.objectMgr.quests.put(88021, questNeeding(88021, 200));
        owner.companions[2].snapshot().questLogId[0] = 88021;
        Creature quest = corpse(owner, 2f, 200);
        world.map(owner.mapId, owner.instanceId).add(quest);
        for (int i = 0; i < 4 && carried(owner.companions[2].snapshot(), 200) == 0; i++) {
            AreaLoot.tick(world, owner, AreaLoot.INTERVAL_MS);
        }
        assertEquals(0, carried(owner, 200));
        assertEquals(0, carried(owner.companions[0].snapshot(), 200));
        assertEquals(1, carried(owner.companions[2].snapshot(), 200));
    }

    private static QuestTemplate questNeeding(int questId, int itemId) {
        return questNeeding(questId, itemId, 1);
    }

    private static QuestTemplate questNeeding(int questId, int itemId, int count) {
        return new QuestTemplate(questId, "Loot", 1, 0, 0, "", "",
                0, 0, itemId, count,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
    }

    private static Offer offer(int slot, int itemId, int quality, int count, int sell, int stack) {
        return new Offer(0, slot, itemId, count, quality, sell, stack, 0, false);
    }

    private static List<Integer> ids(List<Pick> picks) {
        List<Integer> ids = new ArrayList<>();
        for (Pick p : picks) {
            ids.add(p.itemId());
        }
        return ids;
    }

    private static Creature corpse(Player owner, float dx, int itemId) {
        Creature c = new Creature();
        c.guid = 0xF130000000000000L | itemId;
        c.mapId = owner.mapId;
        c.relocate(owner.x + dx, owner.y, owner.z, 0);
        c.setHealth(0);
        c.lootable = true;
        c.taggedBy = owner.guid;
        c.lootItems.add(new LootSlot(0, itemId, 1, 0));
        return c;
    }

    private static int carried(Player p, int entry) {
        int n = 0;
        for (Item it : p.items.values()) {
            if (it.entry == entry) {
                n += it.count;
            }
        }
        return n;
    }

    private static boolean chatContains(Sink sink, String text) {
        for (Map.Entry<Integer, byte[]> e : sink.last.entrySet()) {
            if (e.getKey() == Opcodes.SMSG_MESSAGECHAT && new String(e.getValue()).contains(text)) {
                return true;
            }
        }
        return false;
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new java.util.HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
