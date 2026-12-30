package org.tbc.world.spell;

import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-269 — SPELL_AURA_MOD_STEALTH_LEVEL (154).
 * CMaNGOS HandleModStealthLevel → VisibilityData::AddStealthStrength(misc, ±amount).
 */
class AuraEngineModStealthLevelTest {
    /** ObjectVisibility.h STEALTH_TYPE_NORMAL = 0. */
    private static final int STEALTH_NORMAL = 0;
    private static final int STEALTH_TRAP = 1;

    private static final SpellInfo STEALTH_LVL = new SpellInfo(
            999302, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_STEALTH_LEVEL, 0, 0, 75, 75, 0f, STEALTH_NORMAL);

    @Test
    void applyAuraWhenModStealthLevelShouldRaiseStrengthForMiscType() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_STEALTH_LEVEL));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, STEALTH_LVL);
        assertTrue(player.hasAura(999302));
        assertEquals(75, player.concealment.stealthStrength(STEALTH_NORMAL));
        assertEquals(0, player.concealment.stealthStrength(STEALTH_TRAP));
    }

    @Test
    void unapplyWhenModStealthLevelShouldClearStrength() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, STEALTH_LVL);
        eng.auras().unapply(player, STEALTH_LVL);
        assertEquals(0, player.concealment.stealthStrength(STEALTH_NORMAL));
    }

    @Test
    void applyWhenDeadOrZeroOrTypeOutOfRangeShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, STEALTH_LVL);
        assertEquals(0, dead.concealment.stealthStrength(STEALTH_NORMAL));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999303, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH_LEVEL,
                0, 0, 0, 0, 0f, STEALTH_NORMAL));
        assertEquals(0, player.concealment.stealthStrength(STEALTH_NORMAL));
        eng.apply(player, player, new SpellInfo(
                999304, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH_LEVEL,
                0, 0, 75, 75, 0f, Concealment.STEALTH_TYPE_MAX));
        assertEquals(0, player.concealment.stealthStrength(STEALTH_NORMAL));
        new AuraEngine().apply(null, STEALTH_LVL);
        new AuraEngine().unapply(null, STEALTH_LVL);
    }
}
