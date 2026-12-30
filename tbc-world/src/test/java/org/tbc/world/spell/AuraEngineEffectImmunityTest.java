package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-215 — SPELL_AURA_EFFECT_IMMUNITY (37).
 * CMaNGOS HandleAuraModEffectImmunity → ApplySpellImmune(IMMUNITY_EFFECT, miscvalue).
 */
class AuraEngineEffectImmunityTest {
    /** Immune to EFFECT_SCHOOL_DAMAGE (2) via EffectMiscValue. */
    private static final SpellInfo IMMUNE_SCHOOL_DMG = new SpellInfo(
            999137, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_EFFECT_IMMUNITY, 0, 0, 1, 1, 0f, SpellEngine.EFFECT_SCHOOL_DAMAGE);

    @Test
    void applyAuraWhenEffectImmunityShouldBlockMatchingEffect() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_EFFECT_IMMUNITY));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, IMMUNE_SCHOOL_DMG);

        assertTrue(player.hasAura(999137));
        assertTrue(player.immunities.isImmuneToEffect(SpellEngine.EFFECT_SCHOOL_DAMAGE));
        assertFalse(player.immunities.isImmuneToEffect(SpellEngine.EFFECT_HEAL));
    }

    @Test
    void unapplyWhenEffectImmunityShouldClearImmunity() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, IMMUNE_SCHOOL_DMG);
        eng.auras().unapply(player, IMMUNE_SCHOOL_DMG);
        assertFalse(player.immunities.isImmuneToEffect(SpellEngine.EFFECT_SCHOOL_DAMAGE));
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, IMMUNE_SCHOOL_DMG);
        assertFalse(dead.immunities.isImmuneToEffect(SpellEngine.EFFECT_SCHOOL_DAMAGE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999138, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_EFFECT_IMMUNITY,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToEffect(0));
        new AuraEngine().apply(null, IMMUNE_SCHOOL_DMG);
        new AuraEngine().unapply(null, IMMUNE_SCHOOL_DMG);
    }
}
