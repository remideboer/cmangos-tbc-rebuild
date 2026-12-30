package org.tbc;

import org.tbc.world.spell.AuraRemoval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import java.util.List;

/** TP-SL34-760 to 763: raid sets and trinkets that answer one spell of whoever wears them. */
class EncoreTest extends NpcScriptFixture {
    private static final int VANISH = 26_889;
    private static final int CLEAN_ESCAPE = 23_582;
    private static final int CLEAN_ESCAPE_HEALS = 23_583;
    private static final int VESSEL = 45_064;
    private static final int HOLY_ENERGY = 45_062;
    private static final int CORRUPTION = 27_216;
    private static final int IMMOLATE = 27_215;
    private static final int WORSE_CORRUPTION = 37_401;
    private static final int SHADOW_BOLT = 27_209;
    private static final int CORRUPTOR = 37_384;
    private static final int REGROWTH = 26_980;
    private static final int DREAMWALKER = 28_744;
    private static final int CLAW = 28_750;
    private static final int WARLOCK = 5;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final int SHADOW = 32;
    private static final int NO_AURA = 0;

    private Creature foe;

    @BeforeEach
    void scene() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
        p.setHealth(1_000);
    }

    /** TP-SL34-760 */
    @Test
    void aRogueInNightslayerShouldHealWithVanish() {
        family(VANISH, ROGUE, 0x800L);
        put(VANISH, SpellEngine.EFFECT_SANCTUARY, 0, 1, 0);
        put(CLEAN_ESCAPE_HEALS, SpellEngine.EFFECT_HEAL, 0, 1, 500);
        cast(VANISH, p.guid);
        assertEquals(1_000, p.health());
        p.gear.spells.add(CLEAN_ESCAPE);
        p.cooldowns.clearIf(id -> true);
        cast(VANISH, p.guid);
        assertEquals(1_500, p.health());
    }

    /** TP-SL34-761 */
    @Test
    void theVialOfTheSunwellShouldReleaseWhatItStored() {
        put(VESSEL, SpellEngine.EFFECT_HEAL, 0, 1, 0);
        put(HOLY_ENERGY, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 100);
        world.spells.rules.enchants.putStackLimit(HOLY_ENERGY, 20);
        for (int i = 0; i < 7; i++) {
            world.spells.apply(p, p, world.spells.catalog.info(HOLY_ENERGY), world.nowMs());
        }
        cast(VESSEL, p.guid);
        assertEquals(1_700, p.health());
        assertFalse(p.hasAura(HOLY_ENERGY));
    }

    /** TP-SL34-762 */
    @Test
    void aShadowBoltShouldMakeCorruptionWorseForACorruptor() {
        dot(CORRUPTION, 0x2L);
        dot(IMMOLATE, 0x4L);
        put(SHADOW_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 1);
        put(WORSE_CORRUPTION, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, SHADOW, 10);
        cast(CORRUPTION, foe.guid);
        assertEquals(100, tick());
        answers(CORRUPTOR, ProcRules.DEAL_HARMFUL_SPELL);
        cast(SHADOW_BOLT, foe.guid);
        assertTrue(foe.hasAura(WORSE_CORRUPTION));
        assertEquals(110, tick());
        AuraRemoval.unapply(world.spells, foe, CORRUPTION);
        foe.auras.removeIf(a -> a.spellId() == CORRUPTION);
        cast(IMMOLATE, foe.guid);
        assertEquals(100, tick(), "only Corruption");
    }

    /** TP-SL34-763 */
    @Test
    void aRegrowthShouldArmorTheOneItHeals() {
        put(REGROWTH, SpellEngine.EFFECT_HEAL, 0, 1, 100);
        put(CLAW, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH, 1, 50);
        cast(REGROWTH, p.guid);
        assertFalse(p.hasAura(CLAW));
        answers(DREAMWALKER, ProcRules.DEAL_HELPFUL_SPELL);
        cast(REGROWTH, p.guid);
        assertTrue(p.hasAura(CLAW));
    }

    private int tick() {
        int before = foe.health();
        run(3_000);
        return before - foe.health();
    }

    private void answers(int bonus, int flags) {
        world.spells.rules.procRules.put(new ProcRules.Rule(bonus, "set " + bonus, 1, true, flags, 100, 0, 0, -1, 0,
                List.of(new ProcRules.Effect(AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS, 0, 1, 0L)),
                ProcRules.Event.NONE));
        p.gear.spells.add(bonus);
    }

    private void cast(int spell, long target) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, target);
    }

    private void dot(int id, long flags) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, SHADOW, 0,
                100, 100, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
        family(id, WARLOCK, flags);
    }

    private void put(int id, int effect, int aura, int school, int amount) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, 100f, 0, 0, 0,
                aura == NO_AURA ? 0 : 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private void family(int id, int family, long flags) {
        world.spells.rules.put(id, new SpellRules.Row(family, flags, 0, 1f, 0f, 0, 0));
    }
}
