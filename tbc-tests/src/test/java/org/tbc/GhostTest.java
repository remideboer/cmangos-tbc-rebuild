package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

/** TP-SL34-748: a ghost is dead to the creatures and spells around it. */
class GhostTest extends NpcScriptFixture {
    private static final int BLAST = 99_748;
    private static final int POISON = 99_749;
    private static final int HOSTILE = 14;
    private static final int CHOSEN_FOE = 6;
    private static final int CASTER_SRC = 22;
    private static final int FOES_AROUND = 15;

    @BeforeEach
    void die() {
        spell(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.area.put(BLAST, new AreaTargets.Row(new int[] {CASTER_SRC, 0, 0},
                new int[] {FOES_AROUND, 0, 0}, new float[] {20, 0, 0}, new int[3], new float[] {1, 1, 1}, 0,
                false, false));
        spell(POISON, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 20);
        world.spells.rules.auraTargets.put(POISON, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {CHOSEN_FOE, 0, 0}, new int[3]));
        DeathHandler.killPlayer(client.session(), world);
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        assertTrue(p.ghost);
        client.clear();
    }

    /** TP-SL34-748 */
    @Test
    void anExplosionShouldPassThroughAGhost() {
        Creature bomb = npc(HOSTILE, 5);
        new CreatureCasts(world, map).cast(bomb, bomb, BLAST);
        run(500);
        assertUntouched();
    }

    /** TP-SL34-748 */
    @Test
    void aCreatureShouldNeitherAttackNorPoisonAGhost() {
        Creature wolf = npc(HOSTILE, 3);
        new CreatureCasts(world, map).tryCast(wolf, p, POISON);
        run(5_000);
        assertFalse(wolf.inCombat);
        assertFalse(p.hasAura(POISON));
        assertUntouched();
    }

    /** TP-SL34-748 */
    @Test
    void aGhostShouldComeBackToLife() {
        assertFalse(p.alive());
        DeathHandler.reviveAtEntrance(client.session(), world);
        assertTrue(p.alive());
        assertTrue(p.health() > 1);
        Creature wolf = npc(HOSTILE, 3);
        new CreatureCasts(world, map).tryCast(wolf, p, POISON);
        assertTrue(p.hasAura(POISON), "alive again, and in reach of everything");
    }

    private void assertUntouched() {
        assertFalse(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG) || client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        assertEquals(1, p.health());
        assertTrue(p.ghost);
        assertFalse(p.inCombat);
    }
}
