package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.AreaLoot;
import org.tbc.world.loot.LootRoll;
import org.tbc.world.loot.SharedLoot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1000 to 1012: what an enemy leaves for a group. */
class GroupLootTest extends NpcScriptFixture {
    private static final int GREY = 95_001;
    private static final int GREEN = 95_002;
    private static final int PLATE = 95_003;
    private static final int LETTER = 95_004;
    private static final int TOKEN = 95_005;
    private static final int QUEST = 9_501;
    private static final int ONE_EACH = 0x800;
    /** LootSlotType. */
    private static final int NORMAL = 0;
    private static final int VIEW = 1;
    private static final int MASTER = 2;
    private static final int OWNER = 4;

    /** One line in the loot window. */
    private record Line(int slot, int item, int type) {
    }

    private record Window(int gold, List<Line> lines) {
    }

    private final List<WowClientDouble> mates = new ArrayList<>();

    @BeforeEach
    void group() {
        world.addSession(client.session());
        item(GREY, 0);
        item(GREEN, 2);
        item(PLATE, 2).allowableClass = 2;
        item(LETTER, 1);
        item(TOKEN, 1).flags = ONE_EACH;
        world.objectMgr.quests.put(QUEST, new QuestTemplate(QUEST, "Letters", 1, 0, 0, "", "", 0, 0, LETTER, 5));
        for (int i = 0; i < 2; i++) {
            String name = i == 0 ? "Matea" : "Mateb";
            WowClientDouble c = enter(new World.Account(i + 10, name.toUpperCase(), new byte[40], 3, 1, "Win", "x86"), name, 1);
            world.addSession(c.session());
            client.groupInvite(world, name);
            c.groupAccept(world);
            mates.add(c);
        }
        everyone().forEach(WowClientDouble::clear);
    }

    private ItemTemplate item(int entry, int quality) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Item " + entry;
        t.quality = quality;
        t.stackable = 1;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    private List<WowClientDouble> everyone() {
        return List.of(client, mates.get(0), mates.get(1));
    }

    private static Player who(WowClientDouble c) {
        return c.session().player();
    }

    private void method(int method, Player master, int threshold) {
        WowBuffer out = new WowBuffer(16);
        out.putU32(method);
        out.putU64(master.guid);
        out.putU32(threshold);
        client.handle(world, Opcodes.CMSG_LOOT_METHOD, out.array());
    }

    private Creature kill(int... items) {
        return killFor(0, Arrays.stream(items).mapToObj(i -> new LootRow(i, 100f, 1, 1)).toArray(LootRow[]::new));
    }

    private Creature killFor(int gold, LootRow... rows) {
        Creature foe = npc(MONSTER, 2);
        foe.level = 1;
        foe.taggedBy = p.guid;
        world.objectMgr.creatureLoot.put(foe.entry, List.of(rows));
        foe.setHealth(0);
        world.onCreatureKilledBySpell(p, foe);
        foe.lootGold = gold;
        return foe;
    }

    private Window open(WowClientDouble c, Creature foe) {
        c.clear();
        c.loot(world, foe.guid);
        if (!c.saw(Opcodes.SMSG_LOOT_RESPONSE)) {
            assertTrue(c.saw(Opcodes.SMSG_LOOT_RELEASE_RESPONSE), "a window that stays closed says so");
            return null;
        }
        WowBuffer in = new WowBuffer(c.payload(Opcodes.SMSG_LOOT_RESPONSE));
        assertEquals(foe.guid, in.getU64());
        in.getU8();
        int gold = in.getU32();
        List<Line> lines = new ArrayList<>();
        for (int i = in.getU8(); i > 0; i--) {
            int slot = in.getU8();
            int entry = in.getU32();
            in.getU32();
            in.getU32();
            in.getU32();
            in.getU32();
            lines.add(new Line(slot, entry, in.getU8()));
        }
        assertEquals(0, in.remaining());
        return new Window(gold, lines);
    }

    private void vote(WowClientDouble c, Creature foe, int slot, int kind) {
        WowBuffer out = new WowBuffer(13);
        out.putU64(foe.guid);
        out.putU32(slot);
        out.putU8(kind);
        c.handle(world, Opcodes.CMSG_LOOT_ROLL, out.array());
    }

    private static int has(WowClientDouble c, int entry) {
        return who(c).items.values().stream().filter(i -> i.entry == entry).mapToInt(i -> i.count).sum();
    }

