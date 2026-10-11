package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-320 — SPELL_AURA_DETAUNT (221).
 * CMaNGOS HandleAuraDetaunt → caster TauntUpdate: HasAuraTypeWithCaster → STATE_DETAUNTED
 * (below STATE_NONE). Catalog 220 MOD_RATING_FROM_STAT unused (HandleUnused).
 */
class AuraEngineDetauntTest {
    private static final SpellEngine.SpellInfo DETAUNT = new SpellEngine.SpellInfo(
            999221, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_DETAUNT, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenDetauntShouldDropTargetBelowNormalThreatOrder() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_DETAUNT));
        Player tank = new Player();
        tank.guid = 1L;
        tank.setHealth(100);
        Player dps = new Player();
        dps.guid = 2L;
        dps.setHealth(100);
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(tank, 50f);
        mob.threatManager.add(dps, 10f);
        assertEquals(tank.guid, mob.threatManager.highestGuid());

        eng.apply(mob, tank, DETAUNT);

        assertTrue(tank.hasAura(999221));
        assertEquals(dps.guid, mob.threatManager.highestGuid());
    }

    @Test
    void unapplyWhenDetauntShouldRestoreThreatOrdering() {
        SpellEngine eng = new SpellEngine();
        Player tank = new Player();
        tank.guid = 1L;
        tank.setHealth(100);
        Player dps = new Player();
        dps.guid = 2L;
        dps.setHealth(100);
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(tank, 50f);
        mob.threatManager.add(dps, 10f);
        eng.apply(mob, tank, DETAUNT);
        assertEquals(dps.guid, mob.threatManager.highestGuid());

        eng.auras().unapply(mob, tank, DETAUNT);

        assertEquals(tank.guid, mob.threatManager.highestGuid());
    }

    @Test
    void applyWhenDeadOrNullOrNonCreatureCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player tank = new Player();
        tank.guid = 1L;
        tank.setHealth(100);
        Player other = new Player();
        other.guid = 2L;
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(tank, 50f);
        mob.threatManager.add(other, 10f);

        Player dead = new Player();
        dead.guid = 3L;
        dead.setHealth(0);
        eng.apply(mob, dead, DETAUNT);
        assertEquals(tank.guid, mob.threatManager.highestGuid());

        eng.apply(other, tank, DETAUNT);
        assertEquals(tank.guid, mob.threatManager.highestGuid());

        new AuraEngine().apply(null, tank, DETAUNT);
        new AuraEngine().unapply(null, tank, DETAUNT);
        new AuraEngine().apply(mob, null, DETAUNT);
    }
}
