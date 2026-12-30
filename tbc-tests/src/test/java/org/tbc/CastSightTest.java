package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.CastSight;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellLosRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1085 to 1087 (D-60): a player does not hit what is behind a wall. */
class CastSightTest extends NpcScriptFixture {
    private static final int BOLT = 70_501;
    private static final int SLOW = 70_502;
    private static final int BLINDLY = 70_503;
    private static final int ANYWHERE = 70_504;
    private static final int RAIN = 70_505;

    private Unit walled;
    private boolean groundWalled;

    @BeforeEach
    void wall() {
        bolt(BOLT, 0, 40f);
        bolt(SLOW, 1_500, 40f);
        bolt(BLINDLY, 0, 40f);
        bolt(ANYWHERE, 0, 50_000f);
        SpellLosRules.put(BLINDLY, SpellLosRules.ATTR_EX2_IGNORE_LOS);
        world.spells.rules.sight.eyes = new CastSight.Eyes() {
            @Override
            public boolean unit(Unit from, Unit to) {
                return to != walled;
            }

            @Override
            public boolean ground(Unit from, float x, float y, float z) {
                return !groundWalled;
            }
        };
    }

    @Test
    void anEnemyBehindAWallIsNotHit() {
        Creature foe = npc(MONSTER, 10);
        walled = foe;
        assertEquals(0, dealt(foe, BOLT, 0));
        assertEquals(CastSight.SPELL_FAILED_LINE_OF_SIGHT, failure());
        assertFalse(foe.inCombat, "it noticed nothing");
        walled = null;
        assertTrue(dealt(foe, BOLT, 0) > 0);
    }

    /** Spell::cast looks once more. */
    @Test
    void whoStepsBehindAWallDuringTheCastIsNotHit() {
        Creature foe = npc(MONSTER, 10);
        assertEquals(0, dealt(foe, SLOW, 500));
        walled = foe;
        client.clear();
        int before = foe.health();
        run(1_500);
        assertEquals(before, foe.health());
        assertEquals(CastSight.SPELL_FAILED_LINE_OF_SIGHT, failure());
    }

    @Test
    void aSpellThatNeedsNoSightGoesThrough() {
        Creature foe = npc(MONSTER, 10);
        walled = foe;
        assertTrue(dealt(foe, BLINDLY, 0) > 0);
        assertTrue(dealt(foe, ANYWHERE, 0) > 0);
    }

    @Test
    void aSpellOnThePlayerSelfNeedsNoSight() {
        walled = p;
        client.castSpell(world, BOLT, 1, 0);
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT) && failure() == CastSight.SPELL_FAILED_LINE_OF_SIGHT);
    }

    @Test
    void aSpotBehindAWallCannotBeChosen() {
        bolt(RAIN, 0, 40f);
        groundWalled = true;
        rain();
        assertEquals(CastSight.SPELL_FAILED_LINE_OF_SIGHT, failure());
        groundWalled = false;
        rain();
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT) && failure() == CastSight.SPELL_FAILED_LINE_OF_SIGHT);
    }

    private void rain() {
        client.clear();
        WowBuffer cast = new WowBuffer(32);
        cast.putU32(RAIN);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.DEST_LOCATION);
        cast.putFloat(p.x + 10);
        cast.putFloat(p.y);
        cast.putFloat(p.z);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
    }

    private void bolt(int id, int castMs, float range) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 20, 20, range, castMs, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(id);
    }

    private int dealt(Creature foe, int spell, int ms) {
        client.clear();
        int before = foe.health();
        client.castSpell(world, spell, 1, foe.guid);
        run(ms);
        world.advanceMs(2_000);
        return before - foe.health();
    }

    /** SMSG_CAST_RESULT: spell, reason, cast count. */
    private int failure() {
        return client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF;
    }
}