    private static List<byte[]> all(WowClientDouble c, int opcode) {
        return IntStream.range(0, c.opcodes.size()).filter(i -> c.opcodes.get(i) == opcode)
                .mapToObj(i -> c.payloads.get(i)).toList();
    }

    private boolean glitters(WowClientDouble c, Creature foe) {
        return (c.valuesField(foe.guid, UpdateFields.UNIT_DYNAMIC_FLAGS) & 1) != 0;
    }

    /** TP-SL34-1000. */
    @Test
    void everyCorpseIsTheTurnOfTheNext() {
        List<Creature> corpses = List.of(kill(GREY), kill(GREY), kill(GREY), kill(GREY));
        assertEquals(new Line(0, GREY, NORMAL), open(client, corpses.get(0)).lines().get(0));
        assertNull(open(mates.get(0), corpses.get(0)), "it is not the turn of this one");
        for (int i = 0; i < 4; i++) {
            WowClientDouble turn = everyone().get(i % 3);
            assertEquals(1, open(turn, corpses.get(i)).lines().size());
        }
        client.autostoreLootItem(world, 0);
        assertEquals(1, has(client, GREY));
        assertEquals(0, corpses.get(3).lootItems.size());
        assertFalse(corpses.get(3).lootable);
    }

    /** TP-SL34-1001. */
    @Test
    void whatTheTurnLeavesIsForEveryone() {
        Creature foe = kill(GREY);
        assertTrue(glitters(client, foe));
        assertFalse(glitters(mates.get(1), foe));
        open(client, foe);
        client.lootRelease(world, foe.guid);
        assertTrue(glitters(mates.get(1), foe));
        open(mates.get(1), foe);
        mates.get(1).autostoreLootItem(world, 0);
        assertEquals(1, has(mates.get(1), GREY));
        assertTrue(client.saw(Opcodes.SMSG_ITEM_PUSH_RESULT), "the others read who got it");
        assertFalse(glitters(client, foe));
    }

    /** TP-SL34-1002. */
    @Test
    void theHighestNeedWinsAndGetsTheItem() {
        for (int round = 0; round < 20; round++) {
            everyone().forEach(c -> who(c).items.clear());
            Creature foe = kill(GREEN);
            assertEquals(VIEW, open(mates.get(0), foe).lines().get(0).type(), "nobody takes it while it is rolled for");
            mates.get(0).autostoreLootItem(world, 0);
            assertEquals(0, has(mates.get(0), GREEN));
            everyone().forEach(c -> assertTrue(c.saw(Opcodes.SMSG_LOOT_START_ROLL)));
            everyone().forEach(WowClientDouble::clear);
            vote(client, foe, 0, LootRoll.GREED);
            vote(mates.get(0), foe, 0, LootRoll.NEED);
            assertFalse(client.saw(Opcodes.SMSG_LOOT_ROLL_WON));
            vote(mates.get(1), foe, 0, LootRoll.NEED);

            WowBuffer won = new WowBuffer(client.payload(Opcodes.SMSG_LOOT_ROLL_WON));
            assertEquals(foe.guid, won.getU64());
            won.getU32();
            assertEquals(GREEN, won.getU32());
            won.getU64();
            long winner = won.getU64();
            int number = won.getU8();
            assertEquals(LootRoll.NEED, won.getU8());
            List<Integer> needs = all(client, Opcodes.SMSG_LOOT_ROLL).stream().filter(b -> b[33] == LootRoll.NEED)
                    .map(b -> b[32] & 0xFF).toList();
            assertEquals(2, needs.size());
            assertEquals(needs.stream().max(Integer::compare).orElseThrow(), number);
            assertEquals(0, has(client, GREEN), "need goes before greed");
            assertEquals(1, has(who(mates.get(0)).guid == winner ? mates.get(0) : mates.get(1), GREEN));
            assertEquals(1, has(mates.get(0), GREEN) + has(mates.get(1), GREEN));
            assertFalse(foe.lootable);
        }
    }

    /** TP-SL34-1003. */
    @Test
    void aRollEndsAfterAMinuteWithoutWhoSaysNothing() {
        Creature foe = kill(GREEN);
        open(client, foe);
        vote(mates.get(1), foe, 0, LootRoll.GREED);
        run(30_000);
        assertEquals(0, has(mates.get(1), GREEN));
        run(31_000);
        assertEquals(1, has(mates.get(1), GREEN));

        Creature gone = kill(GREEN);
        open(client, gone);
        mates.get(0).session().logout(world, true);
        vote(client, gone, 0, LootRoll.PASS);
        vote(mates.get(1), gone, 0, LootRoll.GREED);
        assertEquals(2, has(mates.get(1), GREEN), "nobody waits for who is not there");
    }

