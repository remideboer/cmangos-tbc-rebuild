package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-224 — SPELL_AURA_MOD_DAMAGE_DONE_CREATURE (59).
 * CMaNGOS HandleNoImmediateEffect; GetTotalAuraModifierByMiscMask in Melee/SpellDamageBonusDone.
 */
class AuraEngineModDamageDoneCreatureTest {
    /** SharedDefines: CREATURE_TYPE_BEAST=1 → type mask bit 0 = 1. */
    private static final int BEAST_MASK = 1;
    /** CREATURE_TYPE_UNDEAD=6 → bit 5 = 32. */
    private static final int UNDEAD_MASK = 32;

    private static final SpellInfo VS_BEAST = new SpellInfo(
            999159, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_CREATURE, 0, 0, 25, 25, 0f, BEAST_MASK);

    @Test
    void applyAuraWhenModDamageDoneCreatureShouldRaiseBonusForMaskedTypes() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_CREATURE));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, VS_BEAST);

        assertTrue(player.hasAura(999159));
        assertEquals(25, player.damageDone.damageDoneCreatureBonus(BEAST_MASK));
        assertEquals(0, player.damageDone.damageDoneCreatureBonus(UNDEAD_MASK));
    }

    @Test
    void unapplyWhenModDamageDoneCreatureShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, VS_BEAST);
        eng.auras().unapply(player, VS_BEAST);
        assertEquals(0, player.damageDone.damageDoneCreatureBonus(BEAST_MASK));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, VS_BEAST);
        assertEquals(0, dead.damageDone.damageDoneCreatureBonus(BEAST_MASK));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999160, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_CREATURE,
                0, 0, 0, 0, 0f, BEAST_MASK));
        assertEquals(0, player.damageDone.damageDoneCreatureBonus(BEAST_MASK));
        eng.apply(player, player, new SpellInfo(
                999161, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_CREATURE,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.damageDone.damageDoneCreatureBonus(BEAST_MASK));
        new AuraEngine().apply(null, VS_BEAST);
        new AuraEngine().unapply(null, VS_BEAST);
    }
}
