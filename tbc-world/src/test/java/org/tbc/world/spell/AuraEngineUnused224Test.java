package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-355 — SPELL_AURA unused (224). CMaNGOS HandleUnused — holder only.
 */
class AuraEngineUnused224Test {
    private static final SpellEngine.SpellInfo UNUSED_224 = new SpellEngine.SpellInfo(
            999224, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_224, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused224ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_224));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_224);
        assertTrue(player.hasAura(999224));
        assertTrue(player.health() == hp);
    }
}
