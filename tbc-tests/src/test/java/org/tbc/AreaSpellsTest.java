package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.dbscript.AreaSpells;
import org.tbc.world.dbscript.Condition;
import org.tbc.world.entity.Player;
import org.tbc.world.map.AreaTable;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellAreas;
import org.tbc.world.spell.SpellAreas.Row;
import org.tbc.world.spell.SpellAreas.Who;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-751 to 753 and 759: auras that belong to an area. */
class AreaSpellsTest extends NpcScriptFixture {
    private static final int DISGUISE = 40_214;
    private static final int LOOKS = 40_216;
    private static final int FLASK = 41_611;
    private static final int POWER = 41_604;
    private static final int VISIONS = 17_623;
    private static final int QUEST = 11_013;
    private static final int CONDITION = 9_001;
    private static final int FACTION = 1_038;
    private static final int REVERED = 6;
    private static final int HERE = AreaTable.ELWYNN_FOREST;
    private static final int THERE = AreaTable.DUROTAR;
    private static final int FEMALE = 1;
    private static final int REQUIRES_AREA = 0x60;

    private SpellAreas areas;

    @BeforeEach
    void auras() {
        areas = world.spells.rules.areas;
        for (int id : new int[] {DISGUISE, FLASK, POWER}) {
            spell(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1);
        }
        go(THERE);
    }

    /** TP-SL34-751 */
    @Test
    void aDisguiseShouldComeWithTheQuestAndStayInItsArea() {
        areas.put(new Row(DISGUISE, HERE, new Who(0, QUEST, true, 0, 0, SpellAreas.EITHER_GENDER), 0, true));
        go(HERE);
        assertFalse(p.hasAura(DISGUISE), "not without the quest");
        p.questLogId[0] = QUEST;
        look(1_100);
        assertTrue(p.hasAura(DISGUISE));
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        go(THERE);
        assertFalse(p.hasAura(DISGUISE));
        p.questLogId[0] = 0;
        p.rewardedQuests.add(QUEST);
        go(HERE);
        assertTrue(p.hasAura(DISGUISE));
    }

    /** TP-SL34-751 */
    @Test
    void theDisguiseShouldChangeTheLooksForAsLongAsItLasts() {
        spell(LOOKS, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1);
        areas.put(new Row(DISGUISE, HERE, Who.ANYONE, 0, true));
        go(HERE);
        assertTrue(p.hasAura(LOOKS));
        go(THERE);
        assertFalse(p.hasAura(LOOKS));
    }

    /** TP-SL34-751 */
    @Test
    void whoClicksItAwayIsWithoutItUntilTheNextVisit() {
        areas.put(new Row(DISGUISE, HERE, Who.ANYONE, 0, true));
        go(HERE);
        WowBuffer b = new WowBuffer(4);
        b.putU32(DISGUISE);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, b.array());
        look(5_000);
        assertFalse(p.hasAura(DISGUISE));
        go(THERE);
        go(HERE);
        assertTrue(p.hasAura(DISGUISE));
    }

    /** TP-SL34-752 */
    @Test
    void aFlaskOfShattrathShouldWorkOnlyInItsRaids() {
        areas.put(new Row(POWER, HERE, Who.ANYONE, FLASK, true));
        p.spells.add(FLASK);
        client.castSpell(world, FLASK, 1, p.guid);
        look(1_100);
        assertFalse(p.hasAura(POWER));
        go(HERE);
        assertTrue(p.hasAura(POWER));
        p.auras.removeIf(a -> a.spellId() == FLASK);
        look(1_100);
        assertFalse(p.hasAura(POWER));
        areas.put(new Row(DISGUISE, HERE, Who.ANYONE, -FLASK, true));
        go(THERE);
        go(HERE);
        assertTrue(p.hasAura(DISGUISE), "for who has no flask");
    }

    /** TP-SL34-753 */
    @Test
    void aSpellOfOneAreaShouldBeRefusedElsewhere() {
        areas.putArea(DISGUISE, HERE);
        assertEquals(REQUIRES_AREA, refused());
        areas.putArea(DISGUISE, 0);
        areas.put(new Row(DISGUISE, HERE, Who.ANYONE, 0, false));
        assertEquals(REQUIRES_AREA, refused());
        go(HERE);
        assertFalse(p.hasAura(DISGUISE), "it does not come by itself");
        assertEquals(-1, refused());
        assertTrue(p.hasAura(DISGUISE));
        go(THERE);
        assertFalse(p.hasAura(DISGUISE));
    }

    /** TP-SL34-753 */
    @Test
    void raceGenderQuestsAndReputationShouldDecide() {
        areas.put(new Row(DISGUISE, HERE, new Who(0, 0, false, 0, 1 << p.race - 1, FEMALE), 0, true));
        areas.put(new Row(POWER, HERE, new Who(CONDITION, 0, false, 0, 0, 0), 0, true));
        areas.put(new Row(FLASK, HERE, new Who(0, 0, false, QUEST, 0, SpellAreas.EITHER_GENDER), 0, true));
        world.objectMgr.dbScriptData.put(
                new Condition(CONDITION, Condition.REPUTATION_AT_LEAST, FACTION, REVERED, 0, 0, 0));
        p.rewardedQuests.add(QUEST);
        p.gender = 0;
        go(HERE);
        assertFalse(p.hasAura(DISGUISE) || p.hasAura(POWER) || p.hasAura(FLASK));
        go(THERE);
        p.gender = FEMALE;
        p.rewardedQuests.clear();
        p.reputations.add(FACTION, 30_000);
        go(HERE);
        assertTrue(p.hasAura(DISGUISE) && p.hasAura(POWER) && p.hasAura(FLASK));
    }

    /** What the world does for every session in a step. */
    /** TP-SL34-759: the Spectral Essence is a trinket that shows the dead of Caer Darrow, and only there. */
    @Test
    void aWornTrinketShouldGiveItsBuffInItsArea() {
        world.spells.putTemplate(VISIONS, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INVISIBILITY_DETECTION,
                1, 0, 1_000, 1_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0);
        areas.putArea(VISIONS, HERE);
        p.gear.spells.add(VISIONS);
        look(1_100);
        assertFalse(p.hasAura(VISIONS));
        go(HERE);
        assertTrue(p.hasAura(VISIONS));
        go(THERE);
        assertFalse(p.hasAura(VISIONS));
        go(HERE);
        assertTrue(p.hasAura(VISIONS), "back on every visit");
        p.gear.spells.remove(Integer.valueOf(VISIONS));
        look(1_100);
        assertFalse(p.hasAura(VISIONS), "taken off");
    }

    private void look(int ms) {
        for (int t = 0; t < ms; t += 100) {
            run(100);
            AreaSpells.step(world, map, p);
        }
    }

    private int refused() {
        p.spells.add(DISGUISE);
        client.clear();
        client.castSpell(world, DISGUISE, 1, p.guid);
        return client.saw(Opcodes.SMSG_CAST_RESULT) ? client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF : -1;
    }

    private void go(int area) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(area);
        client.handle(world, Opcodes.CMSG_ZONEUPDATE, b.array());
        look(1_100);
    }
}