    /** TP-SL34-1004. */
    @Test
    void whatEveryonePassesOnIsForWhoComesFirst() {
        Creature foe = kill(GREEN);
        open(client, foe);
        everyone().forEach(c -> vote(c, foe, 0, LootRoll.PASS));
        assertTrue(mates.get(0).saw(Opcodes.SMSG_LOOT_ALL_PASSED));
        assertEquals(new Line(0, GREEN, NORMAL), open(mates.get(1), foe).lines().get(0));
        mates.get(1).autostoreLootItem(world, 0);
        assertEquals(1, has(mates.get(1), GREEN));
        assertTrue(client.saw(Opcodes.SMSG_LOOT_REMOVED), "it leaves the open window of the others");
    }

    /** TP-SL34-1005. */
    @Test
    void needBeforeGreedAsksForSomebodyWhoCanUseIt() {
        method(SharedLoot.NEED_BEFORE_GREED, p, 2);
        who(mates.get(1)).clazz = 2;
        Creature foe = kill(PLATE);
        open(client, foe);
        assertEquals(LootRoll.MASK_ALL & ~(1 << LootRoll.NEED), mask(client));
        assertEquals(LootRoll.MASK_ALL, mask(mates.get(1)));
    }

    private static int mask(WowClientDouble c) {
        return c.payload(Opcodes.SMSG_LOOT_START_ROLL)[28];
    }

    /** TP-SL34-1006. */
    @Test
    void theMasterGivesWhatIsGood() {
        method(SharedLoot.MASTER_LOOT, p, 2);
        Creature foe = kill(GREY, GREEN);
        assertEquals(List.of(new Line(0, GREY, OWNER), new Line(1, GREEN, MASTER)), open(client, foe).lines());
        assertEquals(3, client.payload(Opcodes.SMSG_LOOT_MASTER_LIST)[0], "who can get it");
        client.lootRelease(world, foe.guid);
        assertEquals(List.of(new Line(0, GREY, OWNER)), open(mates.get(0), foe).lines());

        give(mates.get(0), foe, 1, who(mates.get(0)));
        assertEquals(SharedLoot.NOT_YOURS, mates.get(0).payload(Opcodes.SMSG_LOOT_RESPONSE)[9]);
        world.objectMgr.items.get(GREEN).maxCount = 1;
        world.objectMgr.storeNewItem(who(mates.get(0)), GREEN, 1, world::nextItemGuid);
        give(client, foe, 1, who(mates.get(0)));
        assertEquals(SharedLoot.MASTER_UNIQUE, client.payload(Opcodes.SMSG_LOOT_RESPONSE)[9]);
        give(client, foe, 1, who(mates.get(1)));
        assertEquals(1, has(mates.get(1), GREEN));
        give(client, foe, 1, who(mates.get(1)));
        assertEquals(SharedLoot.MASTER_OTHER, client.payload(Opcodes.SMSG_LOOT_RESPONSE)[9], "it is gone");
    }

    private void give(WowClientDouble from, Creature foe, int slot, Player to) {
        WowBuffer out = new WowBuffer(17);
        out.putU64(foe.guid);
        out.putU8(slot);
        out.putU64(to.guid);
        from.handle(world, Opcodes.CMSG_LOOT_MASTER_GIVE, out.array());
    }

    /** TP-SL34-1007. */
    @Test
    void whoWasNearSharesTheMoney() {
        who(mates.get(1)).relocate(p.x + 500, p.y, p.z, 0);
        Creature foe = killFor(101, new LootRow(GREY, 100f, 1, 1));
        everyone().forEach(c -> who(c).setMoney(0));
        assertEquals(101, open(mates.get(0), foe).gold());
        mates.get(0).lootMoney(world);
        assertEquals(List.of(50, 50, 0), everyone().stream().map(c -> who(c).money).toList());
        assertEquals(50, WowClientDouble.u32le(client.payload(Opcodes.SMSG_LOOT_MONEY_NOTIFY), 0));
        assertEquals(50, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_COINAGE));
        assertNull(open(mates.get(1), foe), "too far away for any of it");

