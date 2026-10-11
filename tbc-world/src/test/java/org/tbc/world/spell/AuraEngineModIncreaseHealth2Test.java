package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-332 — SPELL_AURA_MOD_INCREASE_HEALTH_2 (250).
 * CMaNGOS same HandleAuraModIncreaseHealth as aura 34 (TOTAL_VALUE on UNIT_MOD_HEALTH).
 */
class AuraEngineModIncreaseHealth2Test {
    private static final SpellEngine.SpellInfo HEALTH_2 = new SpellEngine.SpellInfo(
            999250, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH_2,
            0, 0, 50, 50, 0f);

    @Test
    void applyAuraWhenModIncreaseHealth2ShouldRaiseMaxHealth() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH_2));
        Creature mob = new Creature();
        mob.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        mob.setInt(UpdateFields.UNIT_FIELD_HEALTH, 80);
        eng.apply(new Player(), mob, HEALTH_2);
        assertTrue(mob.hasAura(999250));
        assertEquals(150, mob.maxHealth());
        assertEquals(80, mob.health());
    }

    @Test
    void unapplyWhenModIncreaseHealth2ShouldRestoreAndClamp() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        mob.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        mob.setInt(UpdateFields.UNIT_FIELD_HEALTH, 100);
        eng.apply(new Player(), mob, HEALTH_2);
        mob.setInt(UpdateFields.UNIT_FIELD_HEALTH, 150);
        eng.auras().unapply(mob, HEALTH_2);
        assertEquals(100, mob.maxHealth());
        assertEquals(100, mob.health());
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, HEALTH_2);
        Creature mob = new Creature();
        mob.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        new AuraEngine().apply(mob, new SpellEngine.SpellInfo(
                999251, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH_2,
                0, 0, 0, 0, 0f));
        assertEquals(100, mob.maxHealth());
    }
}
