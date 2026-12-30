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
 * TP-SL26-209 — SPELL_AURA_OBS_MOD_MANA (21).
 * CMaNGOS PeriodicTick: mana = maxMana * amount / 100 + SMSG_PERIODICAURALOG (powerType, amount).
 */
class AuraEngineObsModManaTest {
    /** +10% max mana per tick (amount is percent; misc POWER_MANA). */
    private static final SpellEngine.SpellInfo MANA_PCT = new SpellEngine.SpellInfo(
            24300, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_OBS_MOD_MANA, 0, 0, 10, 10, 0f, Unit.POWER_MANA);

    @Test
    void applyAuraWhenObsModManaShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_OBS_MOD_MANA));
        Player player = new Player();
        eng.apply(player, player, MANA_PCT);
        assertTrue(player.hasAura(24300));
    }

    @Test
    void tickPeriodicWhenObsModManaShouldRaisePercentOfMaxAndSendLog() {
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

        PeriodicAuraTicks.tick(eng, caster, target, MANA_PCT, last::put);

        assertEquals(300, target.getInt(UpdateFields.UNIT_FIELD_POWER1));
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(24300, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_OBS_MOD_MANA, log.getU32());
        assertEquals(Unit.POWER_MANA, log.getU32());
        assertEquals(200, log.getU32());
    }

    @Test
    void tickPeriodicWhenDeadZeroPercentOrNoMaxShouldNoOp() {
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
        PeriodicAuraTicks.tick(eng, caster, target, MANA_PCT, last::put);
        assertEquals(100, target.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(100);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                24301, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_OBS_MOD_MANA,
                0, 0, 0, 0, 0f, Unit.POWER_MANA), last::put);
        assertEquals(100, target.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        Player noMax = new Player();
        noMax.guid = 3L;
        noMax.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        noMax.setHealth(100);
        noMax.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 0);
        noMax.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        PeriodicAuraTicks.tick(eng, caster, noMax, MANA_PCT, last::put);
        assertEquals(0, noMax.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));
    }
}
