package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-357 — SPELL_AURA unused (236). CMaNGOS HandleUnused — holder only.
 */
class AuraEngineUnused236Test {
    private static final SpellEngine.SpellInfo UNUSED_236 = new SpellEngine.SpellInfo(
            999236, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_236, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused236ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_236));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_236);
        assertTrue(player.hasAura(999236));
        assertTrue(player.health() == hp);
    }
}
