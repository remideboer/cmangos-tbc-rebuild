package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-340 — SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE (227).
 * CMaNGOS PeriodicTick → TriggerSpellWithValue: nested trigger uses aura amount as bp.
 */
class AuraEnginePeriodicTriggerSpellWithValueTest {
    private static final int PARENT = 900_227;
    /** Nested heal; base 1 overridden by parent aura amount when value &gt; 0. */
    private static final int TRIGGER = 900_228;

    private static SpellEngine engineWithParent(int amount) {
        SpellEngine eng = new SpellEngine();
        eng.catalog.putTemplate(PARENT, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE,
                0, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, TRIGGER);
        eng.catalog.putTemplate(TRIGGER, SpellEngine.EFFECT_HEAL, 0,
                0, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return eng;
    }

    @Test
    void applyAuraWhenPeriodicTriggerSpellWithValueShouldBeCataloged() {
        SpellEngine eng = engineWithParent(25);
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE));
        Player player = new Player();
        eng.apply(player, player, eng.catalog.info(PARENT));
        assertTrue(player.hasAura(PARENT));
    }

    @Test
    void tickPeriodicWhenWithValueShouldCastNestedUsingAuraAmount() {
        SpellEngine eng = engineWithParent(25);
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(40);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, eng.catalog.info(PARENT), last::put);

        assertEquals(65, target.health());
    }

    @Test
    void tickPeriodicWhenZeroAmountShouldUseNestedDefaults() {
        SpellEngine eng = engineWithParent(0);
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(40);

        PeriodicAuraTicks.tick(eng, caster, target, eng.catalog.info(PARENT), (op, payload) -> { });

        // value 0 → triggerSpellWithValue uses nested min/max (1)
        assertEquals(41, target.health());
    }

    @Test
    void tickPeriodicWhenMissingTriggerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        eng.catalog.putTemplate(900_229, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE,
                0, 0, 25, 25, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(40);

        PeriodicAuraTicks.tick(eng, caster, target, eng.catalog.info(900_229), (op, payload) -> { });

        assertEquals(40, target.health());
    }
}
