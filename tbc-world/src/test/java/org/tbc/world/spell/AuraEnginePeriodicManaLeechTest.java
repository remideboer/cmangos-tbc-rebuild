package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-225 — SPELL_AURA_PERIODIC_MANA_LEECH (64).
 * CMaNGOS PeriodicTick: drain power from target, give to caster × multiplier;
 * SMSG_PERIODICAURALOG powerType + amount + float multiplier.
 */
class AuraEnginePeriodicManaLeechTest {
    /** Drain Mana–style +20 mana (powerType 0), multiplier 1.0. */
    private static final SpellEngine.SpellInfo DRAIN_MANA = new SpellEngine.SpellInfo(
            5138, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH, 5, 0, 20, 20, 0f, 0);

    @Test
    void applyAuraWhenPeriodicManaLeechShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH));
        Player player = new Player();
        eng.apply(player, player, DRAIN_MANA);
        assertTrue(player.hasAura(5138));
    }

    @Test
    void tickPeriodicWhenPeriodicManaLeechShouldDrainTargetAndGainCaster() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        caster.powerType = 0;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        caster.setInt(UpdateFields.UNIT_FIELD_POWER1, 50);
        Player target = new Player();
        target.guid = 2L;
        target.setHealth(100);
        target.powerType = 0;
        target.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        target.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, DRAIN_MANA, last::put);

        assertEquals(80, target.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(70, caster.getInt(UpdateFields.UNIT_FIELD_POWER1));
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(5138, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH, log.getU32());
        assertEquals(0, log.getU32());
        assertEquals(20, log.getU32());
        assertEquals(1.0f, log.getFloat(), 0.001f);
    }

    @Test
    void tickPeriodicWhenDeadOrWrongPowerOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        caster.powerType = 0;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        caster.setInt(UpdateFields.UNIT_FIELD_POWER1, 50);
        Player target = new Player();
        target.guid = 2L;
        target.setHealth(100);
        target.powerType = 0;
        target.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        Map<Integer, byte[]> last = new HashMap<>();

        target.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, DRAIN_MANA, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(100);
        caster.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, DRAIN_MANA, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        caster.setHealth(100);
        target.powerType = 1;
        PeriodicAuraTicks.tick(eng, caster, target, DRAIN_MANA, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));
    }
}
