package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-352 — SPELL_AURA_OVERRIDE_CLASS_SCRIPTS (112).
 * CMaNGOS HandleOverrideClassScript → RegisterOverrideScriptAura(misc).
 */
class AuraEngineOverrideClassScriptsTest {
    /** Improved Blizzard Rank 1 misc 836. */
    private static final int SCRIPT_IMPROVED_BLIZZARD_R1 = 836;
    private static final SpellInfo OVERRIDE_836 = new SpellInfo(
            999112, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS, 0, 0, 0, 0, 0f, SCRIPT_IMPROVED_BLIZZARD_R1);

    @Test
    void applyAuraWhenOverrideClassScriptsShouldRegisterMiscId() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS));
        Player player = new Player();
        eng.apply(player, player, OVERRIDE_836);
        assertTrue(player.hasAura(999112));
        assertTrue(player.answers.hasOverrideScript(SCRIPT_IMPROVED_BLIZZARD_R1));
        assertEquals(999112, player.answers.overrideScriptSpellId(SCRIPT_IMPROVED_BLIZZARD_R1));
    }

    @Test
    void unapplyWhenOverrideClassScriptsShouldClearRegistration() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, OVERRIDE_836);
        eng.auras().unapply(player, OVERRIDE_836);
        assertFalse(player.answers.hasOverrideScript(SCRIPT_IMPROVED_BLIZZARD_R1));
        assertEquals(0, player.answers.overrideScriptSpellId(SCRIPT_IMPROVED_BLIZZARD_R1));
    }

    @Test
    void applyWhenZeroMiscShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellInfo(
                999113, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS, 0, 0, 0, 0, 0f, 0));
        assertTrue(player.hasAura(999113));
        assertFalse(player.answers.hasOverrideScript(0));
    }
}
