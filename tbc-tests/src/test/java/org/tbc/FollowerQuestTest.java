package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An NPC that follows the player who took its quest until it meets the one it looks for. */
class FollowerQuestTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int COMPLETE = 1;
    private static final int FAILED = 2;
    private static final int MIST = 3568;
    private static final int MIST_QUEST = 938;
    private static final int ARYNIA = 3519;
    private static final int RINGO = 9999;
    private static final int RINGO_QUEST = 4491;
    private static final int REVIVE = 15591;
    private static final int SHAY = 7774;
    private static final int SHAY_QUEST = 2845;
    private static final int BELL = 11402;

    @Test
    void mistWhenThePlayerWalksToAryniaShouldComeAlongAndComplete() {
        text(-1000323, "Mist! I feared");
        template(ARYNIA);
        Creature arynia = place(ARYNIA, 150);
        Creature mist = follower(MIST, MIST_QUEST);
        client.acceptQuest(world, mist.guid, MIST_QUEST);
        assertEquals(0, mist.getInt(UpdateFields.UNIT_NPC_FLAGS));

        walk(80);
        assertTrue(mist.distance2d(p) < 8, "she keeps up with a running player: " + mist.distance2d(p));
        assertFalse(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty(), "and the client sees her run");
        run(3_000);
        assertTrue(mist.distance2d(p) <= 4, "beside a player who stands still");
        assertEquals(0, state(MIST_QUEST));
        assertFalse(heard("Mist! I feared"));

        walk(65);
        run(2_500);
        assertTrue(heard("Mist! I feared"), "the sentinel greets her");
        assertEquals(COMPLETE, state(MIST_QUEST));
        assertFalse(mist.alive(), "and she goes her own way");
        assertTrue(arynia.alive());
    }

    @Test
    void followerWhenAFightIsOverShouldFollowAgainAndNotGoHome() {
        Creature mist = follower(MIST, MIST_QUEST);
        client.acceptQuest(world, mist.guid, MIST_QUEST);
        walk(60);
        Creature foe = npc(MONSTER, 4);
        world.engage(foe, mist);
        run(2_000);
        assertTrue(mist.inCombat);
        foe.setHealth(0);
        world.onCreatureKilledBySpell(p, foe);
        for (int i = 0; i < 40; i++) {
            run(100);
            assertTrue(mist.distance2d(p) < 15, "not back to where she was found");
        }
        walk(40);
        run(2_000);
        assertFalse(mist.inCombat);
        assertTrue(mist.distance2d(p) <= 4);
    }

    @Test
    void followerWhenItDiesShouldFailTheQuest() {
        Creature mist = follower(MIST, MIST_QUEST);
        client.acceptQuest(world, mist.guid, MIST_QUEST);
        run(1_000);
        mist.setHealth(0);
        run(500);
        assertEquals(FAILED, state(MIST_QUEST));
    }

    @Test
    void followerWhenThePlayerIsGoneShouldGiveUp() {
        Creature mist = follower(MIST, MIST_QUEST);
        client.acceptQuest(world, mist.guid, MIST_QUEST);
        run(1_000);
        client.heartbeat(world, p.x + 85, p.y, p.z, 0);
        run(14_000);
        assertEquals(0, state(MIST_QUEST), "within 100 yards she comes after the player");
        assertTrue(mist.distance2d(p) <= 4);
        client.heartbeat(world, p.x + 130, p.y, p.z, 0);
        run(1_500);
        assertEquals(FAILED, state(MIST_QUEST));
        assertFalse(mist.alive());
    }

    @Test
    void followerWhenThePlayerDiesShouldFollowSomebodyOfTheGroup() {
        Creature mist = follower(MIST, MIST_QUEST);
        WowClientDouble second = enter(new Account(2, "SECOND", new byte[40], 0, 1, "Win", "x86"), "Friend", 1);
        Player friend = second.session().player();
        client.groupInvite(world, "Friend");
        second.groupAccept(world);
        client.acceptQuest(world, mist.guid, MIST_QUEST);
        run(1_000);
        p.setHealth(0);
        second.heartbeat(world, p.x + 40, p.y, p.z, 0);
        run(10_000);
        assertTrue(mist.distance2d(friend) <= 4);
        assertEquals(0, state(MIST_QUEST));
        friend.setHealth(0);
        run(1_500);
        assertFalse(mist.alive(), "nobody is left to follow");
    }

    @Test
    void ringoWhenHeFaintsShouldWaitForTheCanteen() {
        world.objectMgr.dbScriptData.random = bound -> 0;
        spell(REVIVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        p.spells.add(REVIVE);
        text(-1000418, "The heat");
        text(-1000422, "Where am I");
        Creature ringo = follower(RINGO, RINGO_QUEST);
        assertEquals(Posture.UNIT_STAND_STATE_DEAD, ringo.posture.standState(), "he lies on the ground");
        client.acceptQuest(world, ringo.guid, RINGO_QUEST);
        assertEquals(Posture.UNIT_STAND_STATE_STAND, ringo.posture.standState());
        run(29_000);
        assertFalse(heard("The heat"));
        run(1_500);
        assertTrue(heard("The heat"));
        assertEquals(Posture.UNIT_STAND_STATE_SLEEP, ringo.posture.standState());
        float there = ringo.x;
        walk(30);
        assertEquals(there, ringo.x, 0.5, "he cannot go on");

        walk(-28);
        client.castSpell(world, REVIVE, 1, ringo.guid);
        assertTrue(heard("Where am I"));
        assertEquals(Posture.UNIT_STAND_STATE_STAND, ringo.posture.standState());
        walk(30);
        run(2_000);
        assertTrue(ringo.distance2d(p) <= 4);
        client.clear();
        run(60_000);
        assertTrue(heard("The heat"), "and a minute later he faints again");
    }

    @Test
    void shayWhenSheWandersOffShouldComeBackForTheBell() {
        world.objectMgr.dbScriptData.random = bound -> 0;
        spell(BELL, SpellEngine.EFFECT_DUMMY, 0, 0);
        p.spells.add(BELL);
        text(-1001114, "begins to wander off");
        text(-1001111, "quite an adventure");
        Creature shay = follower(SHAY, SHAY_QUEST);
        client.acceptQuest(world, shay.guid, SHAY_QUEST);
        run(29_000);
        assertTrue(shay.distance2d(p) <= 4);
        run(20_000);
        assertTrue(heard("begins to wander off"));
        assertTrue(shay.distance2d(p) > 5, "away from the player");
        assertFalse(heard("quite an adventure"));

        client.castSpell(world, BELL, 1, shay.guid);
        run(10_000);
        assertTrue(shay.distance2d(p) <= 4);
        assertTrue(heard("quite an adventure"));
    }

    private Creature follower(int entry, int quest) {
        template(entry);
        world.objectMgr.quests.put(quest, new QuestTemplate(quest, "Follow", 1, 84));
        world.objectMgr.questExtras.put(quest, QuestExtras.explore());
        world.objectMgr.questGivers.put(entry, new ArrayList<>(List.of(quest)));
        return place(entry, 2);
    }

    private void template(int entry) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor " + entry, 1, FRIENDLY, HEALTH, 1, 2,
                "", "", 0));
    }

    private void text(int id, String line) {
        world.objectMgr.dbScriptData.put(new BroadcastText(id, line, line, 0, 0, 0, 0));
    }

    /** East at 7 yards a second. */
    private void walk(double yards) {
        for (double left = Math.abs(yards); left > 0; left -= 3.5) {
            float step = (float) (Math.signum(yards) * Math.min(3.5, left));
            client.heartbeat(world, p.x + step, p.y, p.z, yards < 0 ? (float) Math.PI : 0);
            run(500);
        }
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
