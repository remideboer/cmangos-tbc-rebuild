package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Speeds;
import org.tbc.world.entity.Posture;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.Account;
import org.tbc.world.world.CalmPace;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An NPC that walks off with the player who took its quest, and what happens on the way. */
class EscortQuestTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int STEP = 5;
    private static final int COMPLETE = 1;
    private static final int FAILED = 2;
    private static final int QUEST_GIVER = 2;

    @Test
    void acceptWhenTheNpcIsAnEscortShouldLetItWalkAndTalkAndCompleteTheQuest() {
        int erland = 1978;
        int quest = 435;
        text(-1000306, "Let us get to the others");
        text(-1000312, "We made it");
        Creature npc = escort(erland, quest, 27);
        client.acceptQuest(world, npc.guid, quest);

        assertEquals(0, npc.getInt(UpdateFields.UNIT_NPC_FLAGS), "it has no time for a talk any more");
        assertTrue(heard("Let us get to the others"));
        run(2_000);
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty(), "it waits for a moment");
        client.clear();
        run(2_000);
        assertFalse(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty(), "and then it walks");

        travel(npc, 22_000);
        assertEquals(0, state(quest), "still on the way");
        assertFalse(heard("We made it"));
        travel(npc, 8_000);
        assertTrue(heard("We made it"));
        assertEquals(COMPLETE, state(quest));
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE));

        travel(npc, 30_000);
        assertFalse(npc.alive(), "the way ends and it leaves");
        client.heartbeat(world, npc.spawnX + 1, npc.spawnY, npc.spawnZ, 0);
        run(npc.respawnDelayMs + 5_000);
        assertTrue(npc.alive());
        assertEquals(npc.spawnX, npc.x, 0.5);
        assertEquals(QUEST_GIVER, npc.getInt(UpdateFields.UNIT_NPC_FLAGS), "ready for the next player");
    }

    /** TP-SL34-1118: it stood still for the talk, and leaves with the player who takes its quest. */
    @Test
    void acceptWhenTheNpcStoodStillToTalkShouldLetItLeave() {
        int erland = 1978;
        Creature npc = escort(erland, 435, 27);
        npc.motion.moveRandom(5);
        run(2_000);
        client.heartbeat(world, npc.x + 2, npc.y, npc.z, 0);
        client.gossipHello(world, npc.guid);
        float x = npc.x;
        float y = npc.y;
        run(3_000);
        assertEquals(0, Math.hypot(npc.x - x, npc.y - y), 0.01);
        client.acceptQuest(world, npc.guid, 435);
        run(6_000);
        assertTrue(Math.hypot(npc.x - x, npc.y - y) > 3, "on its way");
    }

    @AfterEach
    void settingsBack() {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
    }

    /** TP-SL34-1187: docs/features/calm-pace.md; who chose a slower run does not stay behind an NPC that runs. */
    @Test
    void walkWhenTheNpcRunsShouldLetThePlayerRunToo() {
        CalmPace.speed(4.75f);
        int daphne = 6182;
        int quest = 1651;
        Creature npc = escort(daphne, quest, 20);
        world.addSession(client.session());
        run(100);
        assertEquals(4.75f, p.runSpeed(), 0.001f);
        client.acceptQuest(world, npc.guid, quest);
        run(4_000);
        assertFalse(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty(), "it is on its way");
        assertEquals(7f, p.runSpeed(), 0.001f);
    }

    @Test
    void ambushWhenThePlayerKillsItShouldLetTheNpcWalkOn() {
        int kaya = 11856;
        int quest = 6523;
        int[] grimtotem = {11910, 11912, 11913};
        for (int entry : grimtotem) {
            template(entry, MONSTER);
        }
        Creature npc = escort(kaya, quest, 19);
        client.acceptQuest(world, npc.guid, quest);
        travel(npc, 2_500 + 17 * 2_000 + 3_000);

        List<Creature> ambush = map.creatures.values().stream().filter(c -> c.entry != kaya).toList();
        assertEquals(3, ambush.size(), "they jump out at the bonfire");
        ambush.forEach(c -> assertEquals(npc.guid, c.victim, "and go for the one who escaped"));
        ambush.forEach(c -> c.relocate(npc.x + 1, npc.y, npc.z, 0));
        run(1_000);
        assertTrue(npc.inCombat, "she defends herself");
        float before = npc.x;
        run(5_000);
        assertEquals(before, npc.x, 3, "nobody walks on during a fight");

        ambush.forEach(this::kill);
        run(500);
        assertFalse(npc.inCombat, "nobody is left to fight");
        travel(npc, 12_000);
        assertEquals(COMPLETE, state(quest));
    }

    @Test
    void escortWhenTheNpcDiesShouldFailTheQuest() {
        int kaya = 11856;
        int quest = 6523;
        Creature npc = escort(kaya, quest, 19);
        client.acceptQuest(world, npc.guid, quest);
        travel(npc, 5_000);
        npc.setHealth(0);
        run(500);
        assertEquals(FAILED, state(quest));
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_FAILED));
    }

    @Test
    void escortWhenThePlayerStaysBehindShouldFailTheQuest() {
        int kaya = 11856;
        int quest = 6523;
        Creature npc = escort(kaya, quest, 19);
        client.acceptQuest(world, npc.guid, quest);
        run(20_000);
        assertEquals(0, state(quest), "within 66 yards the NPC goes on");
        run(20_000);
        assertEquals(FAILED, state(quest));
        assertFalse(npc.alive(), "and it does not wait for somebody who left");
    }

    @Test
    void escortWhenSomebodyOfTheGroupStaysNearShouldGoOnAndCreditBoth() {
        int kaya = 11856;
        int quest = 6523;
        Creature npc = escort(kaya, quest, 19);
        WowClientDouble second = enter(new Account(2, "SECOND", new byte[40], 0, 1, "Win", "x86"), "Friend", 1);
        Player friend = second.session().player();
        client.groupInvite(world, "Friend");
        second.groupAccept(world);
        friend.questLogId[0] = quest;
        client.acceptQuest(world, npc.guid, quest);
        for (int s = 0; s < 45; s++) {
            run(1_000);
            second.heartbeat(world, npc.x + 1, npc.y, npc.z, 0);
        }
        assertEquals(COMPLETE, friend.questLogState[0]);
        assertEquals(COMPLETE, state(quest), "the one who took the quest gets it wherever they are");
    }

    @Test
    void aFightRightAfterTheAcceptShouldDelayTheWalk() {
        int kaya = 11856;
        int quest = 6523;
        Creature npc = escort(kaya, quest, 19);
        Creature foe = npc(MONSTER, 3);
        client.acceptQuest(world, npc.guid, quest);
        world.engage(foe, npc);
        world.engage(npc, foe);
        run(6_000);
        assertEquals(npc.spawnX, npc.x, 3);
        kill(foe);
        travel(npc, 10_000);
        assertTrue(npc.x > npc.spawnX + 8, "on its way");
    }

    @Test
    void muglashWhenTheBrazierIsUsedShouldBringTheNagaInWaves() {
        int muglash = 12717;
        int quest = 6641;
        int brazier = 178247;
        int vorsha = 12940;
        for (int entry : new int[] {3712, 3713, 3717, 3711, 3715, 3944, vorsha}) {
            template(entry, MONSTER);
        }
        Creature npc = escort(muglash, quest, 30);
        GameObject go = locked(brazier, npc, 25);
        client.acceptQuest(world, npc.guid, quest);
        use(go);
        assertEquals(0, npc.motion.lastReachedWaypoint(), "too early for that");
        travel(npc, 2_500 + 25 * 2_000 + 5_000);
        float there = npc.x;
        assertEquals(0, go.flags & GameObjectUse.GO_FLAG_NO_INTERACT, "now somebody may put out the flame");
        travel(npc, 10_000);
        assertEquals(there, npc.x, 0.5, "it waits until the flame is out");

        use(go);
        assertTrue((go.flags & GameObjectUse.GO_FLAG_NO_INTERACT) != 0);
        run(10_500);
        assertEquals(3, killAll(npc), "the first wave");
        run(1_000);
        travel(npc, 25_000);
        assertEquals(3, killAll(npc), "the second wave");
        travel(npc, 20_000);
        assertEquals(1, map.creatures.values().stream().filter(c -> c.entry == vorsha && c.alive()).count());
        assertEquals(0, state(quest));
        killAll(npc);
        travel(npc, 20_000);
        assertEquals(COMPLETE, state(quest));
        assertTrue(npc.x > there + STEP || !npc.alive(), "and it goes its own way");
    }

    @Test
    void ranshallaWhenAFireIsLitShouldGoOnToTheAltarAndTheVision() {
        int ranshalla = 10300;
        int quest = 4901;
        int fire = 177417;
        int altar = 177404;
        template(12116, FRIENDLY);
        text(-1000713, "we must activate the altar");
        text(-1000735, "Farewell");
        Creature npc = escort(ranshalla, quest, 44);
        List<GameObject> lights = new ArrayList<>();
        for (int cavern : new int[] {10, 15, 20, 25, 36}) {
            lights.add(locked(fire, npc, cavern));
        }
        lights.add(locked(altar, npc, 39));
        client.acceptQuest(world, npc.guid, quest);
        for (GameObject light : lights) {
            travel(npc, 30_000);
            float there = npc.x;
            assertEquals(light.x, there, 0.5, "she waits beside it");
            assertEquals(0, light.flags & GameObjectUse.GO_FLAG_NO_INTERACT, "and now it can be lit");
            use(light);
            assertTrue((light.flags & GameObjectUse.GO_FLAG_NO_INTERACT) != 0);
            travel(npc, 4_000);
            assertTrue(npc.x > there + 1, "on her way again");
        }
        assertTrue(heard("we must activate the altar"));
        travel(npc, 100_000);
        assertEquals(0, state(quest), "the priestesses still talk");
        travel(npc, 45_000);
        assertEquals(COMPLETE, state(quest));
        assertEquals(Posture.UNIT_STAND_STATE_KNEEL, npc.posture.standState());
    }

    @Test
    void grarkWhenHisFriendsAttackThePlayerShouldWaitForTheEndOfTheFight() {
        int grark = 9520;
        int quest = 4121;
        for (int entry : new int[] {9522, 9605, 7042, 7046}) {
            template(entry, MONSTER);
        }
        text(-1000884, "found guilty of treason");
        client.heartbeat(world, -7850, -1577, 138, 0);
        Creature npc = escort(grark, quest, 45);
        // Past the places where they wait for him.
        List<WaypointNode> way = new ArrayList<>();
        for (int i = 1; i <= 45; i++) {
            way.add(i <= 12 ? new WaypointNode(-7850, -1577 + 5 * i, 138, Float.NaN, 0, 0)
                    : new WaypointNode(-7850 - 2.5f * (i - 12), -1517 + 21 * (i - 12), 138, Float.NaN, 0, 0));
        }
        world.objectMgr.waypoints.putEscortPath(grark, way);
        client.acceptQuest(world, npc.guid, quest);
        for (int wave : new int[] {4, 4, 3}) {
            List<Creature> foes = List.of();
            for (int s = 0; s < 150 && foes.stream().noneMatch(c -> c.victim == p.guid); s++) {
                travel(npc, 1_000);
                foes = map.creatures.values().stream().filter(c -> c != npc && c.alive()).toList();
            }
            assertEquals(wave, foes.size());
            assertTrue(foes.stream().anyMatch(c -> c.victim == p.guid), "they want to free him");
            float there = npc.y;
            travel(npc, 2_000);
            assertEquals(there, npc.y, 0.5);
            killAll(npc);
            travel(npc, 4_000);
            assertTrue(npc.y > there + 1);
        }
        assertEquals(0, state(quest));
        travel(npc, 200_000);
        assertEquals(COMPLETE, state(quest), "the Horde has judged him");
    }

    @Test
    void morokkWhenHeIsLosingShouldGiveUpAndRun() {
        int morokk = 4500;
        int quest = 1173;
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(168, 168, 0),
                new FactionTemplate.GroupMasks(FactionTemplate.GROUP_MONSTER, 0, FactionTemplate.GROUP_PLAYER),
                new FactionTemplate.FactionLists(new int[4], new int[4])));
        Creature npc = escort(morokk, quest, 8);
        client.acceptQuest(world, npc.guid, quest);
        travel(npc, 6_000);
        assertEquals(p.guid, npc.victim, "he fights the one who dared to challenge him");
        assertEquals(0, state(quest));
        npc.setHealth(HEALTH / 4);
        float there = npc.x;
        run(300);
        assertEquals(COMPLETE, state(quest));
        assertFalse(npc.inCombat);
        travel(npc, 5_000);
        assertTrue(npc.x > there + STEP, "he runs");
    }

    @Test
    void prisonerWhenHeSitsInTheSecondCageShouldTakeTheWayFromThere() {
        int prisoner = 23383;
        int quest = 11085;
        Creature npc = escort(prisoner, quest, 0);
        List<WaypointNode> way = new ArrayList<>(line(npc.x, npc.y + 300, 19));
        way.addAll(line(npc.x, npc.y, 14));
        way.addAll(line(npc.x, npc.y - 300, 13));
        world.objectMgr.waypoints.putEscortPath(prisoner, way);
        client.acceptQuest(world, npc.guid, quest);
        travel(npc, 5_000);
        assertEquals(npc.spawnY, npc.y, 0.5, "not to one of the other cages");
        assertTrue(npc.x > npc.spawnX + 2);
        travel(npc, 25_000);
        assertEquals(COMPLETE, state(quest));
    }

    @Test
    void escortWhenTheNpcIsOfTheOtherTeamShouldNotTurnOnThePlayerItWalksWith() {
        int kaya = 11856;
        int quest = 6523;
        int hordeEscortee = 775;
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(hordeEscortee, 40, 8),
                new FactionTemplate.GroupMasks(FactionTemplate.GROUP_PLAYER | FactionTemplate.GROUP_HORDE,
                        FactionTemplate.GROUP_HORDE, 0),
                new FactionTemplate.FactionLists(new int[4], new int[4])));
        Creature npc = escort(kaya, quest, 19);
        assertTrue(npc.ai.aggroOnSight());
        client.acceptQuest(world, npc.guid, quest);
        assertEquals(hordeEscortee, npc.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        travel(npc, 8_000);
        assertFalse(npc.inCombat);
        assertTrue(npc.x > npc.spawnX + STEP);
    }

    /** An NPC beside the player with a straight way of {@code points} steps to the east, 2 seconds for each. */
    private Creature escort(int entry, int quest, int points) {
        template(entry, FRIENDLY);
        world.objectMgr.quests.put(quest, new QuestTemplate(quest, "Escort", 1, 84));
        world.objectMgr.questExtras.put(quest, QuestExtras.explore());
        world.objectMgr.questGivers.put(entry, new ArrayList<>(List.of(quest)));
        Creature c = place(entry, 2);
        c.respawnDelayMs = 60_000;
        world.objectMgr.waypoints.putEscortPath(entry, line(c.x, c.y, points));
        return c;
    }

    /** An object beside a point of the way that nobody can use yet. */
    private GameObject locked(int entry, Creature npc, int point) {
        GameObject go = new GameObject();
        go.entry = entry;
        go.guid = 0xF110_0000_0000_0077L + point;
        go.type = GameObjectUse.TYPE_GOOBER;
        go.flags = GameObjectUse.GO_FLAG_NO_INTERACT;
        go.relocate(npc.x + point * STEP, npc.y + 3, npc.z, 0);
        go.spawned = true;
        world.objectMgr.gameObjects.put(entry, new GameObjectTemplate(entry, GameObjectUse.TYPE_GOOBER, 0, "Light",
                "", "", "", new int[24], 1f));
        map.add(go);
        return go;
    }

    private List<WaypointNode> line(float x, float y, int points) {
        List<WaypointNode> way = new ArrayList<>();
        for (int i = 1; i <= points; i++) {
            way.add(new WaypointNode(x + i * STEP, y, p.z, Float.NaN, 0, 0));
        }
        return way;
    }

    private void template(int entry, int faction) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor " + entry, 1, faction, HEALTH, 1,
                faction == FRIENDLY ? QUEST_GIVER : 0,
                "", "", 0));
    }

    private void text(int id, String line) {
        world.objectMgr.dbScriptData.put(new BroadcastText(id, line, line, 0, 0, 0, 0));
    }

    /** The player stays beside the NPC. */
    private void travel(Creature npc, int ms) {
        for (int t = 0; t < ms; t += 500) {
            run(500);
            if (npc.alive()) {
                client.heartbeat(world, npc.x + 1, npc.y + 1, npc.z, 0);
            }
        }
    }

    private void kill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
    }

    private int killAll(Creature but) {
        List<Creature> foes = map.creatures.values().stream().filter(c -> c != but && c.alive()).toList();
        foes.forEach(this::kill);
        return foes.size();
    }

    private void use(GameObject go) {
        client.heartbeat(world, go.x, go.y, go.z, 0);
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    private int state(int quest) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == quest) {
                return p.questLogState[i];
            }
        }
        return -1;
    }

    private boolean heard(String line) {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream()
                .anyMatch(b -> new String(b, StandardCharsets.UTF_8).contains(line));
    }
}
