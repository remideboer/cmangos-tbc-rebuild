package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-249 — SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT (114).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraMultiplier in MeleeDamageBonusTaken (RANGED_ATTACK).
 */
class AuraEngineModRangedDamageTakenPctTest {
    /** +50% ranged damage taken. */
    private static final SpellInfo RANGED_PCT = new SpellInfo(
            999252, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT, 0, 0, 50, 50, 0f);

    @Test
    void applyAuraWhenModRangedDamageTakenPctShouldRaiseMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RANGED_PCT);
        assertTrue(player.hasAura(999252));
        assertEquals(1.5f, player.damageTaken.rangedDamageTakenPctMultiplier(), 0.001f);
    }

    @Test
    void unapplyWhenModRangedDamageTakenPctShouldClearMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RANGED_PCT);
        eng.auras().unapply(player, RANGED_PCT);
        assertEquals(1.0f, player.damageTaken.rangedDamageTakenPctMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, RANGED_PCT);
        assertEquals(1.0f, dead.damageTaken.rangedDamageTakenPctMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999253, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.damageTaken.rangedDamageTakenPctMultiplier(), 0.001f);
        new AuraEngine().apply(null, RANGED_PCT);
        new AuraEngine().unapply(null, RANGED_PCT);
    }
}
