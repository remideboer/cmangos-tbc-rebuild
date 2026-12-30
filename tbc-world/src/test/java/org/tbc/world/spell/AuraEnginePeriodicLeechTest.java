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
 * TP-SL26-222 — SPELL_AURA_PERIODIC_LEECH (53).
 * CMaNGOS PeriodicTick: damage target, heal caster by dealt (multiplier 1).
 */
class AuraEnginePeriodicLeechTest {
    /** Siphon Life–style +15 shadow per tick. */
    private static final SpellEngine.SpellInfo SIPHON = new SpellEngine.SpellInfo(
            18265, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PERIODIC_LEECH, 5, 0, 15, 15, 0f);

    @Test
    void applyAuraWhenPeriodicLeechShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_LEECH));
        Player player = new Player();
        eng.apply(player, player, SIPHON);
        assertTrue(player.hasAura(18265));
    }

    @Test
    void tickPeriodicWhenPeriodicLeechShouldDamageTargetAndHealCaster() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        caster.setHealth(50);
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(100);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, SIPHON, last::put);

        assertEquals(85, target.health());
        assertEquals(65, caster.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(18265, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_LEECH, log.getU32());
        assertEquals(15, log.getU32());
    }

    @Test
    void tickPeriodicWhenDeadCasterOrTargetOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(50);
        Player target = new Player();
        target.guid = 2L;
        target.setHealth(100);
        Map<Integer, byte[]> last = new HashMap<>();

        target.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, SIPHON, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(100);
        caster.setHealth(0);
        PeriodicAuraTicks.tick(eng, caster, target, SIPHON, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        caster.setHealth(50);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                18266, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_LEECH,
                5, 0, 0, 0, 0f), last::put);
        assertEquals(100, target.health());
        assertEquals(50, caster.health());
    }
}
