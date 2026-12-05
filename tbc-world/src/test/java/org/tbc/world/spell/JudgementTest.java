package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Judgement consumes the active seal and unleashes its judgement spell. */
class JudgementTest {
    private static final int JUDGEMENT = 20271;
    private static final int JUDGEMENT_TRAINER = 10321;
    private static final int JUDGEMENT_OF_RIGHTEOUSNESS = 20187;
    private static final int SEAL_OF_THE_CRUSADER = 21082;
    private static final int JUDGEMENT_OF_THE_CRUSADER = 21183;
    /** SPELL_SCHOOL_MASK_HOLY — JoC raises holy damage taken. */
    private static final int SCHOOL_MASK_HOLY = 2;

    @Test
    void castWhenSealOfRighteousnessIsUpShouldRemoveItAndDealHolyDamage() {
        Harness h = harness();
        h.paladin.auras.add(new Unit.Aura(SpellEngine.SEAL_OF_RIGHTEOUSNESS, 1_800_000, 1));
        int before = h.target.health();
        assertTrue(h.engine.cast(h.paladin, h.map, 0, JUDGEMENT, 1, unit(h.target.guid), (op, payload) -> {}));
        assertEquals(before - 15, h.target.health());
        assertFalse(h.paladin.auras.stream().anyMatch(a -> a.spellId() == SpellEngine.SEAL_OF_RIGHTEOUSNESS));
    }

    @Test
    void castWhenTrainerJudgementAndSealIsUpShouldDealTheSameHolyDamage() {
        Harness h = harness();
        h.paladin.spells.add(JUDGEMENT_TRAINER);
        h.engine.putTemplate(JUDGEMENT_TRAINER, SpellEngine.EFFECT_LEARN_SPELL, 0, 2, 0, 0, 0, 30f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0);
        h.paladin.auras.add(new Unit.Aura(SpellEngine.SEAL_OF_RIGHTEOUSNESS, 1_800_000, 1));
        int before = h.target.health();
        assertTrue(h.engine.cast(h.paladin, h.map, 0, JUDGEMENT_TRAINER, 1, unit(h.target.guid), (op, payload) -> {}));
        assertEquals(before - 15, h.target.health());
        assertFalse(h.paladin.auras.stream().anyMatch(a -> a.spellId() == SpellEngine.SEAL_OF_RIGHTEOUSNESS));
    }

    @Test
    void castWhenNoSealShouldLeaveTheTargetUnharmed() {
        Harness h = harness();
        int before = h.target.health();
        assertTrue(h.engine.cast(h.paladin, h.map, 0, JUDGEMENT, 1, unit(h.target.guid), (op, payload) -> {}));
        assertEquals(before, h.target.health());
    }

    @Test
    void castWhenSealOfTheCrusaderIsUpShouldRemoveItAndApplyCrusaderDebuff() {
        Harness h = harness();
        h.paladin.auras.add(new Unit.Aura(SEAL_OF_THE_CRUSADER, 30_000, 1));
        int before = h.target.health();
        assertTrue(h.engine.cast(h.paladin, h.map, 0, JUDGEMENT, 1, unit(h.target.guid), (op, payload) -> {}));
        assertEquals(before, h.target.health());
        assertFalse(h.paladin.auras.stream().anyMatch(a -> a.spellId() == SEAL_OF_THE_CRUSADER));
        assertTrue(h.target.hasAura(JUDGEMENT_OF_THE_CRUSADER));
        assertEquals(22, h.target.damageTakenBonus(SCHOOL_MASK_HOLY));
    }

    private static Harness harness() {
        SpellEngine engine = SpellEngine.alwaysHit();
        engine.putTemplate(JUDGEMENT, SpellEngine.EFFECT_SCRIPT, 0, 2, 0, 0, 0, 30f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0);
        engine.putTemplate(JUDGEMENT_OF_RIGHTEOUSNESS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2, 0, 15, 15, 30f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0);
        engine.putTemplate(JUDGEMENT_OF_THE_CRUSADER, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN, 2, 0, 22, 22, 30f,
                0, 0, 0, 20_000,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, SCHOOL_MASK_HOLY, 0, 0);
        Player paladin = new Player();
        paladin.guid = 1;
        paladin.level = 4;
        paladin.spells.add(JUDGEMENT);
        paladin.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100);
        paladin.setPower(100);
        paladin.relocate(0, 0, 0, 0);
        Creature target = new Creature();
        target.guid = 2;
        target.applyTemplate(6, "Mana Wyrm", 1, 7, 42, 1);
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(200);
        target.relocate(0, 0, 0, 0);
        GameMap map = new GameMap(0, 0);
        map.add(paladin);
        map.add(target);
        return new Harness(engine, paladin, target, map);
    }

    private static WowBuffer unit(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(guid);
        return b;
    }

    private record Harness(SpellEngine engine, Player paladin, Creature target, GameMap map) {}
}
