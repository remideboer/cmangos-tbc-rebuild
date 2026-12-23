package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.Condition;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-122..127: what EventAI rows change about the NPC itself: pose, mount, look, template, place and summons. */
class NpcLookTest extends NpcScriptFixture {
    private static final int FRIENDLY = 12;
    private static final int KNEELING = 8;
    private static final int HORSE = 2_327;
    private static final int GHOST = 5_555;
    private static final int OTHER = 61_000;

    /** TP-SL34-122: a kneeling, mounted NPC gets up and off its horse when the fight begins. */
    @Test
    void anNpcGetsUpAndDismountsToFight() {
        Creature c = npc(FRIENDLY, 2,
                row(EventAi.EVENT_SPAWNED, 0, 0, 0, 0, 0, act(EventAi.ACTION_SET_STAND_STATE, KNEELING),
                        act(EventAi.ACTION_MOUNT, 0, HORSE, 0), act(EventAi.ACTION_SET_SHEATH, 2)),
                row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, act(EventAi.ACTION_SET_STAND_STATE, 0),
                        act(EventAi.ACTION_MOUNT, 0), act(EventAi.ACTION_SOUND, 5_896)));
        run(1_200);
        assertEquals(KNEELING, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(HORSE, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(2, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
        client.clear();
        world.engage(c, p);
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(5_896, WowClientDouble.u32le(client.payload(Opcodes.SMSG_PLAY_SOUND), 0));
    }

    /** TP-SL34-123: another shape in the fight, its own again after its death. */
    @Test
    void aChangedLookEndsWithTheLifeOfTheNpc() {
        Creature c = npc(MONSTER, 2,
                row(EventAi.EVENT_HP, 0, 50, 0, 0, 0, act(EventAi.ACTION_MORPH, 0, GHOST, 0),
                        act(EventAi.ACTION_SET_STAND_STATE, 1), act(EventAi.ACTION_EMOTE, 69)));
        int own = c.getInt(UpdateFields.UNIT_FIELD_DISPLAYID);
        hit(c);
        c.setHealth(HEALTH / 4);
        run(1_500);
        assertEquals(GHOST, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        world.combat.respawn(c);
        assertEquals(own, c.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(0, c.getInt(UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(0, c.getInt(UpdateFields.UNIT_NPC_EMOTESTATE));
    }

    /** TP-SL34-123: a Wyrmcult Acolyte turns into a dragonkin and goes on with the fight, by its new rows. */
    @Test
    void anNpcThatBecomesAnotherFightsOnAsThatOne() {
        world.objectMgr.creatures.put(OTHER, new CreatureTemplate(OTHER, "Dragonkin", GHOST, MONSTER, HEALTH, 1, 0,
                "EventAI", "", 0));
        world.objectMgr.eventAiStore.put(OTHER, row(EventAi.EVENT_TIMER_IN_COMBAT, REPEAT, 1_000, 1_000, 1_000, 1_000,
                act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_HOSTILE, 0)));
        Creature c = npc(MONSTER, 2, row(EventAi.EVENT_HP, 0, 50, 0, 0, 0, act(EventAi.ACTION_UPDATE_TEMPLATE, OTHER)));
        hit(c);
        run(1_000);
        c.setHealth(HEALTH / 4);
        run(4_000);
        assertEquals(OTHER, client.valuesField(c.guid, UpdateFields.OBJECT_FIELD_ENTRY));
        assertTrue(c.inCombat);
        assertTrue(casts(c, BOLT) > 0);
        assertTrue(c.health() <= HEALTH / 4 + 1);
    }

    /** TP-SL34-124: Infinite Assassin: the invisibility it waits in ends with the pull. */
    @Test
    void aSpellTheNpcWaitedInEnds() {
        Creature c = npc(FRIENDLY, 2, row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0,
                act(EventAi.ACTION_REMOVE_AURAS, EventAi.TARGET_SELF, BUFF, 0)));
        world.sendEventAiCast(map, c, c, BUFF);
        assertTrue(c.hasAura(BUFF));
        world.engage(c, p);
        assertFalse(c.hasAura(BUFF));
    }

    /** TP-SL34-125: it turns to whoever cast on it, and back a moment later. */
    @Test
    void anNpcTurnsToYouAndBack() {
        Creature c = npc(FRIENDLY, 3, row(EventAi.EVENT_SPELLHIT, 0, BUFF, 0, 0, 0,
                        act(EventAi.ACTION_SET_FACING, EventAi.TARGET_INVOKER, 0, 0)),
                row(EventAi.EVENT_TIMER_OOC, 0, 2_000, 2_000, 0, 0, act(EventAi.ACTION_SET_FACING, 0, 1, 0)));
        c.relocate(c.x, c.y, c.z, 1f);
        c.spawnO = 1f;
        world.sendEventAiCast(map, p, c, BUFF);
        assertEquals(Math.PI, c.o, 0.01);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
        run(5_000);
        assertEquals(1f, c.o, 0.01);
    }

    /** TP-SL34-125: Viera Sunwhisper goes on her way after the gift; another only waits a while. */
    @Test
    void anNpcStartsAndPausesItsRoute() {
        Creature c = npc(FRIENDLY, 3, row(EventAi.EVENT_SPELLHIT, 0, BUFF, 0, 0, 0,
                        act(EventAi.ACTION_CHANGE_MOVEMENT, MotionMaster.RANDOM, 10, 0)),
                row(EventAi.EVENT_SPELLHIT, 0, BOLT, 0, 0, 0, act(EventAi.ACTION_CHANGE_MOVEMENT, MotionMaster.IDLE)));
        run(500);
        assertEquals(MotionMaster.IDLE, c.motion.type());
        world.sendEventAiCast(map, p, c, BUFF);
        assertEquals(MotionMaster.RANDOM, c.motion.type());
        run(15_000);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
        c.eventAi.onSpellHit(c, p, BOLT, 1, new org.tbc.world.world.CreatureCasts(world, map));
        assertEquals(MotionMaster.IDLE, c.motion.type());
    }

    /** TP-SL34-126: healing a Sickly Deer counts for the quest as if it was killed. */
    @Test
    void theSpellOnTheNpcCountsForTheQuest() {
        int quest = 5_930;
        int credit = 12_299;
        world.objectMgr.quests.put(quest, new QuestTemplate(quest, "Curing the Sick", 1, 0, 0, "", "", credit, 1, 0, 0,
                1, 0, 0, 0));
        p.questLogId[0] = quest;
        p.questLogState[0] = 0;
        Creature deer = npc(FRIENDLY, 3, row(EventAi.EVENT_SPELLHIT, 0, BUFF, 0, 0, 0,
                act(EventAi.ACTION_KILLED_MONSTER, credit, EventAi.TARGET_INVOKER, 0)));
        world.sendEventAiCast(map, p, deer, BUFF);
        assertEquals(1, p.questLogState[0]);
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
    }

    /** TP-SL34-127: the elementals of a summoner leave with the end of the fight. */
    @Test
    void whatItSummonedDisappears() {
        world.objectMgr.creatures.put(OTHER, new CreatureTemplate(OTHER, "Servant", GHOST, FRIENDLY, HEALTH, 1, 0,
                "", "", 0));
        Creature boss = npc(FRIENDLY, 3, row(EventAi.EVENT_TIMER_OOC, 0, 1_000, 1_000, 0, 0,
                act(EventAi.ACTION_DESPAWN_GUARDIANS, 0)));
        Creature servant = summonedBy(boss);
        Creature other = summonedBy(npc(FRIENDLY, 8));
        run(5_000);
        assertFalse(map.creatures.containsKey(servant.guid));
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        assertTrue(map.creatures.containsKey(other.guid));
    }

    /** TP-SL34-127: a ritual stops when somebody disturbs it. */
    @Test
    void aRitualStopsAtThePull() {
        Creature c = npc(FRIENDLY, 3, row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0,
                act(EventAi.ACTION_INTERRUPT_SPELL, 3)));
        c.channelInCombat = true;
        c.channelUntilMs = Long.MAX_VALUE;
        c.setInt(UpdateFields.UNIT_CHANNEL_SPELL, BUFF);
        world.engage(c, p);
        assertEquals(0, c.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_CHANNEL_SPELL));
    }

    /** TP-SL34-112: a friendly NPC greets a passer-by; the last words of another are for some players only. */
    @Test
    void rowsKeepToTheirConditionAndTheirFriends() {
        world.objectMgr.dbScriptData.put(new Condition(7, 6, 67, 0, 0, 0, 0));
        Creature greeter = npc(FRIENDLY, 5, new EventAi.Script(EventAi.EVENT_OOC_LOS, 0, 100, 0, 1, 20, 0, 0, 1, 0,
                act(EventAi.ACTION_EMOTE, 3), EventAi.Action.none(), EventAi.Action.none()));
        Creature horde = npc(FRIENDLY, 5, new EventAi.Script(EventAi.EVENT_OOC_LOS, 0, 100, 0, 1, 20, 0, 0, 1, 7,
                act(EventAi.ACTION_EMOTE, 3), EventAi.Action.none(), EventAi.Action.none()),
                row(EventAi.EVENT_DEATH, 0, 7, 0, 0, 0, act(EventAi.ACTION_EMOTE, 4)));
        run(1_500);
        assertEquals(List.of(3), gestures(greeter.guid));
        assertEquals(List.of(), gestures(horde.guid));
        horde.eventAi.onDeath(horde, p, new org.tbc.world.world.CreatureCasts(world, map));
        assertEquals(List.of(), gestures(horde.guid));
    }

    private Creature summonedBy(Creature summoner) {
        Creature c = place(OTHER, 6);
        c.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, summoner.guid);
        map.scriptStage.summoned(c, 0);
        return c;
    }
}
