package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-252 — SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN (125).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifier in MeleeDamageBonusTaken (BASE/OFF).
 */
class AuraEngineModMeleeDamageTakenTest {
    private static final SpellInfo MELEE_FLAT = new SpellInfo(
            999260, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN, 0, 0, 30, 30, 0f);

    @Test
    void applyAuraWhenModMeleeDamageTakenShouldRaiseFlatBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, MELEE_FLAT);
        assertTrue(player.hasAura(999260));
        assertEquals(30, player.damageTaken.meleeDamageTakenBonus());
    }

    @Test
    void unapplyWhenModMeleeDamageTakenShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, MELEE_FLAT);
        eng.auras().unapply(player, MELEE_FLAT);
        assertEquals(0, player.damageTaken.meleeDamageTakenBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, MELEE_FLAT);
        assertEquals(0, dead.damageTaken.meleeDamageTakenBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999261, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.damageTaken.meleeDamageTakenBonus());
        new AuraEngine().apply(null, MELEE_FLAT);
        new AuraEngine().unapply(null, MELEE_FLAT);
    }
}
