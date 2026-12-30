package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-216 — SPELL_AURA_STATE_IMMUNITY (38).
 * CMaNGOS HandleAuraModStateImmunity → ApplySpellImmune(IMMUNITY_STATE, miscvalue).
 */
class AuraEngineStateImmunityTest {
    /** Immune to SPELL_AURA_MOD_STUN (12) via EffectMiscValue. */
    private static final SpellInfo IMMUNE_STUN = new SpellInfo(
            999138, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_STATE_IMMUNITY, 0, 0, 1, 1, 0f, AuraEngine.SPELL_AURA_MOD_STUN);

    @Test
    void applyAuraWhenStateImmunityShouldBlockMatchingAura() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_STATE_IMMUNITY));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, IMMUNE_STUN);

        assertTrue(player.hasAura(999138));
        assertTrue(player.immunities.isImmuneToAura(AuraEngine.SPELL_AURA_MOD_STUN));
        assertFalse(player.immunities.isImmuneToAura(AuraEngine.SPELL_AURA_MOD_ROOT));
    }

    @Test
    void unapplyWhenStateImmunityShouldClearImmunity() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, IMMUNE_STUN);
        eng.auras().unapply(player, IMMUNE_STUN);
        assertFalse(player.immunities.isImmuneToAura(AuraEngine.SPELL_AURA_MOD_STUN));
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, IMMUNE_STUN);
        assertFalse(dead.immunities.isImmuneToAura(AuraEngine.SPELL_AURA_MOD_STUN));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999139, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_STATE_IMMUNITY,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToAura(0));
        new AuraEngine().apply(null, IMMUNE_STUN);
        new AuraEngine().unapply(null, IMMUNE_STUN);
    }
}