        method(SharedLoot.FREE_FOR_ALL, p, 2);
        Creature free = killFor(40, new LootRow(GREEN, 100f, 1, 1));
        assertEquals(new Line(0, GREEN, OWNER), open(mates.get(0), free).lines().get(0), "first come, first served");
        mates.get(0).lootMoney(world);
        assertEquals(90, who(mates.get(0)).money);
    }

    /** TP-SL34-1008. */
    @Test
    void questItemsAreForWhoNeedsThem() {
        LootRow letter = new LootRow(LETTER, 100f, 1, 1, true);
        assertNull(open(client, killFor(0, letter)), "nobody has the quest");
        need(mates.get(1));
        Creature foe = killFor(0, letter);
        assertNull(open(client, foe));
        assertEquals(new Line(0, LETTER, OWNER), open(mates.get(1), foe).lines().get(0));
        mates.get(1).autostoreLootItem(world, 0);
        assertEquals(1, has(mates.get(1), LETTER));

        need(client);
        world.objectMgr.items.get(LETTER).flags = ONE_EACH;
        Creature both = killFor(0, letter);
        open(client, both);
        client.autostoreLootItem(world, 0);
        assertEquals(1, has(client, LETTER));
        assertTrue(both.lootable, "there is one for each");
        open(mates.get(1), both);
        mates.get(1).autostoreLootItem(world, 0);
        assertEquals(2, has(mates.get(1), LETTER));
        assertFalse(both.lootable);
    }

    private void need(WowClientDouble c) {
        who(c).questLogId[0] = QUEST;
    }

    /** TP-SL34-1009. */
    @Test
    void aWinnerWithFullBagsKeepsTheRight() {
        Creature foe = kill(GREEN);
        open(client, foe);
        WowClientDouble winner = mates.get(0);
        while (world.objectMgr.storeNewItem(who(winner), GREY, 1, world::nextItemGuid).size() > 0) {
            assertTrue(who(winner).items.size() < 100);
        }
        vote(winner, foe, 0, LootRoll.NEED);
        vote(client, foe, 0, LootRoll.PASS);
        vote(mates.get(1), foe, 0, LootRoll.PASS);
        assertTrue(winner.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        assertNull(open(client, foe));
        who(winner).items.values().removeIf(i -> i.entry == GREY);
        open(winner, foe);
        winner.autostoreLootItem(world, 0);
        assertEquals(1, has(winner, GREEN));
    }

    /** TP-SL34-1010. */
    @Test
    void aKillCountsForTheQuestOfEveryoneNear() {
        Creature foe = npc(MONSTER, 2);
        world.objectMgr.quests.put(QUEST + 1, new QuestTemplate(QUEST + 1, "Slay", 1, 0, 0, "", "", foe.entry, 3));
        everyone().forEach(c -> who(c).questLogId[0] = QUEST + 1);
        who(mates.get(1)).relocate(p.x + 500, p.y, p.z, 0);
        foe.taggedBy = p.guid;
        foe.setHealth(0);
        world.onCreatureKilledBySpell(p, foe);
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
        assertTrue(mates.get(0).saw(Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
        assertFalse(mates.get(1).saw(Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
    }

    /** TP-SL34-1011. */
    @Test
    void companionsLeaveAloneWhatTheGroupShares() {
        world.characters.save(world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        world.companions.summon(world, p, "Alt");
        Creature foe = kill(GREEN);
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(1, foe.lootItems.size());
        mates.forEach(c -> who(c).relocate(p.x + 500, p.y, p.z, 0));
        Creature own = kill(GREEN);
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(0, own.lootItems.size(), "nobody else was near");
    }

    /** TP-SL34-1012. */
    @Test
    void whoSkinsMayTakeTheHide() {
        Creature foe = kill();
        world.objectMgr.skinning.lootIdByEntry.put(foe.entry, 77);
        world.objectMgr.skinning.rows.put(77, List.of(new LootRow(GREY, 100f, 1, 1)));
        foe.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_SKINNABLE);
        spell(BOLT + 50, org.tbc.world.spell.SpellEngine.EFFECT_SKINNING, 0, 0);
        WowClientDouble mate = mates.get(0);
        who(mate).spells.add(BOLT + 50);
        mate.castSpell(world, BOLT + 50, 1, foe.guid);
        mate.autostoreLootItem(world, 0);
        assertEquals(1, has(mate, GREY));
    }
}
