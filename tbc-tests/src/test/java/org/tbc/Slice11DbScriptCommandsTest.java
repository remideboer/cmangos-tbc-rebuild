package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.Condition;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL11-004..023 — dbscripts_on_* steps and the actions that start them, as the 8606 client is told. */
class Slice11DbScriptCommandsTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int RELAY = DbScriptStore.RELAY;
    private static final int NPC = 6;
    private static final int OTHER_NPC = 103;
    private static final int SCRIPT = 77_001;
    private static final int TEXT = 5_001;
    private static final int GREET = 5;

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
        text(TEXT, "Well met, traveler.", 0, 0);
    }

    /** TP-SL11-004 */
    @Test
    void talkShouldReachTheClientAsMonsterSayWithSoundAndEmote() {
        world.objectMgr.dbScriptData.put(new BroadcastText(TEXT, "Hail!", "", 0, 7, 6_100, GREET));
        Creature c = npc(NPC, 3);
        add(step(0, 0).ints(TEXT));
        run(c, p);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_MESSAGECHAT));
        assertEquals(0x0C, b.getU8());
        assertEquals(7, b.getU32());
        assertEquals(c.guid, b.getU64());
        b.getU32();
        assertEquals(c.name.length() + 1, b.getU32());
        assertEquals(c.name, b.getCString());
        assertEquals(p.guid, b.getU64());
        assertEquals(6, b.getU32());
        assertEquals("Hail!", b.getCString());
        assertEquals(0, b.getU8());
        assertEquals(0, b.remaining());
        assertEquals(6_100, WowClientDouble.u32le(client.payload(Opcodes.SMSG_PLAY_SOUND), 0));
        assertEquals(GREET, WowClientDouble.u32le(client.payload(Opcodes.SMSG_EMOTE), 0));
    }

    /** TP-SL11-005 */
    @Test
    void sayShouldStopAt25YardsAndYellShouldCarryFurther() {
        text(TEXT + 1, "To arms!", 1, 0);
        Creature c = npc(NPC, 40);
        add(step(0, 0).ints(TEXT));
        run(c, null);
        assertFalse(client.saw(Opcodes.SMSG_MESSAGECHAT));
        client.clear();
        world.objectMgr.dbScriptStore.add(step(0, 0).ints(TEXT + 1).of(RELAY, SCRIPT + 1));
        DbScripts.start(world, map, RELAY, SCRIPT + 1, c, null);
        assertEquals(0x0E, client.payload(Opcodes.SMSG_MESSAGECHAT)[0]);
    }

    /** TP-SL11-006 */
    @Test
    void lastingEmoteShouldStayInTheFieldAndZeroShouldEndIt() {
        Creature c = npc(NPC, 3);
        add(step(1, 0).longs(69, 0, 0));
        add(step(1, 1_000).longs(0, 0, 0));
        run(c, null);
        assertEquals(69, client.valuesField(c.guid, UpdateFields.UNIT_NPC_EMOTESTATE));
        world.tick(1_000);
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_NPC_EMOTESTATE));
    }

    /** TP-SL11-007 */
    @Test
    void buddyShouldActInsteadOfTheSourceAndAMissingBuddyShouldSkipTheStep() {
        Creature c = npc(NPC, 3);
        Creature near = npc(OTHER_NPC, 6);
        npc(OTHER_NPC, 15);
        add(step(1, 0).longs(GREET, 0, 0).buddy(OTHER_NPC, 30, 0));
        add(step(1, 0).longs(GREET, 0, 0).buddy(999, 30, 0));
        run(c, p);
        assertEquals(1, client.opcodes.stream().filter(o -> o == Opcodes.SMSG_EMOTE).count());
        assertEquals(near.guid, new WowBuffer(java.util.Arrays.copyOfRange(
                client.payload(Opcodes.SMSG_EMOTE), 4, 12)).getU64());
    }

    /** TP-SL11-008 */
    @Test
    void conditionShouldDecideWhetherTheStepRuns() {
        world.objectMgr.dbScriptData.put(new Condition(900, Condition.LEVEL, 60, 1, 0, 0, 0));
        world.objectMgr.dbScriptData.put(new Condition(901, Condition.NOT, 900, 0, 0, 0, 0));
        Creature c = npc(NPC, 3);
        add(step(1, 0).longs(GREET, 0, 0).condition(900));
        run(c, p);
        assertFalse(client.saw(Opcodes.SMSG_EMOTE));
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(GREET, 0, 0).condition(901).of(RELAY, SCRIPT + 1));
        DbScripts.start(world, map, RELAY, SCRIPT + 1, c, p);
        assertTrue(client.saw(Opcodes.SMSG_EMOTE));
    }

    /** TP-SL11-009 */
    @Test
    void terminateShouldStopWhenTheSearchedCreatureIsMissing() {
        Creature c = npc(NPC, 3);
        add(step(31, 0).longs(OTHER_NPC, 30, 0));
        add(step(1, 500).longs(GREET, 0, 0));
        run(c, p);
        world.tick(600);
        assertFalse(client.saw(Opcodes.SMSG_EMOTE));
        npc(OTHER_NPC, 5);
        run(c, p);
        world.tick(600);
        assertTrue(client.saw(Opcodes.SMSG_EMOTE));
    }

    /** TP-SL11-010 */
    @Test
    void moveToShouldWalkTheCreatureAndStartTheRelayOnArrival() {
        Creature c = npc(NPC, 3);
        float x = c.x;
        add(step(3, 0).longs(SCRIPT + 1, 0, 2).at(x + 7, c.y, c.z, 1.5f));
        world.objectMgr.dbScriptStore.add(step(0, 0).ints(TEXT).of(RELAY, SCRIPT + 1));
        run(c, p);
        ticks(250);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
        assertTrue(c.x > x && c.x < x + 7, "on its way at " + c.x);
        assertFalse(client.saw(Opcodes.SMSG_MESSAGECHAT));
        ticks(1_500);
        assertEquals(x + 7, c.x, 0.01);
        assertEquals(1.5f, c.o, 0.01);
        assertTrue(client.saw(Opcodes.SMSG_MESSAGECHAT));
        assertEquals(MotionMaster.IDLE, c.motion.type());
    }

    /** TP-SL11-011 */
    @Test
    void waypointPauseShouldHoldTheCreatureUntilItIsReleased() {
        Creature c = npc(NPC, 3);
        world.objectMgr.waypoints.putScriptedPath(NPC, 1, List.of(node(c.x + 10, c.y, c.z), node(c.x, c.y, c.z)));
        add(step(20, 0).longs(2, 1, 0));
        add(step(32, 1_000).longs(1, 0, 0));
        add(step(32, 3_000).longs(0, 0, 0));
        run(c, p);
        ticks(1_000);
        float held = c.x;
        assertTrue(held > c.spawnX + 1);
        ticks(1_500);
        assertEquals(held, c.x, 0.01);
        ticks(1_500);
        assertTrue(c.x > held + 1);
    }

    /** TP-SL11-012 */
    @Test
    void temporarySpawnShouldAppearAndLeaveAfterItsTime() {
        Creature c = npc(NPC, 3);
        add(step(10, 0).longs(OTHER_NPC, 5_000, 0).ints(0, 35).at(p.x + 2, p.y, p.z, 0));
        run(c, p);
        Creature summoned = only(OTHER_NPC);
        assertTrue(client.sawCreateObject(summoned.guid));
        ticks(4_000);
        assertTrue(map.creatures.containsKey(summoned.guid));
        ticks(1_200);
        assertFalse(map.creatures.containsKey(summoned.guid));
        assertEquals(summoned.guid, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
    }

    /** TP-SL11-013 */
    @Test
    void despawnedSpawnShouldLeaveTheClientAndComeBackAtItsRespawnTime() {
        Creature c = npc(NPC, 3);
        c.respawnDelayMs = 10_000;
        add(step(18, 0).longs(500, 0, 0));
        run(c, c);
        ticks(300);
        assertTrue(c.alive());
        ticks(400);
        assertFalse(c.alive());
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        client.clear();
        world.advanceMs(11_000);
        ticks(200);
        assertTrue(c.alive());
        assertTrue(client.sawCreateObject(c.guid));
    }

    /** TP-SL11-014 */
    @Test
    void npcFlagsFactionAndStandStateShouldReachTheClient() {
        Creature c = npc(NPC, 3);
        c.npcFlags = 3;
        c.setInt(UpdateFields.UNIT_NPC_FLAGS, 3);
        int faction = c.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
        add(step(29, 0).longs(2, 0, 0));
        add(step(22, 0).longs(35, 0, 0));
        add(step(28, 0).longs(8, 0, 0));
        run(c, p);
        assertEquals(1, client.valuesField(c.guid, UpdateFields.UNIT_NPC_FLAGS));
        assertEquals(1, c.npcFlags);
        assertEquals(35, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(8, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        world.combat.respawn(c);
        assertEquals(faction, c.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
    }

    /** TP-SL11-015 */
    @Test
    void doorShouldOpenForTheClientAndCloseAfterItsResetTime() {
        int[] data = new int[24];
        data[2] = 3 << 16;
        GameObject door = object(2_001, GameObjectUse.TYPE_DOOR, data);
        add(step(11, 0).longs(Guid.low(door.guid), 20, 0));
        run(npc(NPC, 3), p);
        assertEquals(GameObjectUse.STATE_ACTIVE, client.valuesField(door.guid, UpdateFields.GAMEOBJECT_STATE));
        ticks(19_000);
        assertEquals(GameObjectUse.STATE_ACTIVE, door.state);
        ticks(1_500);
        assertEquals(GameObjectUse.STATE_READY, client.valuesField(door.guid, UpdateFields.GAMEOBJECT_STATE));
    }

    /** TP-SL11-015: GameObject::Update turns back only what has an auto-close time in its template. */
    @Test
    void doorWithoutAutoCloseTimeShouldStayOpen() {
        GameObject door = object(2_001, GameObjectUse.TYPE_DOOR, new int[24]);
        add(step(11, 0).longs(Guid.low(door.guid), 20, 0));
        run(npc(NPC, 3), p);
        ticks(21_000);
        assertEquals(GameObjectUse.STATE_ACTIVE, client.valuesField(door.guid, UpdateFields.GAMEOBJECT_STATE));
    }

    /** TP-SL11-016 */
    @Test
    void hiddenObjectShouldAppearForItsTimeAndDisappearAgain() {
        GameObject chest = object(2_002, GameObjectUse.TYPE_GOOBER, new int[24]);
        chest.spawned = false;
        client.session().destroyObject(chest.guid, new byte[8]);
        client.clear();
        add(step(9, 0).longs(Guid.low(chest.guid), 5, 0));
        run(npc(NPC, 3), p);
        assertTrue(client.sawCreateObject(chest.guid));
        ticks(5_500);
        assertFalse(chest.spawned);
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
    }

    /** TP-SL11-017 */
    @Test
    void scriptShouldGiveQuestCreditAndAnItem() {
        quest(700, 0, 0);
        world.objectMgr.questExtras.put(700, QuestExtras.explore());
        quest(701, OTHER_NPC, 1);
        inLog(0, 700);
        inLog(1, 701);
        add(step(7, 0).longs(700, 0, 0));
        add(step(8, 0).longs(OTHER_NPC, 0, 0));
        add(step(17, 0).longs(117, 2, 0));
        run(npc(NPC, 3), p);
        assertEquals(1, p.questLogState[0]);
        assertEquals(1, p.questLogState[1]);
        assertEquals(2, client.opcodes.stream().filter(o -> o == Opcodes.SMSG_QUESTUPDATE_COMPLETE).count());
        assertTrue(client.saw(Opcodes.SMSG_ITEM_PUSH_RESULT));
        assertTrue(p.items.values().stream().anyMatch(i -> i.entry == 117));
    }

    /** TP-SL11-018 */
    @Test
    void questEventShouldFailTheQuestWhenItsCreatureIsDead() {
        quest(700, 0, 0);
        inLog(0, 700);
        Creature c = npc(NPC, 3);
        c.setHealth(0);
        add(step(7, 0).longs(700, 0, 0));
        run(c, p);
        assertEquals(2, p.questLogState[0]);
        assertEquals(700, WowClientDouble.u32le(client.payload(Opcodes.SMSG_QUESTUPDATE_FAILED), 0));
    }

    /** TP-SL11-019 */
    @Test
    void questGiverShouldSpeakWhenItsQuestIsAcceptedAndRewarded() {
        Creature c = npc(NPC, 3);
        c.npcFlags |= 2;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 35); // a friend of everybody
        quest(702, 0, 0);
        world.objectMgr.questGivers.put(NPC, List.of(702));
        world.objectMgr.questInvolved.put(NPC, List.of(702));
        world.objectMgr.dbScriptData.questStartScript(702, 31);
        world.objectMgr.dbScriptData.questEndScript(702, 32);
        world.objectMgr.dbScriptStore.add(step(0, 0).ints(TEXT).of(DbScriptStore.QUEST_START, 31));
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(GREET, 0, 0).of(DbScriptStore.QUEST_END, 32));
        client.clear();
        client.acceptQuest(world, c.guid, 702);
        assertTrue(client.saw(Opcodes.SMSG_MESSAGECHAT));
        assertFalse(client.saw(Opcodes.SMSG_EMOTE));
        client.clear();
        client.acceptQuest(world, c.guid, 702);
        assertFalse(client.saw(Opcodes.SMSG_MESSAGECHAT));
        p.questLogState[0] = 1;
        client.completeQuest(world, c.guid, 702);
        assertTrue(client.saw(Opcodes.SMSG_EMOTE));
    }

    /** TP-SL11-020 */
    @Test
    void gossipOptionShouldStartItsScript() {
        Creature c = npc(NPC, 3);
        c.npcFlags |= 1;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 35); // a friend of everybody
        world.objectMgr.dbScriptData.put(new Condition(900, Condition.LEVEL, 60, 1, 0, 0, 0));
        world.objectMgr.gossipMenuIds.put(NPC, 4_400);
        world.objectMgr.gossipOptions.put(4_400, List.of(
                new GossipMenuItem(4_400, 0, 0, "Veterans only", 1, 1, 0, 0, "", -1, 0, 900, 40),
                new GossipMenuItem(4_400, 1, 0, "Tell me more", 1, 1, 0, 0, "", -1, 0, 0, 41)));
        world.objectMgr.dbScriptStore.add(step(0, 0).ints(TEXT).of(DbScriptStore.GOSSIP, 41));
        client.gossipHello(world, c.guid);
        client.gossipSelect(world, c.guid, 4_400, 0);
        assertTrue(client.saw(Opcodes.SMSG_MESSAGECHAT));
        client.clear();
        p.level = 60;
        client.gossipHello(world, c.guid);
        client.gossipSelect(world, c.guid, 4_400, 0);
        assertFalse(client.saw(Opcodes.SMSG_MESSAGECHAT));
    }

    /** TP-SL11-021 */
    @Test
    void usingAnObjectShouldStartItsTemplateSpawnAndEventScripts() {
        int[] data = new int[24];
        data[2] = 555;
        GameObject lever = object(2_003, GameObjectUse.TYPE_GOOBER, data);
        Creature c = npc(NPC, 3);
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(1, 0, 0).buddy(NPC, 30, 0)
                .of(DbScriptStore.GAMEOBJECT_TEMPLATE, lever.entry));
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(2, 0, 0).buddy(NPC, 30, 0)
                .of(DbScriptStore.GAMEOBJECT, Guid.low(lever.guid)));
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(3, 0, 0).buddy(NPC, 30, 0).of(DbScriptStore.EVENT, 555));
        use(lever);
        assertEquals(List.of(1, 2, 3), emotes(c));
        client.clear();
        p.relocate(p.x + 20, p.y, p.z, p.o);
        use(lever);
        assertEquals(List.of(), emotes(c));
    }

    /** TP-SL11-022 */
    @Test
    void dummySpellAndSendEventShouldStartTheirScripts() {
        Creature c = npc(NPC, 3);
        Creature struck = npc(OTHER_NPC, 4);
        template(90_001, SpellEngine.EFFECT_DUMMY, 0);
        template(90_002, SpellEngine.EFFECT_SEND_EVENT, 556);
        p.spells.add(90_001);
        p.spells.add(90_002);
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(4, 0, 0).buddy(NPC, 30, 0).of(DbScriptStore.SPELL, 90_001));
        world.objectMgr.dbScriptStore.add(step(1, 0).longs(5, 0, 0).buddy(NPC, 30, 0).of(DbScriptStore.EVENT, 556));
        client.clear();
        client.castSpell(world, 90_001, 1, struck.guid);
        world.advanceMs(2_000);
        client.castSpell(world, 90_002, 1, 0);
        assertEquals(List.of(4, 5), emotes(c));
    }

    /** TP-SL11-023 */
    @Test
    void relayShouldRunItsStepsWithTheSamePair() {
        Creature c = npc(NPC, 3);
        world.objectMgr.dbScriptData.addTemplate(9, 1, SCRIPT + 1, 0);
        add(step(45, 0).longs(0, 9, 0));
        add(step(16, 0).longs(8_000, 2, 0));
        world.objectMgr.dbScriptStore.add(step(36, 200).of(RELAY, SCRIPT + 1));
        c.relocate(c.x, c.y, c.z, 0);
        run(c, p);
        WowBuffer sound = new WowBuffer(client.payload(Opcodes.SMSG_PLAY_OBJECT_SOUND));
        assertEquals(8_000, sound.getU32());
        assertEquals(c.guid, sound.getU64());
        ticks(300);
        assertEquals(Math.PI, c.o, 0.01);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
    }

    private void use(GameObject go) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    private List<Integer> emotes(Unit from) {
        List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < client.opcodes.size(); i++) {
            WowBuffer b = new WowBuffer(client.payloads.get(i));
            if (client.opcodes.get(i) == Opcodes.SMSG_EMOTE) {
                int emote = b.getU32();
                if (b.getU64() == from.guid) {
                    out.add(emote);
                }
            }
        }
        return out;
    }

    private void text(int id, String line, int type, int emote) {
        world.objectMgr.dbScriptData.put(new BroadcastText(id, line, "", type, 0, 0, emote));
    }

    private void quest(int id, int creature, int count) {
        world.objectMgr.quests.put(id, new QuestTemplate(id, "Q" + id, 1, 0, 0, "", "", creature, count, 0, 0, 1, 0, 0, 0));
    }

    private void template(int id, int effect, int misc) {
        world.spells.catalog.putTemplate(id, effect, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private void inLog(int slot, int quest) {
        p.questLogId[slot] = quest;
        p.questLogState[slot] = 0;
    }

    /** A creature {@code yards} east of the player, already on the client. */
    private Creature npc(int entry, float yards) {
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + yards, p.y, p.z, 0, world.scripts);
        c.eventAi = null;
        c.ai = null;
        map.add(c);
        client.session().revealCreature(c, 0);
        client.clear();
        return c;
    }

    private Creature only(int entry) {
        List<Creature> found = map.creatures.values().stream().filter(c -> c.entry == entry).toList();
        assertEquals(1, found.size());
        return found.get(0);
    }

    private GameObject object(int entry, int type, int[] data) {
        GameObjectTemplate t = new GameObjectTemplate(entry, type, 1, "Object", "", "", "", data, 1f);
        world.objectMgr.gameObjects.put(entry, t);
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | entry;
        go.entry = entry;
        go.type = type;
        go.mapId = p.mapId;
        go.relocate(p.x + 1, p.y, p.z, 0);
        map.add(go);
        client.session().revealNearby(world);
        client.clear();
        return go;
    }

    private void ticks(int ms) {
        for (int t = 0; t < ms; t += 50) {
            world.advanceMs(50);
            world.tick(50);
        }
    }

    private void add(StepBuilder s) {
        world.objectMgr.dbScriptStore.add(s.of(RELAY, SCRIPT));
    }

    private void run(Entity source, Entity target) {
        client.clear();
        assertTrue(DbScripts.start(world, map, RELAY, SCRIPT, source, target));
    }

    private static WaypointNode node(float x, float y, float z) {
        return new WaypointNode(x, y, z, Float.NaN, 0, 0);
    }

    private static StepBuilder step(int command, int delay) {
        return new StepBuilder(command, delay);
    }

    private static final class StepBuilder {
        private final int command;
        private final int delay;
        private int[] longs = new int[3];
        private int[] ints = new int[4];
        private int buddy;
        private int radius;
        private int flags;
        private int condition;
        private float[] at = new float[4];

        StepBuilder(int command, int delay) {
            this.command = command;
            this.delay = delay;
        }

        StepBuilder longs(int a, int b, int c) {
            longs = new int[] {a, b, c};
            return this;
        }

        StepBuilder ints(int... v) {
            ints = java.util.Arrays.copyOf(v, 4);
            return this;
        }

        StepBuilder buddy(int entry, int searchRadius, int dataFlags) {
            buddy = entry;
            radius = searchRadius;
            flags = dataFlags;
            return this;
        }

        StepBuilder condition(int id) {
            condition = id;
            return this;
        }

        StepBuilder at(float x, float y, float z, float o) {
            at = new float[] {x, y, z, o};
            return this;
        }

        Step of(int type, int id) {
            return new Step(type, id, delay, command, longs[0], longs[1], longs[2], buddy, radius, flags, ints[0],
                    ints[1], ints[2], ints[3], 0f, at[0], at[1], at[2], at[3], 0f, condition);
        }
    }
}
