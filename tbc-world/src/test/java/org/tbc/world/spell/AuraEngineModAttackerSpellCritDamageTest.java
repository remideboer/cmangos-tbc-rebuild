package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-307 — SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE (205).
 * CMaNGOS HandleNoImmediateEffect; GetCritTakenMultiplier GetTotalAuraModifierByMiscMask.
 */
class AuraEngineModAttackerSpellCritDamageTest {
    private static final int SCHOOL_MASK_FIRE = 4;

    private static final SpellInfo CRIT_DMG = new SpellInfo(
            999205, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE, 0, 0, -20, -20, 0f, SCHOOL_MASK_FIRE);

    @Test
    void applyAuraWhenAttackerSpellCritDamageShouldRaiseVictimBonusForSchool() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT_DMG);
        assertTrue(victim.hasAura(999205));
        assertEquals(-20, victim.damageDone.attackerSpellCritDamageBonus(SCHOOL_MASK_FIRE));
        assertEquals(0, victim.damageDone.attackerSpellCritDamageBonus(2));
    }

    @Test
    void unapplyWhenAttackerSpellCritDamageShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT_DMG);
        eng.auras().unapply(victim, CRIT_DMG);
        assertEquals(0, victim.damageDone.attackerSpellCritDamageBonus(SCHOOL_MASK_FIRE));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT_DMG);
        assertEquals(0, dead.damageDone.attackerSpellCritDamageBonus(SCHOOL_MASK_FIRE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999311, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE));
        eng.apply(player, player, new SpellInfo(
                999312, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE,
                0, 0, -20, -20, 0f, 0));
        assertEquals(0, player.damageDone.attackerSpellCritDamageBonus(SCHOOL_MASK_FIRE));
        new AuraEngine().apply(null, CRIT_DMG);
        new AuraEngine().unapply(null, CRIT_DMG);
    }
}
