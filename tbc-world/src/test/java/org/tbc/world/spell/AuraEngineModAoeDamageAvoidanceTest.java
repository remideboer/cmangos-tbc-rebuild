package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-322 — SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE (229).
 * CMaNGOS HandleNoImmediateEffect; SpellDamageBonusTaken GetTotalAuraMultiplier for AoE.
 * Catalog 222–228 unused/NULL/empty/PERIODIC_DUMMY/DETECT deferred.
 */
class AuraEngineModAoeDamageAvoidanceTest {
    /** −50% AoE damage taken (avoidance). */
    private static final SpellInfo AOE_AVOID_DMG = new SpellInfo(
            999229, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE, 0, 0, -50, -50, 0f);

    @Test
    void applyAuraWhenModAoeDamageAvoidanceShouldLowerTakenMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, AOE_AVOID_DMG);
        assertTrue(player.hasAura(999229));
        assertEquals(0.5f, player.damageTaken.aoeDamageAvoidanceMultiplier(), 0.001f);
    }

    @Test
    void unapplyWhenModAoeDamageAvoidanceShouldClearMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, AOE_AVOID_DMG);
        eng.auras().unapply(player, AOE_AVOID_DMG);
        assertEquals(1.0f, player.damageTaken.aoeDamageAvoidanceMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, AOE_AVOID_DMG);
        assertEquals(1.0f, dead.damageTaken.aoeDamageAvoidanceMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999230, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.damageTaken.aoeDamageAvoidanceMultiplier(), 0.001f);
        new AuraEngine().apply(null, AOE_AVOID_DMG);
        new AuraEngine().unapply(null, AOE_AVOID_DMG);
    }
}
