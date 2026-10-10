package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-301 — SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT (199).
 * CMaNGOS HandleNoImmediateEffect; GetHitChance GetTotalAuraModifierByMiscMask.
 */
class AuraEngineModIncreasesSpellPctToHitTest {
    private static final int SCHOOL_MASK_FIRE = 4;

    private static final SpellEngine.SpellInfo HIT = new SpellEngine.SpellInfo(
            999199, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT, 0, 0, 3, 3, 0f, SCHOOL_MASK_FIRE);

    @Test
    void applyAuraWhenIncreasesSpellPctToHitShouldRaiseBonusForSchoolMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT));
        Player caster = new Player();
        caster.setHealth(100);
        eng.apply(caster, caster, HIT);
        assertTrue(caster.hasAura(999199));
        assertEquals(3, caster.increasesSpellPctToHitBonus(SCHOOL_MASK_FIRE));
        assertEquals(0, caster.increasesSpellPctToHitBonus(2));
    }

    @Test
    void unapplyWhenIncreasesSpellPctToHitShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.setHealth(100);
        eng.apply(caster, caster, HIT);
        eng.auras().unapply(caster, HIT);
        assertEquals(0, caster.increasesSpellPctToHitBonus(SCHOOL_MASK_FIRE));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HIT);
        assertEquals(0, dead.increasesSpellPctToHitBonus(SCHOOL_MASK_FIRE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999305, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999306, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT,
                0, 0, 3, 3, 0f, 0));
        assertEquals(0, player.increasesSpellPctToHitBonus(SCHOOL_MASK_FIRE));
        new AuraEngine().apply(null, HIT);
        new AuraEngine().unapply(null, HIT);
    }
}
