package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-221 — SPELL_AURA_PROC_TRIGGER_DAMAGE (43).
 * CMaNGOS HandleNoImmediateEffect; HandleProcTriggerDamageAuraProc deals aura amount.
 */
class AuraEngineProcTriggerDamageTest {
    /** Flat +25 fire (schoolMask 4) on melee swing. */
    private static final SpellInfo PROC_DMG = new SpellInfo(
            999143, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 4, 0, 25, 25, 0f);

    @Test
    void applyAuraWhenProcTriggerDamageShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PROC_DMG);
        assertTrue(player.hasAura(999143));
        assertEquals(1, player.answers.procTriggerDamages().size());
        assertEquals(25, player.answers.procTriggerDamages().get(0).amount());
        assertEquals(4, player.answers.procTriggerDamages().get(0).schoolMask());
    }

    @Test
    void procMeleeWhenProcTriggerDamageShouldDealAmountAndSendLog() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        attacker.guid = 1L;
        attacker.setHealth(100);
        eng.apply(attacker, attacker, PROC_DMG);

        Creature victim = new Creature();
        victim.guid = 10L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        GameMap map = new GameMap(0, 0);
        map.add(attacker);
        map.add(victim);
        Map<Integer, byte[]> last = new HashMap<>();

        SpellMeleeProcs.procMelee(eng, attacker, map, victim, false, last::put);

        assertEquals(75, victim.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        log.getPackedGuid();
        log.getPackedGuid();
        assertEquals(999143, log.getU32());
        assertEquals(25, log.getU32());
    }

    @Test
    void unapplyWhenProcTriggerDamageShouldStopProc() {
        SpellEngine eng = new SpellEngine();
        Player attacker = new Player();
        attacker.setHealth(100);
        eng.apply(attacker, attacker, PROC_DMG);
        eng.auras().unapply(attacker, PROC_DMG);
        assertTrue(attacker.answers.procTriggerDamages().isEmpty());

        Creature victim = new Creature();
        victim.setHealth(100);
        GameMap map = new GameMap(0, 0);
        map.add(attacker);
        map.add(victim);
        Map<Integer, byte[]> last = new HashMap<>();
        SpellMeleeProcs.procMelee(eng, attacker, map, victim, false, last::put);
        assertEquals(100, victim.health());
        assertFalse(last.containsKey(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
    }

    @Test
    void applyWhenZeroAmountOrDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, PROC_DMG);
        assertTrue(dead.answers.procTriggerDamages().isEmpty());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999144, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE,
                4, 0, 0, 0, 0f));
        assertTrue(player.answers.procTriggerDamages().isEmpty());
        new AuraEngine().apply(null, PROC_DMG);
        new AuraEngine().unapply(null, PROC_DMG);
    }
}
