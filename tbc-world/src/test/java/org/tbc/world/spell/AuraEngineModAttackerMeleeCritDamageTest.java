package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-305 — SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE (203).
 * CMaNGOS HandleNoImmediateEffect; GetCritTakenMultiplier GetTotalAuraModifier.
 */
class AuraEngineModAttackerMeleeCritDamageTest {
    private static final SpellInfo CRIT_DMG = new SpellInfo(
            999203, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE, 0, 0, -20, -20, 0f);

    @Test
    void applyAuraWhenAttackerMeleeCritDamageShouldRaiseVictimBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT_DMG);
        assertTrue(victim.hasAura(999203));
        assertEquals(-20, victim.damageDone.attackerMeleeCritDamageBonus());
    }

    @Test
    void unapplyWhenAttackerMeleeCritDamageShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT_DMG);
        eng.auras().unapply(victim, CRIT_DMG);
        assertEquals(0, victim.damageDone.attackerMeleeCritDamageBonus());
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT_DMG);
        assertEquals(0, dead.damageDone.attackerMeleeCritDamageBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999309, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.damageDone.attackerMeleeCritDamageBonus());
        new AuraEngine().apply(null, CRIT_DMG);
        new AuraEngine().unapply(null, CRIT_DMG);
    }
}
