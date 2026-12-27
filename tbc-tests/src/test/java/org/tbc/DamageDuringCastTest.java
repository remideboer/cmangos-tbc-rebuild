package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-816: what others do to a creature while the player casts at it is not the player's doing. */
class DamageDuringCastTest extends NpcScriptFixture {
    private static final int SLOW_BOLT = 99_816;
    private static final int BANDAGE = 99_817;

    private Creature castAt(int spell, int effect, int faction) {
        spell(spell, effect, 0, 20, 2_000);
        p.spells.add(spell);
        Creature c = npc(faction, 10);
        client.castSpell(world, spell, 1, c.guid);
        run(1_000);
        c.setHealth(c.health() - 3_000);
        run(1_500);
        return c;
    }

    @Test
    void boltWhenSomebodyElseHitsItsTargetMeanwhileShouldThreatenForItsOwnDamageOnly() {
        Creature c = castAt(SLOW_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, MONSTER);
        int bolt = HEALTH - 3_000 - c.health();
        assertTrue(bolt > 0 && c.inCombat);
        assertEquals(bolt * 0.8f, c.threatManager.threatOf(p), 1f, "in Battle Stance");
    }

    @Test
    void bandageWhenItsPatientBleedsMeanwhileShouldNotStartAFight() {
        Creature c = castAt(BANDAGE, SpellEngine.EFFECT_DUMMY, 85);
        assertFalse(c.inCombat);
    }
}
