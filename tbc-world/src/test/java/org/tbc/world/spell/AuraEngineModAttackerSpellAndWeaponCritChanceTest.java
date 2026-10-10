package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-300 — SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE (197).
 * CMaNGOS HandleNoImmediateEffect; CalculateEffectiveCritChance GetTotalAuraModifier.
 */
class AuraEngineModAttackerSpellAndWeaponCritChanceTest {
    private static final SpellEngine.SpellInfo CRIT = new SpellEngine.SpellInfo(
            999197, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE, 0, 0, -6, -6, 0f);

    @Test
    void applyAuraWhenAttackerSpellAndWeaponCritShouldRaiseVictimBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE));
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT);
        assertTrue(victim.hasAura(999197));
        assertEquals(-6, victim.attackerSpellAndWeaponCritChanceBonus());
    }

    @Test
    void unapplyWhenAttackerSpellAndWeaponCritShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player victim = new Player();
        victim.setHealth(100);
        eng.apply(victim, victim, CRIT);
        eng.auras().unapply(victim, CRIT);
        assertEquals(0, victim.attackerSpellAndWeaponCritChanceBonus());
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT);
        assertEquals(0, dead.attackerSpellAndWeaponCritChanceBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999304, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.attackerSpellAndWeaponCritChanceBonus());
        new AuraEngine().apply(null, CRIT);
        new AuraEngine().unapply(null, CRIT);
    }
}
