package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-128: a hostile spell without direct damage starts the fight as well (test 6.19 in the client). */
class HostileSpellTest extends NpcScriptFixture {
    private static final int ROOTS = 99_201;
    private static final int SOOTHE = 99_202;
    private static final int MARK = 99_203;
    private static final int BLESSING = 99_204;
    private static final int ENEMY = 6;
    private static final int SELF = 1;

    @BeforeEach
    void spells() {
        learn(ROOTS, AuraEngine.SPELL_AURA_MOD_ROOT, ENEMY, 0, 0);
        learn(SOOTHE, AuraEngine.SPELL_AURA_MOD_DETECT_RANGE, ENEMY, 0x200000, 0);
        learn(MARK, AuraEngine.SPELL_AURA_MOD_STALKED, ENEMY, 0x400, 1);
        learn(BLESSING, AuraEngine.SPELL_AURA_MOD_RESISTANCE, SELF, 0, 0);
    }

    @Test
    void aRootedEnemyComesForTheCasterOnceItIsFree() {
        Creature bear = bear(20);
        client.castSpell(world, ROOTS, 1, bear.guid);
        assertTrue(bear.hasAura(ROOTS));
        assertTrue(bear.inCombat);
        assertEquals(p.guid, bear.victim);
        assertTrue(p.inCombat);
        float x = bear.x;
        run(8_000);
        assertEquals(x, bear.x, 0.01, "the root holds");
        run(6_000);
        assertTrue(bear.distance2d(p) < 6, "it ran up to the druid");
        assertTrue(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE));
    }

    /** The auto-attack would break a Polymorph. */
    @Test
    void theCasterDoesNotStartToSwing() {
        Creature bear = bear(2);
        client.castSpell(world, ROOTS, 1, bear.guid);
        assertEquals(0, p.victim);
        Creature other = bear(3);
        hit(other);
        client.castSpell(world, ROOTS, 1, bear(4).guid);
        assertEquals(other.guid, p.victim, "it goes on with the enemy it was hitting");
    }

    @Test
    void anEnemyInAFightLearnsAboutTheCaster() {
        Creature bear = bear(5);
        WowClientDouble friend = enter(new Account(2, "FRIEND", new byte[40], 0, 1, "Win", "x86"),
                "Friend", 1);
        world.engage(bear, friend.session().player());
        client.castSpell(world, ROOTS, 1, bear.guid);
        assertEquals(friend.session().player().guid, bear.victim);
        assertTrue(bear.threatManager.guids().contains(p.guid));
        assertTrue(p.inCombat);
    }

    @Test
    void someSpellsGoUnnoticed() {
        Creature bear = bear(20);
        client.castSpell(world, SOOTHE, 1, bear.guid);
        client.castSpell(world, MARK, 1, bear.guid);
        assertTrue(bear.hasAura(MARK));
        assertFalse(bear.inCombat);
        client.castSpell(world, BLESSING, 1, p.guid);
        assertFalse(p.inCombat);
        assertTrue(world.spells.rules.startsFight(SOOTHE, false), "a failed Mind Soothe gives the priest away");
    }

    private void learn(int id, int aura, int target, int ex, int ex3) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 8, 0, 0, 0, 40f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {target, 0, 0}, new int[3]));
        world.spells.rules.threats.putAttributes(id, ex, 0, ex3);
        p.spells.add(id);
    }

    private Creature bear(float away) {
        Creature c = npc(7, away);
        c.react = 1;
        return c;
    }
}
