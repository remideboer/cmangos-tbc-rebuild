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
 * TP-SL26-206 — SPELL_AURA_PERIODIC_HEAL (8).
 * CMaNGOS HandlePeriodicHeal + PeriodicTick → ModifyHealth + SMSG_PERIODICAURALOG (heal amount only).
 */
class AuraEnginePeriodicHealTest {
    private static final SpellEngine.SpellInfo REJUV = new SpellEngine.SpellInfo(
            774, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PERIODIC_HEAL, 0, 0, 20, 20, 0f);

    @Test
    void applyAuraWhenPeriodicHealShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_HEAL));
        Player player = new Player();
        eng.apply(player, player, REJUV);
        assertTrue(player.hasAura(774));
    }

    @Test
    void tickPeriodicWhenPeriodicHealShouldRaiseHealthAndSendLog() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(40);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, REJUV, last::put);

        assertEquals(60, target.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(774, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_HEAL, log.getU32());
        assertEquals(20, log.getU32());
    }

    @Test
    void tickPeriodicWhenDeadFullOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        Map<Integer, byte[]> last = new HashMap<>();

        target.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, REJUV, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(100);
        PeriodicAuraTicks.tick(eng, caster, target, REJUV, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(40);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                775, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL,
                0, 0, 0, 0, 0f), last::put);
        assertEquals(40, target.health());
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));
    }
}
