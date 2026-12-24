package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.common.WowBuffer;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit::AttackedBy: only the player starts the auto-attack of the player. */
class NoRetaliationTest extends NpcScriptFixture {
    private static final int BOLT = 990_201;
    private static final int ENABLES_AUTO_ATTACK = 0x200;

    @BeforeEach
    void strongPlayer() {
        p.setHealth(500_000);
    }

    @Test
    void whoIsAttackedDoesNotHitBack() {
        Creature foe = npc(MONSTER, 2f);
        world.engage(foe, p);

        run(8_000);

        assertTrue(p.health() < 500_000, "the enemy does swing");
        assertEquals(HEALTH, foe.health());
        assertFalse(swingsAt(foe));
        assertTrue(p.inCombat);

        hit(foe);
        run(8_000);
        assertTrue(swingsAt(foe));
        assertTrue(foe.health() < HEALTH);
    }

    @Test
    void aBoltDoesNotMakeAMageSwing() {
        Creature foe = npc(MONSTER, 3f);
        bolt(0);

        run(8_000);

        assertEquals(HEALTH - 20, foe.health());
        assertFalse(swingsAt(foe));
    }

    /** SPELL_ATTR_EX_INITIATES_COMBAT_ENABLES_AUTO_ATTACK: Sinister Strike, Sunder Armor. */
    @Test
    void anAbilityThatEnablesTheAutoAttackDoes() {
        Creature foe = npc(MONSTER, 3f);
        bolt(ENABLES_AUTO_ATTACK);

        assertTrue(swingsAt(foe));
        run(8_000);
        assertTrue(foe.health() < HEALTH - 20);
    }

    /** A fight with one enemy goes on when a bolt hits another. */
    @Test
    void aBoltAtASecondEnemyLeavesTheSwingsWhereTheyWere() {
        Creature first = npc(MONSTER, 2f);
        hit(first);
        Creature second = npc(MONSTER, 3f);

        bolt(0);

        assertTrue(second.inCombat);
        assertEquals(first.guid, p.victim);
    }

    private void bolt(int attributesEx) {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.putAbility(BOLT, new SpellRules.Ability(false, 0, attributesEx, 0, 0, 0, 0, false));
        p.spells.add(BOLT);
        client.castSpell(world, BOLT, 1, map.nearbyCreatures(p, 30f).stream()
                .filter(c -> !c.inCombat).findFirst().orElseThrow().guid);
    }

    /** SMSG_ATTACKSTART attacker guid, victim guid. */
    private boolean swingsAt(Creature foe) {
        return packets(Opcodes.SMSG_ATTACKSTART).stream().map(WowBuffer::new)
                .anyMatch(b -> b.getU64() == p.guid && b.getU64() == foe.guid);
    }
}
