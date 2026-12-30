package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-207 — SPELL_AURA_PERIODIC_ENERGIZE (24).
 * CMaNGOS PeriodicTick: ModifyPower(misc Power) + SMSG_PERIODICAURALOG (powerType, amount).
 */
class AuraEnginePeriodicEnergizeTest {
    /** Evocation 12051 — mana (misc 0). */
    private static final SpellEngine.SpellInfo EVOCATION = new SpellEngine.SpellInfo(
            12051, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE, 0, 0, 400, 400, 0f, 0);

    @Test
    void applyAuraWhenPeriodicEnergizeShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE));
        Player player = new Player();
        eng.apply(player, player, EVOCATION);
        assertTrue(player.hasAura(12051));
    }

    @Test
    void tickPeriodicWhenPeriodicEnergizeShouldRaiseManaAndSendLog() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(100);
        target.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        target.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, EVOCATION, last::put);

        assertEquals(500, target.getInt(UpdateFields.UNIT_FIELD_POWER1));
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(12051, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE, log.getU32());
        assertEquals(Unit.POWER_MANA, log.getU32());
        assertEquals(400, log.getU32());
        assertTrue(last.containsKey(Opcodes.SMSG_UPDATE_OBJECT)
                || last.containsKey(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
    }

    @Test
    void tickPeriodicWhenDeadZeroAmountInvalidPowerOrNoMaxShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(100);
        target.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        target.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        Map<Integer, byte[]> last = new HashMap<>();

        target.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, EVOCATION, last::put);
        assertEquals(100, target.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(100);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                12052, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE,
                0, 0, 0, 0, 0f, 0), last::put);
        assertEquals(100, target.getInt(UpdateFields.UNIT_FIELD_POWER1));

        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                12053, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE,
                0, 0, 50, 50, 0f, AuraEngine.MAX_POWERS), last::put);
        assertEquals(100, target.getInt(UpdateFields.UNIT_FIELD_POWER1));

        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                12054, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE,
                0, 0, 50, 50, 0f, -1), last::put);
        assertEquals(100, target.getInt(UpdateFields.UNIT_FIELD_POWER1));

        Player noMax = new Player();
        noMax.guid = 3L;
        noMax.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        noMax.setHealth(100);
        noMax.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 0);
        noMax.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        PeriodicAuraTicks.tick(eng, caster, noMax, EVOCATION, last::put);
        assertEquals(0, noMax.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));
    }
}
