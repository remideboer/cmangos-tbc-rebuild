package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-306 — SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE (204).
 * CMaNGOS HandleNoImmediateEffect; GetCritTakenMultiplier GetTotalAuraModifier.
 */
class AuraEngineModAttackerRangedCritDamageTest {
    private static final SpellInfo CRIT_DMG = new SpellInfo(
            999204, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE, 0, 0, -20, -20, 0f);

    @Test
    void applyAuraWhenAttackerRangedCritDamageShouldRaiseVictimBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT_DMG);
        assertTrue(victim.hasAura(999204));
        assertEquals(-20, victim.damageDone.attackerRangedCritDamageBonus());
    }

    @Test
    void unapplyWhenAttackerRangedCritDamageShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT_DMG);
        eng.auras().unapply(victim, CRIT_DMG);
        assertEquals(0, victim.damageDone.attackerRangedCritDamageBonus());
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT_DMG);
        assertEquals(0, dead.damageDone.attackerRangedCritDamageBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999310, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.damageDone.attackerRangedCritDamageBonus());
        new AuraEngine().apply(null, CRIT_DMG);
        new AuraEngine().unapply(null, CRIT_DMG);
    }
}
