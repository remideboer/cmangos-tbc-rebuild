package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-246 — SPELL_AURA_ADD_TARGET_TRIGGER (109).
 * CMaNGOS HandleNoImmediateEffect; Spell::ProcSpellAuraTriggers casts EffectTriggerSpell on hit.
 */
class AuraEngineAddTargetTriggerTest {
    private static final int TRIGGER_AURA = 999230;
    private static final int TRIGGERED_BUFF = 999231;
    private static final int HIT_SPELL = 999232;

    private SpellEngine eng;
    private Player caster;
    private Creature victim;
    private GameMap map;

    @BeforeEach
    void setUp() {
        eng = SpellEngine.alwaysHit();
        map = new GameMap(0, 0);
        caster = new Player();
        caster.guid = 1;
        caster.relocate(0, 0, 0, 0);
        caster.setHealth(100);
        caster.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 500);
        caster.setPower(500);
        victim = new Creature();
        victim.guid = 2;
        victim.applyTemplate(6, "Kobold", 1, 7, 200, 1);
        victim.relocate(0, 0, 0, 0);
        map.add(caster);
        map.add(victim);
    }

    private static WowBuffer unitTarget(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(guid);
        return b;
    }

    /** The trigger aura watches the spell that hits. */
    private void watch(int chance) {
        eng.rules.put(HIT_SPELL, new SpellRules.Row(3, 0x10L, 0, 1f, 0f, 0, 0));
        eng.rules.watchers.put(new SpellWatchers.Row(TRIGGER_AURA, "Watcher", 0, 3, true, List.of(
                new SpellWatchers.Effect(AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER, TRIGGERED_BUFF, chance, 0f, 0x10L))));
    }

    private void capture(int op, byte[] payload) {
        // sink
    }

    @Test
    void applyAuraWhenAddTargetTriggerShouldBeCataloged() {
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER));
        eng.catalog.putTemplate(TRIGGER_AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER,
                0, 0, 100, 100, 0f, 0, 0, 0, 30_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, TRIGGERED_BUFF);
        eng.apply(caster, caster, eng.catalog.info(TRIGGER_AURA));
        assertTrue(caster.hasAura(TRIGGER_AURA));
    }

    @Test
    void castWhenTargetTriggerShouldApplyEffectTriggerSpellOnHit() {
        eng.catalog.putTemplate(TRIGGER_AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER,
                0, 0, 100, 100, 0f, 0, 0, 0, 30_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, TRIGGERED_BUFF);
        eng.catalog.putTemplate(TRIGGERED_BUFF, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN,
                0, 0, 0, 0, 0f, 0, 0, 0, 5_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        eng.catalog.putTemplate(HIT_SPELL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 10, 10, 30f,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        watch(100);
        eng.apply(caster, caster, eng.catalog.info(TRIGGER_AURA));
        caster.spells.add(HIT_SPELL);
        eng.cast(caster, map, 0, HIT_SPELL, 1, unitTarget(victim.guid), this::capture);
        assertTrue(victim.hasAura(TRIGGERED_BUFF));
    }

    @Test
    void castWhenChanceZeroShouldNotFireTargetTrigger() {
        eng.catalog.putTemplate(TRIGGER_AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER,
                0, 0, 0, 0, 0f, 0, 0, 0, 30_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, TRIGGERED_BUFF);
        eng.catalog.putTemplate(TRIGGERED_BUFF, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN,
                0, 0, 0, 0, 0f, 0, 0, 0, 5_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        eng.catalog.putTemplate(HIT_SPELL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 10, 10, 30f,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        watch(0);
        eng.apply(caster, caster, eng.catalog.info(TRIGGER_AURA));
        caster.spells.add(HIT_SPELL);
        eng.cast(caster, map, 0, HIT_SPELL, 1, unitTarget(victim.guid), this::capture);
        assertFalse(victim.hasAura(TRIGGERED_BUFF));
    }
}
