package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.Content;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.content.TaxiNode;
import org.tbc.world.content.TaxiRoutes;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.Condition;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.TaxiFlight;
import org.tbc.world.world.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-047..060: the script steps that reach AI events, mail, flights, map variables and spawn groups. */
class DbScriptWorldCommandsTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int STORMWIND_GUARD = 12;
    private static final int NPC = 6;
    private static final int OTHER_NPC = 103;
    private static final int SCRIPT = 77_100;
    private static final int TEXT = 5_100;
    private static final int GROUP = 900;
    private static final int STATE = 19_020;
    private static final int PATH = 520;
    private static final int LOST_CONTROL_IN_FLIGHT = 0x100004;

    private World world;
    private WowClientDouble client;
    private Player p;
    private GameMap map;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Script", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        map.creatures.values().stream().toList().forEach(map::remove);
        world.objectMgr.dbScriptData.random = bound -> 0;
        world.objectMgr.dbScriptData.put(new BroadcastText(TEXT, "To arms!", "", 0, 0, 0, 0));
    }

    /** TP-SL34-047 */
    @Test
    void aiEventAroundShouldReachTheCreaturesInRangeThatWaitForIt() {
        Creature sender = npc(OTHER_NPC, 3);
        Creature near = npc(NPC, 8);
        Creature far = npc(NPC, 60);
        answers(near, 5, OTHER_NPC, say());
        answers(far, 5, OTHER_NPC, say());
        add(35, 5, 30, 0, 0, 0, 0);
        run(sender, p);
        assertEquals(List.of(near.guid), speakers());
    }

    /** TP-SL34-047 */
    @Test
    void aiEventShouldPassByAnotherTypeAndAnotherSender() {
        Creature sender = npc(OTHER_NPC, 3);
        Creature otherType = npc(NPC, 5);
        Creature otherSender = npc(NPC, 6);
        answers(otherType, 6, 0, say());
        answers(otherSender, 5, 4_952, say());
        add(35, 5, 30, 0, 0, 0, 0);
        run(sender, p);
        assertEquals(List.of(), speakers());
    }

    /** TP-SL34-048 */
    @Test
    void aiEventWithoutRadiusShouldReachItsTargetOnly() {
        Creature sender = npc(OTHER_NPC, 3);
        Creature target = npc(NPC, 5);
        Creature bystander = npc(NPC, 6);
        answers(target, 6, 0, say());
        answers(bystander, 6, 0, say());
        answers(sender, 6, 0, say());
        add(35, 6, 0, 0, 0, 0, 0);
        run(sender, target);
        assertEquals(List.of(target.guid), speakers());
        run(sender, p);
        assertEquals(List.of(sender.guid), speakers(), "with a player as target the creature tells itself");
    }

    /** TP-SL34-049 */
    @Test
    void creatureShouldStartARelayScriptAndPassAnEventOn() {
        Creature first = npc(OTHER_NPC, 3);
        Creature second = npc(NPC, 6);
        world.objectMgr.dbScriptStore.add(step(SCRIPT + 1, 1, 5, 0, 0, 0, 0));
        world.objectMgr.dbScriptData.addTemplate(12, 1, SCRIPT + 1, 0);
        answers(first, 5, 0, new EventAi.Action(EventAi.ACTION_THROW_AI_EVENT, 6, 20, EventAi.TARGET_SELF));
        answers(second, 6, 0, new EventAi.Action(EventAi.ACTION_START_RELAY_SCRIPT, -12, EventAi.TARGET_EVENT_SENDER, 0));
        add(35, 5, 0, 0, 0, 0, 0);
        run(first, first);
        ticks(100);
        assertEquals(first.guid, after(client.payload(Opcodes.SMSG_EMOTE), 4).getU64(),
                "the relay runs with the sender of the event as its source");
    }

    /** TP-SL34-050 */
    @Test
    void mailFromAScriptShouldArriveWithItsTemplateMoneyAndItem() {
        Creature sender = npc(NPC, 3);
        world.objectMgr.dbScriptData.addMailLoot(103, new LootRow(Content.ITEM_WORN_SHORTSWORD, 100, 1, 1, false, 0));
        add(38, 103, 0, 250, 0, 0, 0);
        run(sender, p);
        assertTrue(client.saw(Opcodes.SMSG_RECEIVED_MAIL));
        client.handle(world, Opcodes.CMSG_GET_MAIL_LIST, new byte[8]);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_MAIL_LIST_RESULT));
        assertEquals(1, b.getU8());
        b.getU16();
        int mail = b.getU32();
        assertEquals(3, b.getU8());
        assertEquals(NPC, b.getU32());
        for (int i = 0; i < 4; i++) {
            b.getU32();
        }
        assertEquals(250, b.getU32());
        assertEquals(0x10, b.getU32());
        b.getFloat();
        assertEquals(103, b.getU32(), "the client takes subject and text from this MailTemplate.dbc row");
        assertEquals("", b.getCString());
        assertEquals(1, b.getU8());
        b.getU8();
        int item = b.getU32();
        assertEquals(Content.ITEM_WORN_SHORTSWORD, b.getU32());
        client.clear();
        WowBuffer take = new WowBuffer(16);
        take.putU64(1);
        take.putU32(mail);
        take.putU32(item);
        client.handle(world, Opcodes.CMSG_MAIL_TAKE_ITEM, take.array());
        assertTrue(client.sawCreateObject(Guid.HIGH_ITEM | item & 0xFFFFFFFFL), "the item appears in the bag at once");
    }

    /** TP-SL34-051 */
    @Test
    void delayedMailShouldStayAwayUntilItsTime() {
        add(38, 87, NPC, 0, 21_600, 0, 0);
        run(p, p);
        assertFalse(client.saw(Opcodes.SMSG_RECEIVED_MAIL));
        assertEquals(0, mails());
        world.advanceMs(21_601_000);
        world.tick(50);
        assertEquals(1, mails());
    }

    /** TP-SL34-052 */
    @Test
    void creaturesOfAWorldstateShouldComeWithItAndStayAwayAfterIt() {
        Creature guard = groupMember(700_001, 5);
        closeUntilState(0);
        assertFalse(client.sawCreateObject(guard.guid));
        ticks(1_000);
        assertFalse(guard.alive(), "the group waits for its variable");
        add(53, 0, 0, 0, STATE, 1, 0);
        run(p, p);
        ticks(1_000);
        assertTrue(guard.alive());
        assertTrue(client.sawCreateObject(guard.guid));
        world.objectMgr.dbScriptStore.add(step(SCRIPT + 1, 53, 0, 0, 0, STATE, 0));
        DbScripts.start(world, map, DbScriptStore.RELAY, SCRIPT + 1, p, p);
        ticks(1_000);
        assertTrue(guard.alive(), "without the despawn flag they finish their life");
        guard.setHealth(0);
        guard.corpseRemoved = true;
        guard.respawnAtMs = world.nowMs();
        ticks(1_000);
        assertFalse(guard.alive());
    }

    /** TP-SL34-053 */
    @Test
    void creaturesWithTheDespawnFlagShouldLeaveWithTheirWorldstate() {
        Creature guard = groupMember(700_002, 5);
        closeUntilState(8);
        add(53, 0, 0, 0, STATE, 1, 0);
        run(p, p);
        ticks(1_000);
        assertTrue(guard.alive());
        world.objectMgr.dbScriptStore.add(step(SCRIPT + 1, 53, 0, 0, 0, STATE, 0));
        client.clear();
        DbScripts.start(world, map, DbScriptStore.RELAY, SCRIPT + 1, p, p);
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        ticks(1_000);
        assertFalse(guard.alive());
    }

    /** TP-SL34-054 */
    @Test
    void flightShouldCarryThePlayerAlongTheRouteAndPutItDownAtTheEnd() {
        route(0);
        add(30, PATH, 0, 0, 0, 0, 0);
        float x = p.x;
        float y = p.y;
        float z = p.z;
        run(p, p);
        assertEquals(0, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTIVATETAXIREPLY), 0));
        assertEquals(LOST_CONTROL_IN_FLIGHT,
                client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & LOST_CONTROL_IN_FLIGHT);
        assertEquals(world.objectMgr.creature(NPC).display(),
                client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_MONSTER_MOVE));
        assertEquals(p.guid, b.getPackedGuid());
        assertEquals(x, b.getFloat());
        assertEquals(y, b.getFloat());
        assertEquals(z, b.getFloat());
        b.getU32();
        assertEquals(0, b.getU8());
        assertEquals(0x300, b.getU32());
        int duration = b.getU32();
        assertEquals(5_000, duration, 150, "160 yards at 32 yards a second");
        assertEquals(2, b.getU32(), "every point after the start, uncompressed");
        assertEquals(x + 80, b.getFloat());
        b.getFloat();
        b.getFloat();
        assertEquals(x + 160, b.getFloat());
        b.getFloat();
        b.getFloat();
        assertEquals(0, b.remaining());
        ticks(2_500);
        assertEquals(x + 80, p.x, 6, "the server moves along, so enemies and names on the way are right");
        client.clear();
        ticks(3_000);
        assertEquals(x + 162, p.x, 0.1);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & LOST_CONTROL_IN_FLIGHT);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(1, control(), "the player can walk again");
        assertNull(p.taxiRide);
    }

    /** TP-SL34-055 */
    @Test
    void flightShouldNotStartInCombatOrFarFromItsStart() {
        route(0);
        add(30, PATH, 0, 0, 0, 0, 0);
        p.inCombat = true;
        run(p, p);
        assertEquals(TaxiFlight.BUSY, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTIVATETAXIREPLY), 0));
        p.inCombat = false;
        p.relocate(p.x + 40, p.y, p.z, 0);
        run(p, p);
        assertEquals(TaxiFlight.TOO_FAR_AWAY, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTIVATETAXIREPLY), 0));
        assertFalse(client.saw(Opcodes.SMSG_MONSTER_MOVE));
    }

    /** TP-SL34-056 */
    @Test
    void flightMasterShouldAskThePriceOfTheRoute() {
        route(150);
        Creature master = npc(NPC, 2);
        master.npcFlags |= Content.UNIT_NPC_FLAG_FLIGHTMASTER;
        master.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 35); // a friend of everybody
        p.learnTaxi(41);
        p.learnTaxi(42);
        p.setMoney(100);
        WowBuffer in = new WowBuffer(16);
        in.putU64(master.guid);
        in.putU32(41);
        in.putU32(42);
        client.handle(world, Opcodes.CMSG_ACTIVATETAXI, in.array());
        assertEquals(TaxiFlight.NOT_ENOUGH_MONEY,
                WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTIVATETAXIREPLY), 0));
        p.setMoney(400);
        client.clear();
        client.handle(world, Opcodes.CMSG_ACTIVATETAXI, in.array());
        assertEquals(250, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_COINAGE));
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
    }

    /** TP-SL34-706 */
    @Test
    void aFriendOfTheFlightMasterShouldPayLess() {
        route(150);
        Creature master = npc(NPC, 2);
        master.npcFlags |= Content.UNIT_NPC_FLAG_FLIGHTMASTER;
        master.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, STORMWIND_GUARD);
        p.reputations.raise(ReputationMgr.FACTION_STORMWIND, ReputationMgr.EXALTED);
        p.learnTaxi(41);
        p.learnTaxi(42);
        p.setMoney(400);
        WowBuffer in = new WowBuffer(16);
        in.putU64(master.guid);
        in.putU32(41);
        in.putU32(42);
        client.handle(world, Opcodes.CMSG_ACTIVATETAXI, in.array());
        assertEquals(280, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_COINAGE));
    }

    /** TP-SL34-055 */
    @Test
    void leavingInTheAirShouldLeaveTheCharacterAtTheEndOfItsFlight() {
        route(0);
        add(30, PATH, 0, 0, 0, 0, 0);
        float x = p.x;
        run(p, p);
        ticks(1_000);
        long guid = p.guid;
        client.session().logout(world, true);
        client.login(world, guid);
        assertEquals(x + 162, client.session().player().x, 0.1);
        assertEquals(0, client.session().player().getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
    }

    /** TP-SL34-057 */
    @Test
    void changedTemplateShouldShowAtOnceAndEndWithTheRespawn() {
        Creature c = npc(NPC, 5);
        c.setHealth(c.maxHealth() / 2);
        add(44, OTHER_NPC, 0, 0, 0, 0, 0);
        run(c, p);
        assertEquals(OTHER_NPC, client.valuesField(c.guid, UpdateFields.OBJECT_FIELD_ENTRY));
        assertEquals(world.objectMgr.creature(OTHER_NPC).hp() / 2.0,
                client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH), 1);
        c.setHealth(0);
        c.corpseRemoved = true;
        c.respawnAtMs = world.nowMs();
        ticks(500);
        assertTrue(c.alive());
        assertEquals(NPC, c.entry);
    }

    /** TP-SL34-058 */
    @Test
    void channelOfAnNpcShouldShowUntilTheScriptStopsIt() {
        Creature c = npc(NPC, 5);
        world.spells.catalog.putTemplate(99_001, 3, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.noteChannel(99_001, 0x4);
        world.sendEventAiCast(map, c, p, 99_001);
        assertEquals(99_001, client.valuesField(c.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertEquals((int) p.guid, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT));
        add(47, 3, 0, 0, 0, 0, 0);
        run(c, p);
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_CHANNEL_SPELL));
    }

    /** TP-SL34-059 */
    @Test
    void gossipMenuOfAScriptShouldReplaceTheOneOfTheTemplate() {
        Creature c = npc(NPC, 3);
        c.npcFlags |= 1;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 35); // a friend of everybody
        world.objectMgr.gossipMenuIds.put(NPC, 4_400);
        world.objectMgr.gossipOptions.put(6_688, List.of(
                new GossipMenuItem(6_688, 0, 0, "The new menu", 1, 1, 0, 0, "", -1, 0, 0, 0)));
        add(52, 6_688, 0, 0, 0, 0, 0);
        run(p, c);
        client.gossipHello(world, c.guid);
        String shown = new String(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(shown.contains("The new menu"));
    }

    /** TP-SL34-060 */
    @Test
    void formationShouldWalkBehindItsLeaderInOneLine() {
        Creature leader = groupMember(700_010, 5);
        Creature first = groupMember(700_011, 6);
        Creature second = groupMember(700_012, 7);
        world.objectMgr.spawnGroups.finish(SpawnGroups.TYPE_CREATURE);
        world.objectMgr.dbScriptStore.add(new Step(DbScriptStore.RELAY, SCRIPT, 0, 51, 150, GROUP, 0, 0, 0, 0, 1, 0, 0, 0,
                0f, 5, 0, 0, 0, 0f, 0));
        run(leader, leader);
        leader.relocate(p.x + 30, p.y, p.z, 0);
        ticks(15_000);
        assertEquals(leader.x - 5, first.x, 2);
        assertEquals(leader.x - 10, second.x, 2);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
    }

    /** TP-SL34-060 */
    @Test
    void scriptShouldFindACreatureByItsLabelAndBringUpItsGroup() {
        Creature labelled = npc(OTHER_NPC, 8);
        add(55, 31, 1, 0, 0, 0, 0);
        run(labelled, p);
        world.objectMgr.dbScriptStore.add(new Step(DbScriptStore.RELAY, SCRIPT + 1, 0, 0, 0, 0, 0, 31, 30, 0x800, TEXT,
                0, 0, 0, 0f, 0, 0, 0, 0, 0f, 0));
        client.clear();
        DbScripts.start(world, map, DbScriptStore.RELAY, SCRIPT + 1, p, p);
        assertEquals(List.of(labelled.guid), speakers());

        Creature away = groupMember(700_020, 5);
        world.objectMgr.spawnGroups.finish(SpawnGroups.TYPE_CREATURE);
        away.setHealth(0);
        away.corpseRemoved = true;
        world.objectMgr.dbScriptStore.add(step(SCRIPT + 2, 58, GROUP, 3_000, 0, 0, 0));
        DbScripts.start(world, map, DbScriptStore.RELAY, SCRIPT + 2, p, p);
        ticks(1_000);
        assertTrue(away.alive());
        ticks(3_000);
        assertFalse(away.alive());
    }

    private static EventAi.Action say() {
        return new EventAi.Action(EventAi.ACTION_TEXT_NEW, TEXT, EventAi.TARGET_SELF, 0);
    }

    private static void answers(Creature c, int event, int sender, EventAi.Action action) {
        c.eventAi = new EventAi(() -> 0);
        c.eventAi.load(List.of(new EventAi.Script(EventAi.EVENT_RECEIVE_AI_EVENT, 0, 100, EventAi.EFLAG_REPEATABLE,
                event, sender, 0, 0, action, EventAi.Action.none(), EventAi.Action.none())));
    }

    /** Guids of the creatures whose speech the client got. */
    private List<Long> speakers() {
        return java.util.stream.IntStream.range(0, client.opcodes.size())
                .filter(i -> client.opcodes.get(i) == Opcodes.SMSG_MESSAGECHAT)
                .mapToObj(i -> after(client.payloads.get(i), 5).getU64()).toList();
    }

    private static WowBuffer after(byte[] packet, int bytes) {
        return new WowBuffer(java.util.Arrays.copyOfRange(packet, bytes, packet.length));
    }

    private int mails() {
        client.clear();
        client.handle(world, Opcodes.CMSG_GET_MAIL_LIST, new byte[8]);
        return client.payload(Opcodes.SMSG_MAIL_LIST_RESULT)[0];
    }

    private int control() {
        byte[] b = client.payload(Opcodes.SMSG_CLIENT_CONTROL_UPDATE);
        return b[b.length - 1];
    }

    /** From the player 160 yards east in two pieces, to a node 2 yards further. */
    private void route(int price) {
        world.objectMgr.taxiNodes.put(41, new TaxiNode(41, p.mapId, p.x, p.y, p.z, true, true));
        world.objectMgr.taxiNodes.put(42, new TaxiNode(42, p.mapId, p.x + 162, p.y, p.z, true, true));
        world.objectMgr.taxiRoutes.mounts(41, NPC, 0);
        world.objectMgr.taxiRoutes.put(new TaxiRoutes.Route(PATH, 41, 42, price), List.of(
                new TaxiRoutes.Point(0, p.mapId, p.x, p.y, p.z),
                new TaxiRoutes.Point(1, p.mapId, p.x + 80, p.y, p.z),
                new TaxiRoutes.Point(2, p.mapId, p.x + 160, p.y, p.z)));
    }

    private Creature groupMember(int dbGuid, float yards) {
        Creature c = world.objectMgr.spawnCreature(new Spawn(dbGuid, NPC, p.mapId, p.x + yards, p.y, p.z, 0, 0, 0, 300,
                300), world.scripts);
        c.eventAi = null;
        c.ai = null;
        map.add(c);
        SpawnGroups groups = world.objectMgr.spawnGroups;
        groups.addMember(groups.add(GROUP, SpawnGroups.TYPE_CREATURE, 0), dbGuid, NPC, List.of());
        return c;
    }

    /** The group waits for STATE == 1, as if the map had just been made. */
    private void closeUntilState(int flags) {
        world.objectMgr.dbScriptData.put(new Condition(STATE, Condition.WORLDSTATE, STATE, 1, 1, 0, 0));
        SpawnGroups groups = world.objectMgr.spawnGroups;
        groups.finish(SpawnGroups.TYPE_CREATURE);
        groups.group(GROUP).condition = STATE;
        groups.group(GROUP).flags = flags;
        org.tbc.world.dbscript.WorldStates.closeGroups(world.objectMgr.dbScriptData, groups, map);
        org.tbc.world.content.SpawnGroupRotation.place(map, groups, world.objectMgr::gameObject);
        client.clear();
    }

    private Creature npc(int entry, float yards) {
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + yards, p.y, p.z, 0, world.scripts);
        c.eventAi = null;
        c.ai = null;
        map.add(c);
        client.session().revealCreature(c, 0);
        client.clear();
        return c;
    }

    private void ticks(int ms) {
        for (int t = 0; t < ms; t += 50) {
            world.advanceMs(50);
            world.tick(50);
        }
    }

    private void add(int command, int a, int b, int c, int i, int i2, int delay) {
        world.objectMgr.dbScriptStore.add(new Step(DbScriptStore.RELAY, SCRIPT, delay, command, a, b, c, 0, 0, 0, i, i2,
                0, 0, 0f, 0, 0, 0, 0, 0f, 0));
    }

    private static Step step(int id, int command, int a, int b, int c, int i, int i2) {
        return new Step(DbScriptStore.RELAY, id, 0, command, a, b, c, 0, 0, 0, i, i2, 0, 0, 0f, 0, 0, 0, 0, 0f, 0);
    }

    private void run(Entity source, Entity target) {
        client.clear();
        assertTrue(DbScripts.start(world, map, DbScriptStore.RELAY, SCRIPT, source, target));
    }
}
