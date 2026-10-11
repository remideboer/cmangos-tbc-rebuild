package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-325 — SPELL_AURA_MOD_SCALE_2 (239). Noggenfogger family; stacks with MOD_SCALE (61).
 * CMaNGOS HandleAuraModScale: max(0.1, (100+61)/100 * (100+239)/100).
 */
class AuraEngineModScale2Test {
    private static final SpellEngine.SpellInfo SCALE_2 = new SpellEngine.SpellInfo(
            999239, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SCALE_2,
            0, 0, 50, 50, 0f);
    private static final SpellEngine.SpellInfo SCALE_61 = new SpellEngine.SpellInfo(
            999061, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SCALE,
            0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenModScale2ShouldRaiseObjectScale() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_SCALE_2));
        Creature mob = new Creature();
        eng.apply(new Player(), mob, SCALE_2);
        assertTrue(mob.hasAura(999239));
        assertEquals(1.5f, mob.getFloat(UpdateFields.OBJECT_FIELD_SCALE_X), 0.001f);
    }

    @Test
    void applyWhenBothScaleAurasShouldMultiplyFactors() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        eng.apply(new Player(), mob, SCALE_61);
        eng.apply(new Player(), mob, SCALE_2);
        // (100+100)/100 * (100+50)/100 = 2.0 * 1.5 = 3.0
        assertEquals(3.0f, mob.getFloat(UpdateFields.OBJECT_FIELD_SCALE_X), 0.001f);
    }

    @Test
    void unapplyWhenModScale2ShouldRestoreOrKeepOtherScale() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        eng.apply(new Player(), mob, SCALE_61);
        eng.apply(new Player(), mob, SCALE_2);
        eng.auras().unapply(mob, SCALE_2);
        assertEquals(2.0f, mob.getFloat(UpdateFields.OBJECT_FIELD_SCALE_X), 0.001f);
        eng.auras().unapply(mob, SCALE_61);
        assertEquals(1.0f, mob.getFloat(UpdateFields.OBJECT_FIELD_SCALE_X), 0.001f);
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, SCALE_2);
        new AuraEngine().unapply(null, SCALE_2);
        Creature mob = new Creature();
        new AuraEngine().apply(mob, new SpellEngine.SpellInfo(
                999240, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SCALE_2,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, mob.getFloat(UpdateFields.OBJECT_FIELD_SCALE_X), 0.001f);
    }
}
