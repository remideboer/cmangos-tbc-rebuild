package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.effects.EffectTable;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL26-055: SPELL_EFFECT_LEAP (29) without a target or without a known distance. The jump itself: BlinkTest. */
class SpellEngineLeapTest {
    private static final SpellEngine.SpellInfo BLINK = new SpellEngine.SpellInfo(
            1953, SpellEngine.EFFECT_LEAP, 0, 0, 0, 0, 0, 0f);

    @Test
    void applyLeapWhenNothingIsKnownOfTheSpellShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        assertTrue(EffectTable.known(SpellEngine.EFFECT_LEAP));
        Player jumper = new Player();
        jumper.relocate(10f, 20f, 5f, 0f);
        eng.apply(jumper, jumper, BLINK);
        eng.rules.update(eng, 0);
        assertEquals(10f, jumper.x, 0.01f);
        assertEquals(20f, jumper.y, 0.01f);
    }

    @Test
    void applyLeapWhenNullTargetShouldNoOp() {
        assertDoesNotThrow(() -> new SpellEngine().apply(new Player(), null, BLINK));
    }
}
