package org.tbc.world.spell;

import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-353 — SPELL_AURA_RAID_PROC_FROM_CHARGE (223) Cold Stare.
 * CMaNGOS HandleRaidProcFromChargeAuraProc: cast 43594, jump random raid member, anim 43613.
 */
class AuraEngineRaidProcFromChargeTest {
    private static final int COLD_STARE = 43593;
    private static final int COLD_STARE_TRIGGER = 43594;
    private static final float RADIUS = 40f;

    private static SpellEngine engineWithColdStare() {
        SpellEngine eng = new SpellEngine();
        eng.putTemplate(COLD_STARE, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE,
                0, 0, 0, 0, RADIUS, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        eng.putTemplate(COLD_STARE_TRIGGER, SpellEngine.EFFECT_APPLY_AURA,
                SpellEngine.SPELL_AURA_DUMMY, 0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return eng;
    }

    @Test
    void applyColdStareWhenRaidProcShouldSeedFiveCharges() {
        SpellEngine eng = engineWithColdStare();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE));
        Player p = new Player();
        eng.apply(p, p, eng.info(COLD_STARE));
        assertEquals(5, p.auras.get(0).stacks());
    }

    @Test
    void procTakenDamageWhenColdStareShouldCastTriggerAndJump() {
        SpellEngine eng = engineWithColdStare();
        Player hit = player(1L, 200, 100);
        Player mate = player(2L, 200, 100);
        hit.x = 0f;
        mate.x = 5f;
        mate.mapId = hit.mapId;
        Group g = new Group();
        g.members.add(hit);
        g.members.add(mate);
        hit.group = g;
        mate.group = g;

        eng.apply(hit, hit, eng.info(COLD_STARE));
        SpellRaidProc.takenDamage(eng, hit, 30);

        assertFalse(hit.hasAura(COLD_STARE));
        assertTrue(hit.hasAura(COLD_STARE_TRIGGER));
        assertTrue(mate.hasAura(COLD_STARE));
        assertEquals(4, mate.auras.get(0).stacks());
    }

    @Test
    void procTakenDamageWhenSoloShouldCastTriggerWithoutJump() {
        SpellEngine eng = engineWithColdStare();
        Player hit = player(1L, 200, 100);
        eng.apply(hit, hit, eng.info(COLD_STARE));
        SpellRaidProc.takenDamage(eng, hit, 30);
        assertFalse(hit.hasAura(COLD_STARE));
        assertTrue(hit.hasAura(COLD_STARE_TRIGGER));
    }

    @Test
    void procTakenDamageWhenZeroDamageShouldNotProc() {
        SpellEngine eng = engineWithColdStare();
        Player hit = player(1L, 200, 100);
        eng.apply(hit, hit, eng.info(COLD_STARE));
        SpellRaidProc.takenDamage(eng, hit, 0);
        assertTrue(hit.hasAura(COLD_STARE));
        assertFalse(hit.hasAura(COLD_STARE_TRIGGER));
    }

    private static Player player(long guid, int maxHp, int hp) {
        Player p = new Player();
        p.guid = guid;
        p.mapId = 0;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        p.setHealth(hp);
        return p;
    }
}
