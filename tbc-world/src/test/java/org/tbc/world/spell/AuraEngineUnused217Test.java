package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-364 — SPELL_AURA unused (217). CMaNGOS HandleUnused — holder only.
 */
class AuraEngineUnused217Test {
    private static final SpellEngine.SpellInfo UNUSED_217 = new SpellEngine.SpellInfo(
            999217, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_217, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused217ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_217));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_217);
        assertTrue(player.hasAura(999217));
        assertTrue(player.health() == hp);
    }
}
