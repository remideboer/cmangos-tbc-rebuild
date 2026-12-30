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
 * TP-SL26-236 — SPELL_AURA_PERIODIC_DAMAGE_PERCENT (89).
 * CMaNGOS PeriodicTick: pdamage = maxHealth * amount / 100; SMSG_PERIODICAURALOG like DoT.
 */
class AuraEnginePeriodicDamagePercentTest {
    /** 10% max health per tick, school fire. */
    private static final SpellEngine.SpellInfo PCT_DOT = new SpellEngine.SpellInfo(
            999193, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT, 4, 0, 10, 10, 0f);

    @Test
    void applyAuraWhenPeriodicDamagePercentShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT));
        Player player = new Player();
        eng.apply(player, player, PCT_DOT);
        assertTrue(player.hasAura(999193));
    }

    @Test
    void tickPeriodicWhenPercentShouldDamageByMaxHealthFraction() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(200);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, PCT_DOT, last::put);

        // 200 * 10 / 100 = 20
        assertEquals(180, target.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_PERIODICAURALOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(999193, log.getU32());
        assertEquals(1, log.getU32());
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT, log.getU32());
        assertEquals(20, log.getU32());
        assertEquals(4, log.getU32());
    }

    @Test
    void tickPeriodicWhenDeadOrZeroPercentShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(0);
        Map<Integer, byte[]> last = new HashMap<>();

        PeriodicAuraTicks.tick(eng, caster, target, PCT_DOT, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        target.setHealth(200);
        PeriodicAuraTicks.tick(eng, caster, target, new SpellEngine.SpellInfo(
                999194, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT,
                4, 0, 0, 0, 0f), last::put);
        assertEquals(200, target.health());
        assertFalse(last.containsKey(Opcodes.SMSG_PERIODICAURALOG));

        PeriodicAuraTicks.tick(eng, null, target, PCT_DOT, last::put);
        PeriodicAuraTicks.tick(eng, caster, null, PCT_DOT, last::put);
    }
}
