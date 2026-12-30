package org.tbc;

import org.tbc.world.entity.Posture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.escort.Escorts;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** TP-SL34-812 to 815: quests in which the NPC stays where it is and others come to it. */
class SiegeQuestTest extends NpcScriptFixture {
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

    private static final int BANDAGE = 20_804;

    private Creature doctor(int entry, int quest, int... soldiers) {
        extra(soldiers);
        spell(BANDAGE, SpellEngine.EFFECT_DUMMY, 0, 0);
        p.spells.add(BANDAGE);
        Creature doctor = giver(entry, quest);
        client.acceptQuest(world, doctor.guid, quest);
        return doctor;
    }

    private List<Creature> guests() {
        return map.creatures.values().stream().filter(c -> c.temporarySummon && c.alive()).toList();
    }

    private void bandage(Creature c) {
        client.castSpell(world, BANDAGE, 1, c.guid);
    }

    private List<Creature> wounded() {
        return guests().stream().filter(c -> (flags(c) & Unit.UNIT_FLAG_UNINTERACTIBLE) == 0).toList();
    }

    /** TP-SL34-812 */
    @Test
    void triageWhenFifteenPatientsAreBandagedShouldCompleteTheQuest() {
        text(-1000201, "I'm saved");
        text(-1000202, "I'm saved");
        text(-1000203, "I'm saved");
        p.relocate(-3750, -4532, 14, 0);
        Creature doctor = doctor(12939, 6624, 12936, 12937, 12938);
        assertEquals(0, doctor.getInt(UpdateFields.UNIT_NPC_FLAGS), "the doctor has no time to talk");
        run(9_500);
        assertTrue(wounded().isEmpty());
        run(1_000);
        assertTrue(wounded().size() >= 2);
        Creature first = wounded().get(0);
        assertEquals(Posture.UNIT_STAND_STATE_DEAD, first.getInt(UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF, "lies in bed");
        int left = first.health();
        assertTrue(left <= HEALTH * 3 / 4);
        run(8_000);
        assertTrue(first.health() < left * 9 / 10, "bleeding");

        int saved = 0;
        while (saved < 15) {
            assertEquals(0, state(6624), "after " + saved);
            if (wounded().isEmpty()) {
                run(500);
                continue;
            }
            Creature c = wounded().get(0);
            c.setHealth(5_000);
            bandage(c);
            saved++;
            assertFalse(wounded().contains(c), "on its feet");
            if (saved == 1) {
                assertTrue(heard("I'm saved"));
                float x = c.x;
                run(2_000);
                assertTrue(c.x != x, "and on the way out");
                run(3_500);
                assertFalse(map.creatures.containsKey(c.guid));
            }
        }
        assertEquals(COMPLETE, state(6624));
        run(500);
        assertTrue(guests().isEmpty());
        assertEquals(QUEST_GIVER, doctor.getInt(UpdateFields.UNIT_NPC_FLAGS), "here the player hands it in");
    }

    /** TP-SL34-812 */
    @Test
    void triageWhenSixPatientsDieShouldFailAndLetThePlayerTryAgain() {
        p.relocate(-1016, -3500, 62.8f, 0);
        Creature doctor = doctor(12920, 6622, 12923, 12924, 12925);
        int died = 0;
        while (died < 6) {
            assertEquals(0, state(6622), "after " + died);
            if (wounded().isEmpty()) {
                run(500);
                continue;
            }
            Creature c = wounded().get(0);
            c.setHealth(1);
            run(1_000);
            assertFalse(c.alive());
            died++;
        }
        assertEquals(FAILED, state(6622));
        assertFalse(client.saw(Opcodes.SMSG_LOG_XPGAIN));
        run(1_500);
        assertTrue(guests().isEmpty());
        assertEquals(QUEST_GIVER, doctor.getInt(UpdateFields.UNIT_NPC_FLAGS));
    }

    /** TP-SL34-813 */
    @Test
    void bartlebyWhenHeIsBeatenShouldCompleteTheQuestAndLive() {
        Creature bartleby = giver(6090, 1640);
        client.acceptQuest(world, bartleby.guid, 1640);
        run(300);
        assertEquals(p.guid, bartleby.victim);
        strike(bartleby);
        run(500);
        assertTrue(bartleby.alive());
        assertFalse(bartleby.inCombat);
        assertEquals(COMPLETE, state(1640));
        assertEquals(FRIENDLY, bartleby.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
    }

    /** TP-SL34-813 */
    @Test
    void kanatiWhenTheAssassinsAreDeadShouldCompleteTheQuest() {
        extra(10720);
        text(6149, "Galak assassins");
        p.relocate(-4905, -1368, -52.5f, 0);
        Creature kanati = giver(10638, 4966);
        world.objectMgr.waypoints.putSharedPath(10638, List.of(
                new WaypointNode(kanati.x + 1, kanati.y, kanati.z, Float.NaN, 5_000, 0),
                new WaypointNode(kanati.x + 3, kanati.y, kanati.z, Float.NaN, 1_000, 0)));
        client.acceptQuest(world, kanati.guid, 4966);
        run(5_000);
        assertTrue(heard("Galak assassins"));
        assertEquals(3, alive(10720).size());
        alive(10720).forEach(c -> assertEquals(kanati.guid, c.victim));
        assertEquals(0, state(4966));
        alive(10720).forEach(this::kill);
        run(10_000);
        assertEquals(COMPLETE, state(4966));
    }

    private List<WaypointNode> way(Creature from, int points) {
        List<WaypointNode> way = new ArrayList<>();
        for (int i = 1; i <= points; i++) {
            way.add(new WaypointNode(from.x + i, from.y, from.z, Float.NaN, 0, 0));
        }
        return way;
    }

    /** TP-SL34-813 */
    @Test
    void belnistraszWhenHeIsProtectedForTheWholeRitualShouldCompleteTheQuest() {
        extra(7333, 7329, 7335, 7356);
        text(-1129006, "five minutes");
        text(-1129012, "we made it");
        p.relocate(2570, 950, 52.5f, 0);
        spell(12_774, SpellEngine.EFFECT_APPLY_AURA, 4, 0);
        Creature mage = giver(8516, 3525);
        mage.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50 * HEALTH);
        mage.setHealth(50 * HEALTH);
        world.objectMgr.waypoints.putEscortPath(8516, way(mage, 25));
        client.acceptQuest(world, mage.guid, 3525);
        p.relocate(2590, 950, 52.5f, 0);
        run(18_000);
        assertTrue(heard("five minutes"));
        int waves = 0;
        boolean boss = false;
        for (int s = 0; s < 260 && state(3525) == 0; s++) {
            run(1_000);
            if (!guests().isEmpty()) {
                waves++;
                boss |= !alive(7356).isEmpty();
                assertEquals(boss ? 1 : 4, guests().size());
                run(2_000);
                assertTrue(mage.x > p.x + 4, "he goes on with the ritual, whoever hits him");
                guests().forEach(this::kill);
            }
        }
        assertEquals(6, waves);
        assertTrue(boss, "the last one is Plaguemaw");
        assertTrue(heard("we made it"));
        assertEquals(COMPLETE, state(3525));
    }

    /** TP-SL34-813 */
    @Test
    void shaheenWhenXiraxisIsDeadShouldWalkOutAndCompleteTheQuest() {
        extra(18311, 18312, 18313, 18315, 19307, 19666);
        text(17264, "he is dead");
        p.relocate(-330, -170, -0.95f, 0);
        Creature shaheen = giver(19671, 10218);
        shaheen.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50 * HEALTH);
        shaheen.setHealth(50 * HEALTH);
        world.objectMgr.waypoints.putEscortPath(19671, way(shaheen, 45));
        client.acceptQuest(world, shaheen.guid, 10218);
        List<Integer> sizes = new ArrayList<>();
        for (int s = 0; s < 240 && alive(19666).isEmpty(); s++) {
            run(1_000);
            if (guests().size() > 1) {
                sizes.add(guests().size());
                boolean fight = guests().size() == 4;
                run(8_000);
                float stopped = shaheen.x;
                run(2_000);
                assertTrue(fight || stopped == shaheen.x, "not before the way is free");
                guests().forEach(this::kill);
            }
        }
        assertEquals(List.of(4, 4, 2), sizes);
        Creature lord = alive(19666).get(0);
        float x = lord.x;
        float y = lord.y;
        lord.relocate(shaheen.x + 5, shaheen.y, shaheen.z, 0);
        map.reindex(lord, x, y);
        lord.motion.moveIdle();
        run(15_000);
        assertFalse(lord.inCombat, "first they talk");
        run(12_000);
        assertTrue(lord.inCombat);
        assertEquals(0, state(10218));
        kill(lord);
        p.relocate(shaheen.x, shaheen.y, shaheen.z, 0);
        run(15_000);
        assertTrue(heard("he is dead"));
        assertEquals(COMPLETE, state(10218));
    }

