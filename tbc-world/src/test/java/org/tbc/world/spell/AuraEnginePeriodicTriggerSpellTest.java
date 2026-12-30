package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-210 — SPELL_AURA_PERIODIC_TRIGGER_SPELL (23).
 * CMaNGOS PeriodicTick → TriggerSpell: cast EffectTriggerSpell as nested apply.
 */
class AuraEnginePeriodicTriggerSpellTest {
    private static final int PARENT = 900_023;
    /** Nested effect: Lesser Heal 2050. */
    private static final int TRIGGER = 2050;

    private static SpellEngine engineWithParent() {
        SpellEngine eng = new SpellEngine();
        eng.catalog.putTemplate(PARENT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL,
                0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, TRIGGER);
        return eng;
    }

    @Test
    void applyAuraWhenPeriodicTriggerSpellShouldBeCataloged() {
        SpellEngine eng = engineWithParent();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL));
        Player player = new Player();
        eng.apply(player, player, eng.catalog.info(PARENT));
        assertTrue(player.hasAura(PARENT));
    }

    @Test
    void tickPeriodicWhenPeriodicTriggerSpellShouldCastNestedTrigger() {
        SpellEngine eng = engineWithParent();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(40);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, eng.catalog.info(PARENT), last::put);

        assertTrue(target.health() > 40);
    }

    @Test
    void tickPeriodicWhenMissingTriggerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        eng.catalog.putTemplate(900_024, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL,
                0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(40);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, eng.catalog.info(900_024), last::put);

        assertEquals(40, target.health());
        assertFalse(last.containsKey(org.tbc.world.net.wow8606.Opcodes.SMSG_PERIODICAURALOG));
    }

    @Test
    void tickPeriodicWhenUnknownTriggerIdShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        eng.catalog.putTemplate(900_025, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL,
                0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 999_001);
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(40);

        PeriodicAuraTicks.tick(eng, caster, target, eng.catalog.info(900_025), (op, payload) -> { });

        assertEquals(40, target.health());
    }
}
