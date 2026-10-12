package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-360 — SPELL_AURA unused (245). CMaNGOS HandleUnused — holder only.
 */
class AuraEngineUnused245Test {
    private static final SpellEngine.SpellInfo UNUSED_245 = new SpellEngine.SpellInfo(
            999245, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_UNUSED_245, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenUnused245ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_UNUSED_245));
        Player player = new Player();
        player.setHealth(100);
        int hp = player.health();
        eng.apply(player, player, UNUSED_245);
        assertTrue(player.hasAura(999245));
        assertTrue(player.health() == hp);
    }
}
