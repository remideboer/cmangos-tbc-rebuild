package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-212 — SPELL_AURA_MOD_DAMAGE_TAKEN (14).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask in MeleeDamageBonusTaken.
 */
class AuraEngineModDamageTakenTest {
    /** Flat +30 all schools (mask 127). */
    private static final SpellInfo TAKEN_ALL = new SpellInfo(
            999114, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN, 0, 0, 30, 30, 0f, 127);

    /** Flat −20 fire only (mask 4 = 1<<2). */
    private static final SpellInfo TAKEN_FIRE = new SpellInfo(
            999115, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN, 0, 0, -20, -20, 0f, 4);

    @Test
    void applyAuraWhenModDamageTakenShouldRaiseBonusForMaskedSchools() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, TAKEN_ALL);

        assertTrue(player.hasAura(999114));
        assertEquals(30, player.damageTaken.damageTakenBonus(1));
        assertEquals(30, player.damageTaken.damageTakenBonus(4));
        assertEquals(30, player.damageTaken.damageTakenBonus(127));
    }

    @Test
    void unapplyWhenModDamageTakenShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, TAKEN_ALL);
        eng.auras().unapply(player, TAKEN_ALL);
        assertEquals(0, player.damageTaken.damageTakenBonus(127));
    }

    @Test
    void applyWhenSchoolMaskMismatchShouldNotContribute() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, TAKEN_FIRE);
        assertEquals(0, player.damageTaken.damageTakenBonus(1));
        assertEquals(-20, player.damageTaken.damageTakenBonus(4));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, TAKEN_ALL);
        assertEquals(0, dead.damageTaken.damageTakenBonus(127));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999116, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN,
                0, 0, 0, 0, 0f, 127));
        assertEquals(0, player.damageTaken.damageTakenBonus(127));
        eng.apply(player, player, new SpellInfo(
                999117, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.damageTaken.damageTakenBonus(127));
        new AuraEngine().apply(null, TAKEN_ALL);
        new AuraEngine().unapply(null, TAKEN_ALL);
    }
}
