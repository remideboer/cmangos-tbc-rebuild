package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-356 — SPELL_AURA 233 (NULL). CMaNGOS HandleNULL — catalog holder only
 * (comment mentions creature model misc; apply body is empty).
 */
class AuraEngineNull233Test {
    private static final SpellEngine.SpellInfo NULL_233 = new SpellEngine.SpellInfo(
            999233, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_NULL_233, 0, 0, 0, 0, 0f, 42);

    @Test
    void applyAuraWhenNull233ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_NULL_233));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, NULL_233);
        assertTrue(player.hasAura(999233));
        assertTrue(player.health() == hp);
    }
}
