package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-361 — SPELL_AURA unused (246). CMaNGOS HandleUnused — holder only.
 */
class AuraEngineUnused246Test {
    private static final SpellEngine.SpellInfo UNUSED_246 = new SpellEngine.SpellInfo(
            999246, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_246, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused246ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_246));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_246);
        assertTrue(player.hasAura(999246));
        assertTrue(player.health() == hp);
    }
}
