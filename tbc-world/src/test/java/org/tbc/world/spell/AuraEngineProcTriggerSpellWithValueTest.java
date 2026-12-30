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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-342 — SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE (231).
 * CMaNGOS HandleProcTriggerSpellAuraProc: basepoints[0] = aura amount.
 */
class AuraEngineProcTriggerSpellWithValueTest {
    private static final int PARENT = 900_231;
    private static final int TRIGGER = 900_232;

    private static SpellEngine engineWithParent(int amount) {
        SpellEngine eng = new SpellEngine();
        eng.catalog.putTemplate(PARENT, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE,
                0, 0, amount, amount, 0f, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0,
                SpellEngine.PROC_FLAG_DEAL_MELEE_SWING, TRIGGER);
        // Nested defaults 1 — with-value must override to parent amount.
        eng.catalog.putTemplate(TRIGGER, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0,
                4, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return eng;
    }

    @Test
    void applyAuraWhenProcTriggerSpellWithValueShouldBeCataloged() {
        SpellEngine eng = engineWithParent(25);
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE));
        Player player = new Player();
        eng.apply(player, player, eng.catalog.info(PARENT));
        assertTrue(player.hasAura(PARENT));
    }

    @Test
    void procMeleeWhenWithValueShouldDealAuraAmountNotNestedDefault() {
        SpellEngine eng = engineWithParent(25);
        Player attacker = new Player();
        attacker.guid = 1L;
        attacker.setHealth(100);
        eng.apply(attacker, attacker, eng.catalog.info(PARENT));

        Creature victim = new Creature();
        victim.guid = 10L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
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
        assertEquals(TRIGGER, log.getU32());
        assertEquals(25, log.getU32());
    }

    @Test
    void procMeleeWhenMissedShouldNotProc() {
        SpellEngine eng = engineWithParent(25);
        Player attacker = new Player();
        attacker.guid = 1L;
        eng.apply(attacker, attacker, eng.catalog.info(PARENT));
        Creature victim = new Creature();
        victim.guid = 10L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        victim.setHealth(100);
        GameMap map = new GameMap(0, 0);
        map.add(attacker);
        map.add(victim);
        Map<Integer, byte[]> last = new HashMap<>();

        SpellMeleeProcs.procMelee(eng, attacker, map, victim, true, last::put);

        assertEquals(100, victim.health());
    }
}
