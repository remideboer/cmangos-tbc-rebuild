package org.tbc.world.spell;

import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-202 — SPELL_AURA_MOD_STEALTH_DETECT (17).
 * CMaNGOS HandleModStealthDetect → AddStealthDetectionStrength(StealthType(misc), ±amount).
 */
class AuraEngineModStealthDetectTest {
    private static final SpellInfo PERCEPTION = new SpellInfo(
            20600, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_STEALTH_DETECT, 0, 0, 50, 50, 0f, Concealment.STEALTH_UNIT);

    @Test
    void applyAuraWhenModStealthDetectShouldRaiseDetectionStrength() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_STEALTH_DETECT));
        Player player = new Player();

        eng.apply(player, player, PERCEPTION);

        assertTrue(player.hasAura(20600));
        assertEquals(50, player.concealment.stealthDetectionStrength(Concealment.STEALTH_UNIT));
        assertEquals(0, player.concealment.stealthDetectionStrength(Concealment.STEALTH_TRAP));
    }

    @Test
    void unapplyWhenModStealthDetectShouldClearDetectionStrength() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, PERCEPTION);
        eng.auras().unapply(player, PERCEPTION);
        assertEquals(0, player.concealment.stealthDetectionStrength(Concealment.STEALTH_UNIT));
    }

    @Test
    void applyWhenAmountZeroOrTargetMissingShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellInfo(
                20601, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH_DETECT,
                0, 0, 0, 0, 0f, Concealment.STEALTH_UNIT));
        assertEquals(0, player.concealment.stealthDetectionStrength(Concealment.STEALTH_UNIT));
        new AuraEngine().apply(null, PERCEPTION);
        new AuraEngine().unapply(null, PERCEPTION);
    }
}
