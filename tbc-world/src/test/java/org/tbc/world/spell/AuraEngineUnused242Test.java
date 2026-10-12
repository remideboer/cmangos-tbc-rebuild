package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-359 — SPELL_AURA unused (242). CMaNGOS HandleUnused — holder only.
 */
class AuraEngineUnused242Test {
    private static final SpellEngine.SpellInfo UNUSED_242 = new SpellEngine.SpellInfo(
            999242, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_242, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused242ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_242));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_242);
        assertTrue(player.hasAura(999242));
        assertTrue(player.health() == hp);
    }
}
