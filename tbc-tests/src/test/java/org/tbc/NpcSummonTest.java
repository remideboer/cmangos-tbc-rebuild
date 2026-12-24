package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAiStore.SummonSpot;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-131..133: scripts that call creatures, and that answer when those come or die. */
class NpcSummonTest extends NpcScriptFixture {
    private static final int HELPER = 60_900;

    private List<Creature> helpers() {
        return map.creatures.values().stream().filter(c -> c.entry == HELPER)
                .sorted(Comparator.comparingLong(c -> c.guid)).toList();
    }

    private void helperTemplate(int faction) {
        world.objectMgr.creatures.put(HELPER, new CreatureTemplate(HELPER, "Helper", 1, faction, HEALTH, 1, 0,
                "EventAI", "", 0));
    }

    /** Sethir the Ancient: three helpers at the pull, each on a place of its own, all on the player. */
    @Test
    void helpersComeAtThePullAndAttack() {
        helperTemplate(MONSTER);
        EventAi.Action call = act(EventAi.ACTION_SPAWN, HELPER, EventAi.TARGET_HOSTILE, 5_000);
        Creature boss = npc(MONSTER, 3, row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, call, call, call));
        hit(boss);
        List<Creature> came = helpers();
        assertEquals(3, came.size());
        for (Creature c : came) {
            assertTrue(client.sawCreateObject(c.guid));
            assertEquals(p.guid, c.victim);
            assertTrue(c.distance2d(boss) < 3);
            assertEquals(0L, c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY), "no minion in the client");
        }
        assertTrue(came.get(0).distance2d(came.get(1)) > 1);
        assertTrue(came.get(1).distance2d(came.get(2)) > 1);
        int before = p.health();
        run(3_000);
        assertTrue(p.health() < before);
        run(5_000);
        assertEquals(3, helpers().size(), "they stay while they fight");
    }

    /** Princess Theradras: the spirit appears on its own spot after the death, fights nobody and leaves in time. */
    @Test
    void aSpiritAppearsAtItsSpotAndLeavesAgain() {
        helperTemplate(35);
        world.objectMgr.eventAiStore.put(21, new SummonSpot(p.x + 12, p.y + 4, p.z, 1.5f, 3_000));
        Creature boss = npc(7, 3, row(EventAi.EVENT_DEATH, 0, 0, 0, 0, 0,
                act(EventAi.ACTION_SUMMON_ID, HELPER, EventAi.TARGET_SELF, 21)));
        boss.setHealth(1);
        while (boss.alive()) {
            hit(boss);
            run(500);
        }
        Creature spirit = helpers().getFirst();
        assertEquals(p.x + 12, spirit.x, 0.1);
        assertEquals(1.5f, spirit.o, 0.01);
        assertTrue(client.sawCreateObject(spirit.guid));
        assertEquals(0L, spirit.victim);
        client.clear();
        run(4_000);
        assertTrue(helpers().isEmpty());
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
    }

    /** A row of creature_ai_summons or creature_template that does not exist calls nobody. */
    @Test
    void withoutPlaceOrTemplateNobodyComes() {
        helperTemplate(MONSTER);
        int before = map.creatures.size();
        Creature boss = npc(MONSTER, 3, row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0,
                act(EventAi.ACTION_SUMMON_ID, HELPER, EventAi.TARGET_HOSTILE, 99),
                act(EventAi.ACTION_SPAWN, 60_901, EventAi.TARGET_HOSTILE, 5_000)));
        hit(boss);
        assertEquals(before + 1, map.creatures.size());
    }

    /** Rexxar takes revenge for Misha; the other death does not count, nor one within the repeat time. */
    @Test
    void theSummonerAnswersToArrivalAndDeath() {
        helperTemplate(MONSTER);
        EventAi.Action call = act(EventAi.ACTION_SPAWN, HELPER, EventAi.TARGET_HOSTILE, 60_000);
        Creature rexxar = npc(MONSTER, 3,
                row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, call, call),
                row(EventAi.EVENT_SUMMONED_UNIT, REPEAT, HELPER, 0, 0, 0, act(EventAi.ACTION_EMOTE, 5)),
                row(EventAi.EVENT_SUMMONED_JUST_DIED, REPEAT, 60_901, 0, 0, 0, act(EventAi.ACTION_EMOTE, 7)),
                row(EventAi.EVENT_SUMMONED_JUST_DIED, REPEAT, HELPER, 60_000, 60_000, 0, act(EventAi.ACTION_EMOTE, 15)));
        hit(rexxar);
        run(500);
        assertEquals(List.of(5, 5), gestures(rexxar.guid));
        client.clear();
        for (Creature c : helpers()) {
            c.setHealth(1);
            c.meleeEnabled = false;
            while (c.alive()) {
                hit(c);
                run(500);
            }
        }
        run(1_000);
        assertEquals(List.of(15), gestures(rexxar.guid));
        assertNotEquals(0L, helpers().size());
        assertFalse(helpers().getFirst().alive());
    }
}
