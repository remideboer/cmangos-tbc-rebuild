package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-764: a player who dies by a spell of its own lies down like any other dead player. */
class OwnDeathTest extends NpcScriptFixture {
    private static final int SACRIFICE = 99_764;
    private static final int HOSTILE = 14;

    @BeforeEach
    void learn() {
        spell(SACRIFICE, SpellEngine.EFFECT_INSTAKILL, 0, 0);
        world.addSession(client.session());
        run(100);
        client.clear();
    }

    /** TP-SL34-764 */
    @Test
    void aSacrificeShouldEndTheFightAndStartTheReleaseTimer() {
        Creature wolf = npc(HOSTILE, 3);
        hit(wolf);
        run(500);
        assertTrue(p.inCombat);
        world.spells.apply(p, p, world.spells.info(SACRIFICE), world.nowMs());
        assertFalse(p.alive());
        client.clear();
        run(1_500);
        assertTrue(p.deathTimerEndsAtMs > 0);
        assertEquals(1, packets(Opcodes.SMSG_FORCE_MOVE_ROOT).size());
        assertFalse(wolf.inCombat, "nobody left to fight");
        assertFalse(p.inCombat);
        assertFalse(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE), "the dead do not strike");
    }

    /** TP-SL34-764 */
    @Test
    void whoLogsInDeadShouldNotDieAgain() {
        p.setHealth(0);
        p.breathed = false;
        run(100);
        assertEquals(0, p.deathTimerEndsAtMs);
    }
}
