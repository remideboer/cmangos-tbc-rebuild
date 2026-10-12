package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-362 — SPELL_AURA 249 (NULL). CMaNGOS HandleNULL — catalog holder only.
 */
class AuraEngineNull249Test {
    private static final SpellEngine.SpellInfo NULL_249 = new SpellEngine.SpellInfo(
            999249, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_NULL_249, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenNull249ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_NULL_249));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, NULL_249);
        assertTrue(player.hasAura(999249));
        assertTrue(player.health() == hp);
    }
}
