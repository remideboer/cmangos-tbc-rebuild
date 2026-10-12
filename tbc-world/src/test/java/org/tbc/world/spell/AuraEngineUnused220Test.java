package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-358 — SPELL_AURA unused (220) MOD_RATING_FROM_STAT.
 * CMaNGOS HandleUnused — holder only, no modifiers.
 */
class AuraEngineUnused220Test {
    private static final SpellEngine.SpellInfo UNUSED_220 = new SpellEngine.SpellInfo(
            999220, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_220, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused220ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_220));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_220);
        assertTrue(player.hasAura(999220));
        assertTrue(player.health() == hp);
    }
}
