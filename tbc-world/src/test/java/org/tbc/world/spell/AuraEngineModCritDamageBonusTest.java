package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-276 — SPELL_AURA_MOD_CRIT_DAMAGE_BONUS (163).
 * CMaNGOS HandleNoImmediateEffect; CalculateMeleeDamage / SpellCriticalDamageBonus.
 */
class AuraEngineModCritDamageBonusTest {
    private static final SpellEngine.SpellInfo CRIT_BONUS = new SpellEngine.SpellInfo(
            999316, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_CRIT_DAMAGE_BONUS, 0, 0, 30, 30, 0f);

    @Test
    void applyAuraWhenModCritDamageBonusShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_CRIT_DAMAGE_BONUS));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, CRIT_BONUS);
        assertTrue(player.hasAura(999316));
        assertEquals(30, player.critDamageBonus());
    }

    @Test
    void unapplyWhenModCritDamageBonusShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, CRIT_BONUS);
        eng.auras().unapply(player, CRIT_BONUS);
        assertEquals(0, player.critDamageBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT_BONUS);
        assertEquals(0, dead.critDamageBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999317, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CRIT_DAMAGE_BONUS,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.critDamageBonus());
        new AuraEngine().apply(null, CRIT_BONUS);
        new AuraEngine().unapply(null, CRIT_BONUS);
    }
}
