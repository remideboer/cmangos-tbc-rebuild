package org.tbc.world.spell;

import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-351 — Prayer of Mending raid jump after RAID_PROC_FROM_CHARGE_WITH_VALUE proc.
 * CMaNGOS GetNextRaidMemberWithLowestLifePercentage + re-apply holder with remaining charges.
 */
class AuraEngineRaidProcJumpTest {
    private static final int POM_AURA = 41635;
    private static final float RADIUS = 40f;

    private static SpellEngine engineWithPom() {
        SpellEngine eng = new SpellEngine();
        eng.putTemplate(POM_AURA, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE,
                0, 0, 50, 50, RADIUS, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return eng;
    }

    @Test
    void applyPomWhenRaidProcShouldSeedFiveCharges() {
        SpellEngine eng = engineWithPom();
        Player p = new Player();
        eng.apply(p, p, eng.info(POM_AURA));
        assertEquals(5, p.auras.get(0).stacks());
    }

    @Test
    void procTakenDamageWhenGroupMateLowerHpShouldJumpAuraWithRemainingCharges() {
        SpellEngine eng = engineWithPom();
        Player hit = player(1L, 200, 180);
        Player mate = player(2L, 200, 40);
        hit.x = 0f;
        hit.y = 0f;
        mate.x = 5f;
        mate.y = 0f;
        mate.mapId = hit.mapId;
        Group g = new Group();
        g.members.add(hit);
        g.members.add(mate);
        hit.group = g;
        mate.group = g;

        eng.apply(hit, hit, eng.info(POM_AURA));
        assertEquals(5, hit.auras.get(0).stacks());

        SpellRaidProc.takenDamage(eng, hit, 30);

        assertEquals(200, hit.health());
        assertFalse(hit.hasAura(POM_AURA));
        assertTrue(mate.hasAura(POM_AURA));
        assertEquals(4, mate.auras.get(0).stacks());
    }

    @Test
    void procTakenDamageWhenMateAlreadyHasPomShouldSkipThem() {
        SpellEngine eng = engineWithPom();
        Player hit = player(1L, 200, 50);
        Player mate = player(2L, 200, 40);
        hit.x = 0f;
        mate.x = 5f;
        mate.mapId = hit.mapId;
        Group g = new Group();
        g.members.add(hit);
        g.members.add(mate);
        hit.group = g;
        mate.group = g;
        eng.apply(hit, hit, eng.info(POM_AURA));
        eng.apply(mate, mate, eng.info(POM_AURA));

        SpellRaidProc.takenDamage(eng, hit, 30);

        assertFalse(hit.hasAura(POM_AURA));
        // mate already had aura type — no jump target
        assertEquals(5, mate.auras.get(0).stacks());
    }

    @Test
    void procTakenDamageWhenSoloShouldNotJump() {
        SpellEngine eng = engineWithPom();
        Player hit = player(1L, 200, 100);
        eng.apply(hit, hit, eng.info(POM_AURA));
        SpellRaidProc.takenDamage(eng, hit, 30);
        assertFalse(hit.hasAura(POM_AURA));
        assertEquals(150, hit.health());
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
