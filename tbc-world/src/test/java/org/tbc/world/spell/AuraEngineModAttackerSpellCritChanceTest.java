package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-286 — SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE (179).
 * CMaNGOS HandleNoImmediateEffect; SpellCriticalBonus GetTotalAuraModifierByMiscMask.
 */
class AuraEngineModAttackerSpellCritChanceTest {
    private static final int SCHOOL_MASK_FIRE = 4;
    private static final int SCHOOL_MASK_FROST = 16;

    private static final SpellEngine.SpellInfo ATTACKER_CRIT = new SpellEngine.SpellInfo(
            999179, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE, 0, 0, 6, 6, 0f, SCHOOL_MASK_FIRE);

    @Test
    void applyAuraWhenAttackerSpellCritChanceShouldRaiseBonusForSchoolMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, ATTACKER_CRIT);
        assertTrue(victim.hasAura(999179));
        assertEquals(6, victim.attackerSpellCritChanceBonus(SCHOOL_MASK_FIRE));
        assertEquals(0, victim.attackerSpellCritChanceBonus(SCHOOL_MASK_FROST));
    }

    @Test
    void unapplyWhenAttackerSpellCritChanceShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, ATTACKER_CRIT);
        eng.auras().unapply(victim, ATTACKER_CRIT);
        assertEquals(0, victim.attackerSpellCritChanceBonus(SCHOOL_MASK_FIRE));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, ATTACKER_CRIT);
        assertEquals(0, dead.attackerSpellCritChanceBonus(SCHOOL_MASK_FIRE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999187, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999188, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE,
                0, 0, 6, 6, 0f, 0));
        assertEquals(0, player.attackerSpellCritChanceBonus(SCHOOL_MASK_FIRE));
        new AuraEngine().apply(null, ATTACKER_CRIT);
        new AuraEngine().unapply(null, ATTACKER_CRIT);
    }
}
