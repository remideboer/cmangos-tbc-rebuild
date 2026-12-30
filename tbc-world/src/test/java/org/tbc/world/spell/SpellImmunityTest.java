package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CMaNGOS Creature::IsImmuneToSpell and IsImmuneToSpellEffect; Unit::HandleRemoveByDamageChanceProc. */
class SpellImmunityTest {
    private static final int SPELL = 99_031;
    private static final int STUN = 12;
    private static final int SNARE = 11;

    private final SpellEngine engine = new SpellEngine(() -> 0.99);
    private final Player caster = new Player();
    private final Creature boss = creature(7);

    @Test
    void aStunHasNoEffectOnTheImmuneButTheCasterStaysExposedToItsOwn() {
        stunAnd(0);
        engine.rules.immunity.putCreature(7, 1 << STUN - 1, 0);
        engine.rules.immunity.putSpell(SPELL, false, STUN);
        engine.apply(caster, boss, engine.catalog.info(SPELL));
        assertFalse(boss.stunnedOrConfused());
        assertTrue(engine.rules.immunity.whole(engine, caster, boss, engine.catalog.info(SPELL)));
        assertFalse(engine.rules.immunity.whole(engine, caster, creature(8), engine.catalog.info(SPELL)));
        engine.apply(boss, boss, engine.catalog.info(SPELL));
        assertTrue(boss.stunnedOrConfused(), "IsImmuneToSpell does not count on itself");
    }

    @Test
    void theWholeSpellFailsOnlyWhenEveryEffectDoes() {
        stunAnd(AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED);
        SpellImmunity.Effect stun = new SpellImmunity.Effect(SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STUN, STUN);
        SpellImmunity.Effect snare = new SpellImmunity.Effect(SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, SNARE);
        engine.rules.immunity.putSpell(SPELL, false, 0, stun, snare);
        engine.rules.immunity.putCreature(7, 1 << STUN - 1, 0);
        assertFalse(engine.rules.immunity.whole(engine, caster, boss, engine.catalog.info(SPELL)));
        assertTrue(engine.rules.immunity.stops(engine, caster, boss, engine.catalog.info(SPELL)));
        engine.rules.immunity.putCreature(7, 1 << STUN - 1 | 1 << SNARE - 1, 0);
        assertTrue(engine.rules.immunity.whole(engine, caster, boss, engine.catalog.info(SPELL)));
    }

    @Test
    void theChanceToBreakGrowsWithTheDamageAndShrinksWithTheLevel() {
        assertEquals(1.0, AuraBreaks.chance(8, 50));
        assertEquals(0.5, AuraBreaks.chance(10, 50));
        assertEquals(0.125, AuraBreaks.chance(70, 200), 1e-9);
    }

    private void stunAnd(int secondAura) {
        engine.catalog.putTemplate(SPELL, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 1, 0, 0, 0, 30f,
                0, 0, 0, 5_000, secondAura == 0 ? 0 : SpellEngine.EFFECT_APPLY_AURA, secondAura, 0, 0,
                0, 0, 0, 0, 0, 0);
    }

    private static Creature creature(int entry) {
        Creature c = new Creature();
        c.entry = entry;
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        c.setHealth(100);
        return c;
    }
}
