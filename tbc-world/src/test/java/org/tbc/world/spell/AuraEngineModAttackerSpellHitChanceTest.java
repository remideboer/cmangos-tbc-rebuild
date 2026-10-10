package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-292 — SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE (186).
 * CMaNGOS HandleNoImmediateEffect; MagicSpellHitResult GetTotalAuraModifierByMiscMask.
 */
class AuraEngineModAttackerSpellHitChanceTest {
    private static final int SCHOOL_MASK_FIRE = 4;

    private static final SpellEngine.SpellInfo HIT = new SpellEngine.SpellInfo(
            999186, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE, 0, 0, -4, -4, 0f, SCHOOL_MASK_FIRE);

    @Test
    void applyAuraWhenAttackerSpellHitChanceShouldRaiseBonusForSchoolMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, HIT);
        assertTrue(victim.hasAura(999186));
        assertEquals(-4, victim.attackerSpellHitChanceBonus(SCHOOL_MASK_FIRE));
        assertEquals(0, victim.attackerSpellHitChanceBonus(2));
    }

    @Test
    void unapplyWhenAttackerSpellHitChanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, HIT);
        eng.auras().unapply(victim, HIT);
        assertEquals(0, victim.attackerSpellHitChanceBonus(SCHOOL_MASK_FIRE));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HIT);
        assertEquals(0, dead.attackerSpellHitChanceBonus(SCHOOL_MASK_FIRE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999293, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999294, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE,
                0, 0, -4, -4, 0f, 0));
        assertEquals(0, player.attackerSpellHitChanceBonus(SCHOOL_MASK_FIRE));
        new AuraEngine().apply(null, HIT);
        new AuraEngine().unapply(null, HIT);
    }
}
