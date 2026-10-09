package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-211 — SPELL_AURA_MOD_TAUNT (11).
 * CMaNGOS HandleModTaunt → TauntUpdate: taunt casters outrank raw threat on highestGuid.
 */
class AuraEngineModTauntTest {
    /** Warrior Taunt 355 aura effect (MOD_TAUNT). */
    private static final SpellEngine.SpellInfo TAUNT = new SpellEngine.SpellInfo(
            355, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_TAUNT, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenModTauntShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_TAUNT));
        Player warrior = new Player();
        warrior.guid = 2L;
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        eng.apply(warrior, mob, TAUNT);
        assertTrue(mob.hasAura(355));
    }

    @Test
    void applyWhenModTauntOnCreatureShouldPreferTaunterOverHigherThreat() {
        SpellEngine eng = new SpellEngine();
        Player tank = new Player();
        tank.guid = 1L;
        Player warrior = new Player();
        warrior.guid = 2L;
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(tank, 50f);
        mob.threatManager.add(warrior, 10f);
        assertEquals(tank.guid, mob.threatManager.highestGuid());

        eng.apply(warrior, mob, TAUNT);

        assertEquals(warrior.guid, mob.threatManager.highestGuid());
    }

    @Test
    void unapplyWhenModTauntShouldRestoreThreatOrdering() {
        SpellEngine eng = new SpellEngine();
        Player tank = new Player();
        tank.guid = 1L;
        Player warrior = new Player();
        warrior.guid = 2L;
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(tank, 50f);
        mob.threatManager.add(warrior, 10f);
        eng.apply(warrior, mob, TAUNT);
        assertEquals(warrior.guid, mob.threatManager.highestGuid());

        eng.auras().unapply(warrior, mob, TAUNT);

        assertEquals(tank.guid, mob.threatManager.highestGuid());
    }

    @Test
    void applyWhenDeadOrNonCreatureOrNullCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player tank = new Player();
        tank.guid = 1L;
        Player warrior = new Player();
        warrior.guid = 2L;
        Creature dead = new Creature();
        dead.guid = 10L;
        dead.setHealth(0);
        dead.threatManager.add(tank, 50f);
        dead.threatManager.add(warrior, 10f);
        eng.apply(warrior, dead, TAUNT);
        assertEquals(tank.guid, dead.threatManager.highestGuid());

        Player other = new Player();
        other.guid = 3L;
        other.setHealth(100);
        eng.apply(warrior, other, TAUNT);
        eng.auras().apply(null, null, TAUNT);
        eng.auras().unapply(null, null, TAUNT);
    }
}
