package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** TP-SL34-809 to 811: quests that are a fight with, or beside, the NPC that the player talked to. */
class RivalQuestTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int COMPLETE = 1;
    private static final int FAILED = 2;
    private static final int QUEST_GIVER = 2;
    private static final int STRIKE = 99_809;

    private Creature giver(int entry, int quest) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor " + entry, 1, FRIENDLY, HEALTH, 1,
                QUEST_GIVER, "", "", 0));
        world.objectMgr.quests.put(quest, new QuestTemplate(quest, "Fight", 1, 84));
        world.objectMgr.questExtras.put(quest, QuestExtras.explore());
        world.objectMgr.questGivers.put(entry, new ArrayList<>(List.of(quest)));
        Creature c = place(entry, 2);
        c.respawnDelayMs = 60_000;
        return c;
    }

    private void extra(int... entries) {
        for (int entry : entries) {
            world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor " + entry, 1, MONSTER, HEALTH, 1, 0,
                    "", "", 0));
        }
    }

    private void text(int id, String line) {
        world.objectMgr.dbScriptData.put(new BroadcastText(id, line, line, 0, 0, 0, 0));
    }

    private boolean heard(String line) {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream()
                .anyMatch(b -> new String(b, StandardCharsets.UTF_8).contains(line));
    }

    private int state(int quest) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == quest) {
                return p.questLogState[i];
            }
        }
        return -1;
    }

    /** One blow of the player that would kill anything. */
    private void strike(Creature c) {
        spell(STRIKE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2 * HEALTH);
        p.spells.add(STRIKE);
        client.castSpell(world, STRIKE, 1, c.guid);
    }

    private List<Creature> alive(int entry) {
        return map.creatures.values().stream().filter(c -> c.entry == entry && c.alive()).toList();
    }

    private void kill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
    }

    private int flags(Creature c) {
        return c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
    }

    /** TP-SL34-809 */
    @Test
    void calvinWhenOneBlowWouldKillHimShouldGiveUpInsteadAndCompleteTheQuest() {
        text(-1000356, "gimmie a minute to rest");
        Creature calvin = giver(6784, 590);
        calvin.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_IMMUNE_TO_PLAYER);
        client.acceptQuest(world, calvin.guid, 590);
        run(300);
        assertEquals(p.guid, calvin.victim, "he comes for the player");
        assertEquals(0, flags(calvin) & Unit.UNIT_FLAG_IMMUNE_TO_PLAYER);

        strike(calvin);
        run(500);
        assertTrue(calvin.alive());
        assertFalse(calvin.inCombat);
        assertFalse(client.saw(Opcodes.SMSG_LOG_XPGAIN), "beaten, not slain");
        assertTrue(calvin.health() < calvin.maxHealth(), "and it shows");
        strike(calvin);
        run(300);
        assertFalse(calvin.inCombat, "nobody can go on hitting him");
        run(5_000);
        assertTrue(heard("gimmie a minute to rest"));
        assertEquals(0, state(590));
        run(8_000);
        assertEquals(COMPLETE, state(590));
        run(8_000);
        assertEquals(QUEST_GIVER, calvin.getInt(UpdateFields.UNIT_NPC_FLAGS), "and here the player hands it in");
        assertTrue((flags(calvin) & Unit.UNIT_FLAG_IMMUNE_TO_PLAYER) != 0);
        assertFalse(calvin.unkillable);
    }

    /** TP-SL34-809 */
    @Test
    void calvinWhenThePlayerDiesShouldFailTheQuestAndBeReadyForTheNextTry() {
        Creature calvin = giver(6784, 590);
        client.acceptQuest(world, calvin.guid, 590);
        run(300);
        p.setHealth(1);
        run(6_000);
        assertFalse(p.alive(), "he does fight");
        assertEquals(FAILED, state(590));
        assertFalse(calvin.inCombat);
        assertEquals(FRIENDLY, calvin.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(QUEST_GIVER, calvin.getInt(UpdateFields.UNIT_NPC_FLAGS));
    }

    /** TP-SL34-809 */
    @Test
    void dashelWhenHeIsBeatenShouldSendHisThugsAway() {
        int thug = 4969;
        extra(thug);
        text(1713, "Back off");
        text(1716, "good practice");
        text(1715, "No problem");
        p.relocate(-8681.2f, 433.5f, 99.3f, 0);
        Creature dashel = giver(4961, 1447);
        client.acceptQuest(world, dashel.guid, 1447);
        List<Creature> thugs = alive(thug);
        assertEquals(2, thugs.size());
        run(4_000);
        assertTrue(dashel.inCombat);
        thugs.forEach(c -> assertEquals(p.guid, c.victim));

        kill(thugs.get(0));
        strike(dashel);
        run(500);
        assertFalse(dashel.inCombat || thugs.get(1).inCombat, "the fight is over for both");
        run(9_000);
        assertTrue(heard("Back off"));
        assertTrue(heard("good practice"));
        assertFalse(heard("No problem"), "the other one is dead");
        run(6_000);
        assertEquals(COMPLETE, state(1447));
        run(4_000);
        assertTrue(alive(thug).isEmpty());
    }

    /** TP-SL34-810 */
    @Test
    void slimWhenHeIsCaughtShouldTalkAndWhenHeEscapesShouldFailTheQuest() {
        extra(4971);
        text(-1000977, "it's on now");
        text(-1000979, "on your own, Slim");
        text(-1000978, "I'll talk");
        for (boolean caught : new boolean[] {true, false}) {
            Creature mikhail = giver(4963, 1249);
            Creature slim = giver(4962, 0);
            List<WaypointNode> way = new ArrayList<>();
            for (int i = 1; i <= 7; i++) {
                way.add(new WaypointNode(slim.x + 4 * i, slim.y, p.z, Float.NaN, 0, 0));
            }
            world.objectMgr.waypoints.putEscortPath(4962, way);
            p.questLogId[0] = 0;
            p.questLogState[0] = 0;
            client.clear();
            client.acceptQuest(world, mikhail.guid, 1249);
            assertEquals(QUEST_GIVER, mikhail.getInt(UpdateFields.UNIT_NPC_FLAGS), "it is not about Mikhail");
            if (caught) {
                run(8_000);
                world.engage(slim, p);
                run(500);
                assertTrue(heard("it's on now"));
                assertEquals(1, alive(4971).size());
                strike(slim);
                run(3_000);
                assertTrue(heard("on your own, Slim") && heard("I'll talk"));
                run(12_000);
                assertEquals(COMPLETE, state(1249));
            } else {
                p.setHealth(500_000);
                client.heartbeat(world, p.x, p.y + 40, p.z, 0);
                run(25_000);
                assertEquals(FAILED, state(1249), "through the door");
            }
            run(3_000);
            assertFalse(slim.unkillable);
            map.remove(mikhail);
            map.remove(slim);
        }
    }

    /** TP-SL34-810 */
    @Test
    void hendelWhenHeGivesUpShouldBeTakenAwayByTheMages() {
        int sentry = 5184;
        extra(sentry, 4965, 4967, 4968);
        Creature hendel = giver(4966, 1324);
        Creature guard = place(sentry, 6);
        client.acceptQuest(world, hendel.guid, 1324);
        run(500);
        assertTrue(hendel.inCombat && guard.inCombat);
        strike(hendel);
        run(500);
        assertFalse(hendel.inCombat || guard.inCombat);
        assertEquals(1, alive(4967).size());
        assertEquals(1, alive(4968).size());
        assertEquals(0, state(1324));
        run(5_000);
        assertFalse(guard.alive(), "ran");

        Creature mage = alive(4967).get(0);
        spell(7_079, SpellEngine.EFFECT_DUMMY, 0, 0);
        new CreatureCasts(world, map).cast(mage, hendel, 7_079);
        run(500);
        assertEquals(COMPLETE, state(1324));
    }

    /** TP-SL34-811 */
    @Test
    void faerleiaWhenTheCouncilComesBackShouldMeetFourGroups() {
        int[] council = {2060, 2061, 2062, 2063, 2064, 2065, 2066, 2067, 2068};
        extra(council);
        text(-1000554, "A blow to Arugal");
        Creature faerleia = giver(2058, 452);
        client.acceptQuest(world, faerleia.guid, 452);
        for (int size : new int[] {1, 2, 3, 3}) {
            run(9_500);
            assertEquals(0, state(452));
            run(1_000);
            List<Creature> group = map.creatures.values().stream().filter(c -> c.temporarySummon && c.alive()).toList();
            assertEquals(size, group.size());
            group.forEach(c -> assertEquals(faerleia.guid, c.victim));
            group.forEach(this::kill);
            run(500);
        }
        run(500);
        assertTrue(heard("A blow to Arugal"));
        assertEquals(COMPLETE, state(452));
        assertEquals(QUEST_GIVER, faerleia.getInt(UpdateFields.UNIT_NPC_FLAGS));
    }

    /** TP-SL34-811 */
    @Test
    void championsWhenTheHarbingerIsUsedShouldComeOneByOne() {
        int harbinger = 182052;
        extra(17809, 17810, 17811, 17812);
        Creature kelerun = giver(17807, 9686);
        GameObject go = new GameObject();
        go.entry = harbinger;
        go.guid = 0xF110_0000_0000_0077L;
        go.type = GameObjectUse.TYPE_GOOBER;
        go.relocate(kelerun.x, kelerun.y + 24, kelerun.z, 0);
        go.spawned = true;
        world.objectMgr.gameObjects.put(harbinger, new GameObjectTemplate(harbinger, GameObjectUse.TYPE_GOOBER, 0,
                "Harbinger", "", "", "", new int[24], 1f));
        map.add(go);
        client.acceptQuest(world, kelerun.guid, 9686);
        run(30_000);
        assertTrue(alive(17809).isEmpty(), "the player decides when it begins");
        client.heartbeat(world, go.x, go.y, go.z, 0);
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
        for (int entry = 17809; entry <= 17812; entry++) {
            assertEquals(1, alive(entry).size());
            assertFalse(alive(entry).get(0).inCombat, "it waits for its turn");
            run(15_500);
            assertEquals(p.guid, alive(entry).get(0).victim);
            assertEquals(0, state(9686));
            kill(alive(entry).get(0));
            run(300);
        }
        assertEquals(COMPLETE, state(9686));
    }

    /** TP-SL34-811 */
    @Test
    void championsWhenThePlayerDiesShouldLeave() {
        extra(17809, 17810, 17811, 17812);
        Creature kelerun = giver(17807, 9686);
        client.acceptQuest(world, kelerun.guid, 9686);
        DeathHandler.killPlayer(client.session(), world);
        run(1_500);
        assertEquals(FAILED, state(9686));
        assertEquals(QUEST_GIVER, kelerun.getInt(UpdateFields.UNIT_NPC_FLAGS));
    }
}
