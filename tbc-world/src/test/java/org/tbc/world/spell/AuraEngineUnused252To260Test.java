package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-363 — SPELL_AURA unused (252–260). CMaNGOS HandleUnused — holders only.
 */
class AuraEngineUnused252To260Test {
    private static final int[] UNUSED = {
            AuraEngine.SPELL_AURA_UNUSED_252, AuraEngine.SPELL_AURA_UNUSED_253,
            AuraEngine.SPELL_AURA_UNUSED_254, AuraEngine.SPELL_AURA_UNUSED_255,
            AuraEngine.SPELL_AURA_UNUSED_256, AuraEngine.SPELL_AURA_UNUSED_257,
            AuraEngine.SPELL_AURA_UNUSED_258, AuraEngine.SPELL_AURA_UNUSED_259,
            AuraEngine.SPELL_AURA_UNUSED_260
    };

    @Test
    void applyAuraWhenUnused252To260ShouldCatalogAndHoldWithoutSideEffects() {
        SpellEngine eng = new SpellEngine();
        for (int aura : UNUSED) {
            assertTrue(eng.auras().knownAura(aura), "knownAura(" + aura + ")");
            int spellId = 990_000 + aura;
            SpellEngine.SpellInfo info = new SpellEngine.SpellInfo(
                    spellId, SpellEngine.EFFECT_APPLY_AURA, aura, 0, 0, 0, 0, 0f);
            Player player = new Player();
            player.setHealth(100);
            eng.apply(player, player, info);
            assertTrue(player.hasAura(spellId), "hasAura spell for aura " + aura);
            assertTrue(player.health() == 100, "no HP change for aura " + aura);
        }
    }
}
