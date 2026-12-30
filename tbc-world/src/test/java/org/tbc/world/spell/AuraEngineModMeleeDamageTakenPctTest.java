package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-253 — SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT (126).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraMultiplier in MeleeDamageBonusTaken (melee).
 */
class AuraEngineModMeleeDamageTakenPctTest {
    private static final SpellInfo MELEE_PCT = new SpellInfo(
            999262, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT, 0, 0, 50, 50, 0f);

    @Test
    void applyAuraWhenModMeleeDamageTakenPctShouldRaiseMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, MELEE_PCT);
        assertTrue(player.hasAura(999262));
        assertEquals(1.5f, player.damageTaken.meleeDamageTakenPctMultiplier(), 0.001f);
    }

    @Test
    void unapplyWhenModMeleeDamageTakenPctShouldClearMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, MELEE_PCT);
        eng.auras().unapply(player, MELEE_PCT);
        assertEquals(1.0f, player.damageTaken.meleeDamageTakenPctMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, MELEE_PCT);
        assertEquals(1.0f, dead.damageTaken.meleeDamageTakenPctMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999263, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.damageTaken.meleeDamageTakenPctMultiplier(), 0.001f);
        new AuraEngine().apply(null, MELEE_PCT);
        new AuraEngine().unapply(null, MELEE_PCT);
    }
}
