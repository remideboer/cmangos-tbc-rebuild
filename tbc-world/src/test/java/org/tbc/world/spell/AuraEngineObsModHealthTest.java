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
 * TP-SL26-208 — SPELL_AURA_OBS_MOD_HEALTH (20).
 * CMaNGOS PeriodicTick: heal = maxHealth * amount / 100 + SMSG_PERIODICAURALOG (amount only, auraId 20).
 */
class AuraEngineObsModHealthTest {
    /** First Aid–style +10% max HP per tick (amount is percent). */
    private static final SpellEngine.SpellInfo BANDAGE = new SpellEngine.SpellInfo(
            746, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_OBS_MOD_HEALTH, 0, 0, 10, 10, 0f);

    @Test
    void applyAuraWhenObsModHealthShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_OBS_MOD_HEALTH));
        Player player = new Player();
        eng.apply(player, player, BANDAGE);
        assertTrue(player.hasAura(746));
    }

    @Test
    void tickPeriodicWhenObsModHealthShouldHealPercentOfMaxAndSendLog() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(50);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, BANDAGE, last::put);

        assertEquals(70, target.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(746, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_OBS_MOD_HEALTH, log.getU32());
        assertEquals(20, log.getU32());
    }

    @Test
    void tickPeriodicWhenDeadFullOrZeroPercentShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        Map<Integer, byte[]> last = new HashMap<>();

        target.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, BANDAGE, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(200);
        PeriodicAuraTicks.tick(eng, caster, target, BANDAGE, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(50);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                747, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_OBS_MOD_HEALTH,
                0, 0, 0, 0, 0f), last::put);
        assertEquals(50, target.health());
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));
    }
}
