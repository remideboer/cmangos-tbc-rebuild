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
 * TP-SL26-226 — SPELL_AURA_PERIODIC_HEALTH_FUNNEL (62).
 * CMaNGOS PeriodicTick: damage caster (victim), heal aura target (beneficiary).
 */
class AuraEnginePeriodicHealthFunnelTest {
    /** Health Funnel–style +12 per tick. */
    private static final SpellEngine.SpellInfo FUNNEL = new SpellEngine.SpellInfo(
            755, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PERIODIC_HEALTH_FUNNEL, 5, 0, 12, 12, 0f);

    @Test
    void applyAuraWhenPeriodicHealthFunnelShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_HEALTH_FUNNEL));
        Player player = new Player();
        eng.apply(player, player, FUNNEL);
        assertTrue(player.hasAura(755));
    }

    @Test
    void tickPeriodicWhenHealthFunnelShouldDamageCasterAndHealTarget() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        caster.setHealth(100);
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(50);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, FUNNEL, last::put);

        assertEquals(88, caster.health());
        assertEquals(62, target.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(1L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(755, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_HEALTH_FUNNEL, log.getU32());
        assertEquals(12, log.getU32());
    }

    @Test
    void tickPeriodicWhenDeadCasterOrTargetOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player target = new Player();
        target.guid = 2L;
        target.setHealth(50);
        Map<Integer, byte[]> last = new HashMap<>();

        target.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, FUNNEL, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(50);
        caster.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, FUNNEL, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        caster.setHealth(100);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                756, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEALTH_FUNNEL,
                5, 0, 0, 0, 0f), last::put);
        assertEquals(100, caster.health());
        assertEquals(50, target.health());
    }
}
