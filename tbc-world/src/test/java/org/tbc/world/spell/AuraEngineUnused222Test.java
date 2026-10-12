package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-354 — SPELL_AURA unused (222). CMaNGOS HandleUnused — holder only, no modifiers.
 */
class AuraEngineUnused222Test {
    private static final SpellEngine.SpellInfo UNUSED_222 = new SpellEngine.SpellInfo(
            999222, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_222, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused222ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_222));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_222);
        assertTrue(player.hasAura(999222));
        assertTrue(player.health() == hp);
    }
}
