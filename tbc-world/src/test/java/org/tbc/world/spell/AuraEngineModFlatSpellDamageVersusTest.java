package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-287 — SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS (180).
 * CMaNGOS HandleNoImmediateEffect; SpellDamageBonusDone GetTotalAuraModifierByMiscMask.
 */
class AuraEngineModFlatSpellDamageVersusTest {
    private static final int BEAST_MASK = 1;

    private static final SpellInfo FLAT_VERSUS = new SpellInfo(
            999180, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS, 0, 0, 25, 25, 0f, BEAST_MASK);

    @Test
    void applyAuraWhenFlatSpellDamageVersusShouldRaiseBonusForMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FLAT_VERSUS);
        assertTrue(player.hasAura(999180));
        assertEquals(25, player.damageDone.flatSpellDamageVersusBonus(BEAST_MASK));
        assertEquals(0, player.damageDone.flatSpellDamageVersusBonus(2));
    }

    @Test
    void unapplyWhenFlatSpellDamageVersusShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FLAT_VERSUS);
        eng.auras().unapply(player, FLAT_VERSUS);
        assertEquals(0, player.damageDone.flatSpellDamageVersusBonus(BEAST_MASK));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, FLAT_VERSUS);
        assertEquals(0, dead.damageDone.flatSpellDamageVersusBonus(BEAST_MASK));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999189, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS,
                0, 0, 0, 0, 0f, BEAST_MASK));
        eng.apply(player, player, new SpellInfo(
                999190, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS,
                0, 0, 25, 25, 0f, 0));
        assertEquals(0, player.damageDone.flatSpellDamageVersusBonus(BEAST_MASK));
        new AuraEngine().apply(null, FLAT_VERSUS);
        new AuraEngine().unapply(null, FLAT_VERSUS);
    }
}