    /** TP-SL34-814 */
    @Test
    void counterattackWhenTwentyKolkarAreDeadShouldBringTheWarlord() {
        extra(9456, 9457, 9458, 9523, 9524);
        text(-1010003, "retreating");
        p.relocate(-285, -1890, 92, 0);
        Creature regthar = giver(3389, 4021);
        client.acceptQuest(world, regthar.guid, 4021);
        run(500);
        assertEquals(QUEST_GIVER, regthar.getInt(UpdateFields.UNIT_NPC_FLAGS), "he goes on serving others");
        assertEquals(7, alive(9457).size() + alive(9458).size());
        assertEquals(15, alive(9523).size() + alive(9524).size());

        List<Creature> kolkar = guests().stream().filter(c -> c.entry == 9523 || c.entry == 9524).toList();
        kolkar.forEach(this::kill);
        run(5_000);
        assertEquals(0, alive(9523).size() + alive(9524).size());
        run(8_000);
        assertEquals(15, alive(9523).size() + alive(9524).size(), "others take their place");
        assertTrue(alive(9456).isEmpty());
        kolkar = guests().stream().filter(c -> c.entry == 9523 || c.entry == 9524).limit(5).toList();
        kolkar.forEach(this::kill);
        run(1_500);
        assertEquals(1, alive(9456).size());
        kill(alive(9456).get(0));
        run(1_500);
        assertTrue(heard("retreating"));
        run(61_000);
        assertTrue(guests().isEmpty());
        assertEquals(0, state(4021), "the banner is what counts");
        assertFalse(Escorts.decides(4021));
        assertTrue(Escorts.decides(7622));
    }

