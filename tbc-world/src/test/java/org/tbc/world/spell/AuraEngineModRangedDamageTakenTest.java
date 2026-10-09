package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-248 — SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN (113).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifier in MeleeDamageBonusTaken (RANGED_ATTACK).
 * Catalog 112 OVERRIDE_CLASS_SCRIPTS deferred (RegisterOverrideScriptAura plugin).
 */
class AuraEngineModRangedDamageTakenTest {
    private static final SpellEngine.SpellInfo RANGED_FLAT = new SpellEngine.SpellInfo(
            999250, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN, 0, 0, 25, 25, 0f);

    @Test
    void applyAuraWhenModRangedDamageTakenShouldRaiseFlatBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RANGED_FLAT);
        assertTrue(player.hasAura(999250));
        assertEquals(25, player.rangedDamageTakenBonus());
    }

    @Test
    void unapplyWhenModRangedDamageTakenShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RANGED_FLAT);
        eng.auras().unapply(player, RANGED_FLAT);
        assertEquals(0, player.rangedDamageTakenBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, RANGED_FLAT);
        assertEquals(0, dead.rangedDamageTakenBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999251, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.rangedDamageTakenBonus());
        new AuraEngine().apply(null, RANGED_FLAT);
        new AuraEngine().unapply(null, RANGED_FLAT);
    }
}
