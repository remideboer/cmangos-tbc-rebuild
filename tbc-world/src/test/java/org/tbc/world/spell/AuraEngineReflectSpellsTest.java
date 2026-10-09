package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-214 — SPELL_AURA_REFLECT_SPELLS (28).
 * CMaNGOS HandleNoImmediateEffect; GetReflectChance sums GetTotalAuraModifier.
 */
class AuraEngineReflectSpellsTest {
    /** Spell Reflection-style +100% (Warrior 23920 amount). */
    private static final SpellEngine.SpellInfo REFLECT = new SpellEngine.SpellInfo(
            23920, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_REFLECT_SPELLS, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenReflectSpellsShouldRaiseReflectChance() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_REFLECT_SPELLS));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, REFLECT);

        assertTrue(player.hasAura(23920));
        assertEquals(100, player.reflectChance());
    }

    @Test
    void unapplyWhenReflectSpellsShouldClearReflectChance() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, REFLECT);
        eng.auras().unapply(player, REFLECT);
        assertEquals(0, player.reflectChance());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, REFLECT);
        assertEquals(0, dead.reflectChance());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                23921, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_REFLECT_SPELLS,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.reflectChance());
        new AuraEngine().apply(null, REFLECT);
        new AuraEngine().unapply(null, REFLECT);
    }
}