    /** TP-SL34-815 */
    @Test
    void erisWhenFiftyPeasantsReachHerShouldCompleteTheQuest() {
        extra(14484, 14485, 14486, 14489);
        text(-1000815, "Be healed");
        text(-1000816, "We are saved");
        p.relocate(3327, -2996, 164.5f, 0);
        Creature eris = giver(14494, 7622);
        spell(23_108, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1);
        client.acceptQuest(world, eris.guid, 7622);
        run(6_000);
        assertEquals(8, alive(14489).size());
        run(5_000);
        assertEquals(11, peasants().size());
        assertTrue(alive(14489).stream().anyMatch(c -> c.inCombat), "the archers shoot at them");
        for (int s = 0; s < 400 && state(7622) == 0; s++) {
            alive(14489).forEach(c -> c.meleeCooldownMs = 60_000);
            peasants().forEach(c -> {
                c.setHealth(HEALTH);
                c.combatMovement = false;
            });
            run(1_000);
        }
        assertEquals(COMPLETE, state(7622));
        assertTrue(heard("Be healed") && heard("We are saved"));
        assertTrue(alive(14489).isEmpty());
        run(12_000);
        assertTrue(guests().isEmpty());
        assertEquals(QUEST_GIVER, eris.getInt(UpdateFields.UNIT_NPC_FLAGS));
    }

    /** TP-SL34-815 */
    @Test
    void erisWhenFifteenPeasantsDieShouldFailTheQuest() {
        extra(14484, 14485, 14486, 14489);
        text(-1000817, "I have failed");
        p.relocate(3327, -2996, 164.5f, 0);
        Creature eris = giver(14494, 7622);
        client.acceptQuest(world, eris.guid, 7622);
        run(11_000);
        peasants().forEach(this::kill);
        run(1_000);
        assertEquals(0, state(7622));
        assertEquals(12, peasants().size(), "the next wave");
        peasants().stream().limit(4).forEach(this::kill);
        run(1_000);
        assertEquals(FAILED, state(7622));
        assertTrue(heard("I have failed"));
        run(10_000);
        assertTrue(guests().isEmpty());
        assertFalse(eris.alive(), "she comes back after her respawn time");
    }

    private List<Creature> peasants() {
        return guests().stream().filter(c -> c.entry == 14484 || c.entry == 14485).toList();
    }
}
